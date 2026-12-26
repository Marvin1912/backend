package com.marvin.plants.service;

import com.marvin.plants.dto.PlantDTO;
import com.marvin.plants.entity.Plant;
import com.marvin.plants.mapper.PlantMapper;
import com.marvin.plants.repository.PlantRepository;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import reactor.core.publisher.Flux;

@Service
public class PlantService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PlantService.class);

    private final PlantRepository plantRepository;
    private final PlantMapper plantMapper;
    private final PlantMoistureService plantMoistureService;
    private final PlantDueSignals dueSignals;

    public PlantService(
            PlantRepository plantRepository,
            PlantMapper plantMapper,
            MeterRegistry meterRegistry,
            PlantMoistureService plantMoistureService
    ) {
        this.plantRepository = plantRepository;
        this.plantMapper = plantMapper;
        this.plantMoistureService = plantMoistureService;
        this.dueSignals = new PlantDueSignals(meterRegistry);
    }

    @PostConstruct
    public void initGauges() {
        plantRepository.findAll().forEach(plant -> dueSignals.register(plant.getId(), plant.getName()));
    }

    @Transactional
    public long createPlant(PlantDTO plantDto, String imageUuid) {
        final Plant plant = plantMapper.toPlant(plantDto, imageUuid);
        if (plant.getLastWateredDate() != null && plant.getWateringFrequency() != null) {
            waterPlant(plant, plant.getLastWateredDate());
        }
        final Plant saved = plantRepository.save(plant);
        dueSignals.admit(saved.getId());
        publishSignalsAfterCommit(saved);
        return saved.getId();
    }

    public PlantDTO getPlant(long id) {
        final Plant plant = plantRepository.findById(id).orElse(null);
        return plantMapper.toPlantDTO(plant);
    }

    public Flux<PlantDTO> getPlants() {
        return Flux.fromIterable(plantRepository.findAll()).map(plantMapper::toPlantDTO);
    }

    public void deletePlant(long id) {
        plantRepository.deleteById(id);
        dueSignals.remove(Math.toIntExact(id));
    }

    @Transactional
    public void updatePlant(PlantDTO dto) {
        plantRepository.findById(dto.id()).ifPresentOrElse(
                plant -> {
                    plantMapper.toPlant(plant, dto);
                    waterPlant(plant, dto.lastWateredDate());
                    fertilizePlant(plant, dto.lastFertilizedDate());
                    publishSignalsAfterCommit(plant);
                },
                () -> {
                    throw new IllegalArgumentException(
                            "Plant with id %s not found".formatted(dto.id()));
                }
        );
    }

    @Transactional
    public PlantDTO waterPlant(long id, LocalDate lastWatered) {

        final Plant plant = plantRepository.findById(id).orElseThrow();
        waterPlant(plant, lastWatered);
        publishSignalsAfterCommit(plant);

        return plantMapper.toPlantDTO(plant);
    }

    @Transactional
    public PlantDTO fertilizePlant(long id, LocalDate lastFertilized) {

        final Plant plant = plantRepository.findById(id).orElseThrow();
        fertilizePlant(plant, lastFertilized);
        publishSignalsAfterCommit(plant);

        return plantMapper.toPlantDTO(plant);
    }

    /**
     * Sets or clears a plant's soil moisture threshold and enables/disables the moisture check.
     *
     * @param id        ID of the plant to update
     * @param threshold soil moisture percentage below which the plant needs water, or {@code null} to clear it
     * @param enabled   whether the moisture check should be active for this plant
     * @return the updated plant data
     */
    @Transactional
    public PlantDTO updateMoistureThreshold(long id, Double threshold, Boolean enabled) {
        final Plant plant = plantRepository.findById(id).orElseThrow();
        plant.setSoilMoistureThreshold(threshold);
        plant.setSoilMoistureCheckEnabled(enabled);
        publishSignalsAfterCommit(plant);

        return plantMapper.toPlantDTO(plant);
    }

    private void waterPlant(Plant plant, LocalDate lastWatered) {
        plant.setLastWateredDate(lastWatered);
        plant.setNextWateredDate(lastWatered.plusDays(plant.getWateringFrequency()));
        if (plant.getLastFertilizedDate() != null && plant.getFertilizingFrequency() != null) {
            fertilizePlant(plant, plant.getLastFertilizedDate());
        }
    }

    private void fertilizePlant(Plant plant, LocalDate lastFertilized) {
        if (lastFertilized != null && plant.getFertilizingFrequency() != null) {
            plant.setLastFertilizedDate(lastFertilized);
            final LocalDate candidate = lastFertilized.plusDays(plant.getFertilizingFrequency());
            LocalDate snapped = snapToWateringDate(candidate, plant.getLastWateredDate(), plant.getWateringFrequency());

            // Fertilizing period is April (month 4) to October (month 10)
            // If next fertilizing date is outside this range, set to April 15th
            final int month = snapped.getMonthValue();
            if (month < 4 || month > 10) {
                int year = snapped.getYear();
                // If current month is October, November, or December, increment year
                if (month >= 10) {
                    year++;
                }
                snapped = LocalDate.of(year, 4, 15);
            }

            plant.setNextFertilizedDate(snapped);
        }
    }

    private LocalDate snapToWateringDate(LocalDate candidate, LocalDate lastWatered, int wateringFrequency) {
        if (!candidate.isAfter(lastWatered)) {
            return lastWatered.plusDays(wateringFrequency);
        }
        final long days = ChronoUnit.DAYS.between(lastWatered, candidate);
        final long n = (days + wateringFrequency - 1) / wateringFrequency;
        return lastWatered.plusDays(n * wateringFrequency);
    }

    public void sendWateringNotification() {
        final LocalDate today = LocalDate.now();
        final long mark = dueSignals.mark();
        plantRepository.findAll().forEach(plant -> isolated(plant, () ->
                dueSignals.publishScheduledWatering(mark, plant.getId(), plant.getName(), needsWater(plant, today))
        ));
    }

    // Publishes both signals of a changed plant, once the change is committed.
    private void publishSignalsAfterCommit(Plant plant) {
        final Runnable publish = () -> isolated(plant, () -> {
            final LocalDate today = LocalDate.now();
            dueSignals.publish(plant.getId(), plant.getName(), needsWater(plant, today), needsFertilizer(plant, today));
        });
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            publish.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publish.run();
            }
        });
    }

    // Keeps a failure of one plant's signals from affecting other plants or the request that changed it.
    private void isolated(Plant plant, Runnable signalUpdate) {
        try {
            signalUpdate.run();
        } catch (RuntimeException e) {
            LOGGER.error("Failed to update the due signals of plant {}", plant.getId(), e);
        }
    }

    private boolean needsWater(Plant plant, LocalDate today) {
        return isScheduleDue(plant, today) || isMoistureBelowThreshold(plant);
    }

    private boolean isScheduleDue(Plant plant, LocalDate today) {
        final LocalDate nextWateredDate = plant.getNextWateredDate();
        return nextWateredDate != null && !nextWateredDate.isAfter(today);
    }

    /**
     * Checks whether a plant's current soil moisture reading is below its configured threshold.
     * Falls back to {@code false} (i.e. relying solely on {@link #isScheduleDue}) whenever the
     * moisture check is disabled, no threshold or sensor is configured, or InfluxDB has no
     * current reading for the sensor — see {@link PlantMoistureService#getCurrentMoisture}.
     *
     * @param plant the plant to check
     * @return {@code true} if the plant's soil moisture is below its threshold
     */
    private boolean isMoistureBelowThreshold(Plant plant) {
        if (Boolean.FALSE.equals(plant.getSoilMoistureCheckEnabled()) || plant.getSoilMoistureThreshold() == null) {
            return false;
        }

        final String entityId = plant.getSoilMoistureEntityId();
        if (entityId == null || entityId.isBlank()) {
            return false;
        }

        return plantMoistureService.getCurrentMoisture(plant.getName(), entityId)
                .map(reading -> reading.moisturePercent() < plant.getSoilMoistureThreshold())
                .blockOptional()
                .orElse(false);
    }

    public void sendFertilizingNotification() {
        final LocalDate today = LocalDate.now();
        final long mark = dueSignals.mark();
        plantRepository.findAll().forEach(plant -> isolated(plant, () ->
                dueSignals.publishScheduledFertilizing(mark, plant.getId(), plant.getName(), needsFertilizer(plant, today))
        ));
    }

    private boolean needsFertilizer(Plant plant, LocalDate today) {
        final LocalDate nextFertilizedDate = plant.getNextFertilizedDate();
        return nextFertilizedDate != null && !nextFertilizedDate.isAfter(today);
    }
}
