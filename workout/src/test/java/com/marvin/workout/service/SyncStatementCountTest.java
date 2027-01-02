package com.marvin.workout.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import com.marvin.workout.dto.ExerciseDTO;
import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.PlanExerciseDTO;
import com.marvin.workout.dto.PlanSetDTO;
import com.marvin.workout.dto.SyncChangesDTO;
import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.SyncResponse;
import com.marvin.workout.dto.WorkoutDTO;
import com.marvin.workout.dto.WorkoutExerciseDTO;
import com.marvin.workout.dto.WorkoutSetDTO;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/** Checks that loading a page needs a fixed number of SQL statements, however many records and children it contains. */
class SyncStatementCountTest extends AbstractWorkoutDatabaseTest {

    private static final AtomicInteger STATEMENTS = new AtomicInteger();
    private static final Instant T = Instant.parse("2027-01-01T10:00:00Z");

    @Autowired
    private SyncService service;

    @Test
    void fullPageNeedsAsManyStatementsAsSmallPage() {
        store(1, 1);
        final int smallPage = statementsToFetch(3);
        store(17, 5);

        final int fullPage = statementsToFetch(50);

        // Lock, revisions, three types, and exercises and sets of both plans and workouts.
        assertThat(smallPage).isEqualTo(9);
        assertThat(fullPage).isEqualTo(smallPage);
    }

    private void store(final int records, final int children) {
        final List<PlanSetDTO> planSets = Collections.nCopies(children, new PlanSetDTO(8, null));
        final List<PlanExerciseDTO> planExercises = Collections.nCopies(children, new PlanExerciseDTO(UUID.randomUUID(), planSets));
        final List<WorkoutSetDTO> sets = Collections.nCopies(children, new WorkoutSetDTO(8, null));
        final List<WorkoutExerciseDTO> exercises = Collections.nCopies(children, new WorkoutExerciseDTO(UUID.randomUUID(), "Rudern", sets));
        IntStream.range(0, records).forEach(index -> service.sync(new SyncRequest(0, new SyncChangesDTO(
                List.of(new ExerciseDTO(UUID.randomUUID(), "Rudern", null, null, T, null)),
                List.of(new PlanDTO(UUID.randomUUID(), "Rücken", index, planExercises, T, null)),
                List.of(new WorkoutDTO(UUID.randomUUID(), null, "Rücken", T, T, exercises, T, null))))));
    }

    private int statementsToFetch(final int expectedRecords) {
        STATEMENTS.set(0);
        final SyncResponse page = service.sync(new SyncRequest(0, null));
        final int statements = STATEMENTS.get();
        final SyncChangesDTO changes = page.changes();
        assertThat(changes.exercises().size() + changes.plans().size() + changes.workouts().size()).isEqualTo(expectedRecords);
        return statements;
    }

    // Counts at the JDBC level, so that the test does not depend on how the module accesses the database.
    @TestConfiguration
    static class CountingConfiguration {

        @Bean
        static BeanPostProcessor statementCounter() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(final Object bean, final String beanName) {
                    return bean instanceof DataSource dataSource ? new CountingDataSource(dataSource) : bean;
                }
            };
        }
    }

    private static final class CountingDataSource extends DelegatingDataSource {

        private CountingDataSource(final DataSource target) {
            super(target);
        }

        @Override
        public Connection getConnection() throws SQLException {
            final Connection connection = super.getConnection();
            return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                if (method.getName().startsWith("prepare") || "createStatement".equals(method.getName())) {
                    STATEMENTS.incrementAndGet();
                }
                try {
                    return method.invoke(connection, args);
                } catch (final InvocationTargetException exception) {
                    throw exception.getCause();
                }
            });
        }
    }
}
