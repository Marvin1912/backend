package com.marvin.plants.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.marvin.plants.dto.PlantDTO;
import com.marvin.plants.dto.PlantLocation;
import com.marvin.plants.entity.Plant;
import com.marvin.plants.mapper.PlantMapper;
import com.marvin.plants.repository.PlantRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import reactor.core.publisher.Mono;

@ExtendWith(MockitoExtension.class)
class PlantServiceDueSignalsTest {

    private static final LocalDate TODAY = LocalDate.now();
    /** A date in the fertilizing season of last year, so that anything derived from it is overdue. */
    private static final LocalDate LONG_AGO = LocalDate.of(TODAY.getYear() - 1, 5, 1);

    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

    @Mock
    private PlantRepository plantRepository;
    @Mock
    private PlantMapper plantMapper;
    @Mock
    private PlantMoistureService plantMoistureService;

    private PlantService plantService;

    @BeforeEach
    void setUp() {
        plantService = new PlantService(plantRepository, plantMapper, meterRegistry, plantMoistureService);
    }

    @Test
    void createPlant_ComputesNextDates_WhenClientSendsNone() {
        final Plant plant = plant(1, "Fern");
        plant.setLastWateredDate(LocalDate.of(2026, 6, 1));
        plant.setLastFertilizedDate(LocalDate.of(2026, 6, 1));
        plant.setFertilizingFrequency(10);

        create(plant);

        assertEquals(LocalDate.of(2026, 6, 8), plant.getNextWateredDate());
        assertEquals(LocalDate.of(2026, 6, 15), plant.getNextFertilizedDate());
    }

    @Test
    void createPlant_LeavesNextDatesEmpty_WhenNeverWatered() {
        final Plant plant = plant(1, "Fern");
        plant.setLastFertilizedDate(LocalDate.of(2026, 6, 1));
        plant.setFertilizingFrequency(10);

        create(plant);

        assertNull(plant.getNextWateredDate());
        assertNull(plant.getNextFertilizedDate());
    }

    @Test
    void createPlant_PublishesBothSignalsImmediately() {
        create(duePlant(1, "Fern"));

        assertEquals(1.0, gauge("water_plant", "Fern"));
        assertEquals(1.0, gauge("fertilize_plant", "Fern"));
    }

    @Test
    void createPlant_PublishesSignalsOnlyAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            create(duePlant(1, "Fern"));
            assertNull(find("water_plant", "Fern"));

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

            assertEquals(1.0, gauge("water_plant", "Fern"));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void sendNotifications_PickUpPlantsAddedAfterStartup() {
        when(plantRepository.findAll()).thenReturn(List.of(duePlantWithNextDates(1, "Fern")));

        plantService.sendWateringNotification();
        plantService.sendFertilizingNotification();

        assertEquals(1.0, gauge("water_plant", "Fern"));
        assertEquals(1.0, gauge("fertilize_plant", "Fern"));
    }

    @Test
    void sendWateringNotification_ContinuesAfterFailingPlant() {
        final Plant broken = duePlantWithNextDates(1, "Broken");
        broken.setNextWateredDate(TODAY.plusDays(1));
        broken.setSoilMoistureEntityId("broken_soil_moisture");
        broken.setSoilMoistureThreshold(30.0);
        when(plantMoistureService.getCurrentMoisture("Broken", "broken_soil_moisture"))
                .thenReturn(Mono.error(new IllegalStateException("boom")));
        when(plantRepository.findAll()).thenReturn(List.of(broken, duePlantWithNextDates(2, "Fern")));

        plantService.sendWateringNotification();

        assertEquals(1.0, gauge("water_plant", "Fern"));
    }

    @Test
    void waterAndFertilize_ClearBothSignalsImmediately() {
        final Plant plant = duePlant(1, "Fern");
        create(plant);
        when(plantRepository.findById(1L)).thenReturn(Optional.of(plant));

        plantService.fertilizePlant(1L, TODAY);
        assertEquals(0.0, gauge("fertilize_plant", "Fern"));
        assertEquals(1.0, gauge("water_plant", "Fern"));

        plantService.waterPlant(1L, TODAY);
        assertEquals(0.0, gauge("water_plant", "Fern"));
    }

    @Test
    void waterPlant_RefreshesFertilizingSignal() {
        final Plant plant = duePlant(1, "Fern");
        create(plant);
        plant.setLastFertilizedDate(TODAY);
        when(plantRepository.findById(1L)).thenReturn(Optional.of(plant));

        plantService.waterPlant(1L, TODAY);

        assertEquals(0.0, gauge("fertilize_plant", "Fern"));
    }

    @Test
    void updatePlant_ReplacesSeries_WhenRenamed() {
        final Plant plant = duePlant(1, "Fern");
        create(plant);
        final PlantDTO rename = dto(1, "Palm", LONG_AGO);
        when(plantRepository.findById(1L)).thenReturn(Optional.of(plant));
        doAnswer(invocation -> {
            plant.setName("Palm");
            return null;
        }).when(plantMapper).toPlant(plant, rename);

        plantService.updatePlant(rename);

        assertNull(find("water_plant", "Fern"));
        assertNull(find("fertilize_plant", "Fern"));
        assertEquals(1.0, gauge("water_plant", "Palm"));
        assertEquals(1.0, gauge("fertilize_plant", "Palm"));
    }

    @Test
    void updatePlant_KeepsSignals_WhenUpdateFails() {
        final Plant plant = duePlant(1, "Fern");
        create(plant);
        final PlantDTO invalid = dto(1, "Palm", null);
        when(plantRepository.findById(1L)).thenReturn(Optional.of(plant));
        doNothing().when(plantMapper).toPlant(plant, invalid);

        assertThrows(NullPointerException.class, () -> plantService.updatePlant(invalid));

        assertEquals(1.0, gauge("water_plant", "Fern"));
    }

    @Test
    void deletePlant_RemovesSeries() {
        create(duePlant(1, "Fern"));

        plantService.deletePlant(1L);

        assertNull(find("water_plant", "Fern"));
        assertNull(find("fertilize_plant", "Fern"));
    }

    @Test
    void createPlant_PublishesSignals_WhenTheIdOfADeletedPlantIsReused() {
        create(duePlant(1, "Fern"));
        plantService.deletePlant(1L);

        create(duePlant(1, "Palm"));

        assertEquals(1.0, gauge("water_plant", "Palm"));
    }

    @Test
    void sharedName_StaysDue_UntilNoPlantOfThatNameIsDue() {
        create(duePlant(1, "Fern"));
        final Plant fresh = plant(2, "Fern");
        fresh.setLastWateredDate(TODAY);
        create(fresh);
        assertEquals(1.0, gauge("water_plant", "Fern"));

        plantService.deletePlant(1L);
        assertEquals(0.0, gauge("water_plant", "Fern"));

        plantService.deletePlant(2L);
        assertNull(find("water_plant", "Fern"));
    }

    @Test
    void sendWateringNotification_DoesNotReviveDeletedPlant() {
        final Plant plant = duePlantWithNextDates(1, "Fern");
        plant.setNextWateredDate(TODAY.plusDays(1));
        plant.setSoilMoistureEntityId("fern_soil_moisture");
        plant.setSoilMoistureThreshold(30.0);
        lenient().when(plantMoistureService.getCurrentMoisture("Fern", "fern_soil_moisture")).thenAnswer(invocation -> {
            plantService.deletePlant(1L);
            return Mono.empty();
        });
        when(plantRepository.findAll()).thenReturn(List.of(plant));

        plantService.sendWateringNotification();

        assertNull(find("water_plant", "Fern"));
    }

    @Test
    void sendWateringNotification_DoesNotOverwriteNewerState() {
        final Plant stale = duePlantWithNextDates(1, "Fern");
        final Plant slow = duePlantWithNextDates(2, "Slow");
        slow.setNextWateredDate(TODAY.plusDays(1));
        slow.setSoilMoistureEntityId("slow_soil_moisture");
        slow.setSoilMoistureThreshold(30.0);
        final Plant current = duePlantWithNextDates(1, "Fern");
        when(plantRepository.findById(1L)).thenReturn(Optional.of(current));
        when(plantMoistureService.getCurrentMoisture("Slow", "slow_soil_moisture")).thenAnswer(invocation -> {
            plantService.waterPlant(1L, TODAY);
            return Mono.empty();
        });
        when(plantRepository.findAll()).thenReturn(List.of(slow, stale));

        plantService.sendWateringNotification();

        assertEquals(0.0, gauge("water_plant", "Fern"));
    }

    private void create(Plant plant) {
        final PlantDTO dto = dto(0, plant.getName(), plant.getLastWateredDate());
        when(plantMapper.toPlant(dto, "")).thenReturn(plant);
        when(plantRepository.save(plant)).thenReturn(plant);
        plantService.createPlant(dto, "");
    }

    private static PlantDTO dto(long id, String name, LocalDate lastWatered) {
        return new PlantDTO(id, name, "Species", "Description", "Care", PlantLocation.KITCHEN, 7, lastWatered,
                null, null, 30, lastWatered, null, null);
    }

    private static Plant plant(int id, String name) {
        final Plant plant = new Plant();
        plant.setId(id);
        plant.setName(name);
        plant.setWateringFrequency(7);
        return plant;
    }

    private static Plant duePlant(int id, String name) {
        final Plant plant = plant(id, name);
        plant.setLastWateredDate(LONG_AGO);
        plant.setLastFertilizedDate(LONG_AGO);
        plant.setFertilizingFrequency(30);
        return plant;
    }

    private static Plant duePlantWithNextDates(int id, String name) {
        final Plant plant = duePlant(id, name);
        plant.setNextWateredDate(LONG_AGO.plusDays(7));
        plant.setNextFertilizedDate(LONG_AGO.plusDays(35));
        return plant;
    }

    private Gauge find(String metric, String plantName) {
        return meterRegistry.find(metric).tag("plant", plantName).gauge();
    }

    private double gauge(String metric, String plantName) {
        return meterRegistry.get(metric).tag("plant", plantName).gauge().value();
    }
}
