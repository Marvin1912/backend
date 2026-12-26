package com.marvin.plants.service;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe holder of the {@code water_plant} and {@code fertilize_plant} gauges.
 *
 * <p>The state is kept per plant, the gauges are tagged with the plant name only. Micrometer hands out the already registered
 * meter for a second registration of the same name and tags, so plants sharing a name share one series, which is set as long
 * as any of them is due.</p>
 *
 * <p>Requests publish the state of a changed plant directly. The scheduled check reads all plants first and evaluates them
 * later; it takes a {@link #mark()} before reading, so that its results never overwrite a change published since.</p>
 */
class PlantDueSignals {

    private final MeterRegistry meterRegistry;
    private final Map<Integer, State> states = new HashMap<>();
    private final Map<String, Series> series = new HashMap<>();
    private final Set<Integer> removed = new HashSet<>();
    private long changes;

    PlantDueSignals(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    synchronized void register(int id, String name) {
        if (!states.containsKey(id)) {
            apply(id, new State(name, false, false, 0));
        }
    }

    // Lifts the block a deletion put on an id, for the case that the database hands it out again.
    synchronized void admit(int id) {
        removed.remove(id);
    }

    synchronized long mark() {
        return changes;
    }

    synchronized void publish(int id, String name, boolean water, boolean fertilize) {
        if (!removed.contains(id)) {
            apply(id, new State(name, water, fertilize, ++changes));
        }
    }

    synchronized void publishScheduledWatering(long mark, int id, String name, boolean water) {
        if (isCurrent(mark, id)) {
            final State old = states.get(id);
            apply(id, new State(name, water, old != null && old.fertilize(), old == null ? 0 : old.change()));
        }
    }

    synchronized void publishScheduledFertilizing(long mark, int id, String name, boolean fertilize) {
        if (isCurrent(mark, id)) {
            final State old = states.get(id);
            apply(id, new State(name, old != null && old.water(), fertilize, old == null ? 0 : old.change()));
        }
    }

    synchronized void remove(int id) {
        removed.add(id);
        final State old = states.remove(id);
        if (old != null) {
            refresh(old.name());
        }
    }

    private boolean isCurrent(long mark, int id) {
        final State old = states.get(id);
        return !removed.contains(id) && (old == null || old.change() <= mark);
    }

    private void apply(int id, State state) {
        final State old = states.put(id, state);
        refresh(state.name());
        if (old != null && !old.name().equals(state.name())) {
            refresh(old.name());
        }
    }

    private void refresh(String name) {
        final List<State> named = states.values().stream().filter(state -> state.name().equals(name)).toList();
        if (named.isEmpty()) {
            final Series obsolete = series.remove(name);
            if (obsolete != null) {
                meterRegistry.remove(obsolete.waterGauge);
                meterRegistry.remove(obsolete.fertilizeGauge);
            }
            return;
        }
        final Series current = series.computeIfAbsent(name, this::createSeries);
        current.water.set(named.stream().anyMatch(State::water) ? 1 : 0);
        current.fertilize.set(named.stream().anyMatch(State::fertilize) ? 1 : 0);
    }

    private Series createSeries(String name) {
        final AtomicInteger water = new AtomicInteger();
        final AtomicInteger fertilize = new AtomicInteger();
        return new Series(water, fertilize, createGauge("water_plant", name, water), createGauge("fertilize_plant", name, fertilize));
    }

    private Gauge createGauge(String metric, String plantName, AtomicInteger value) {
        return Gauge.builder(metric, value, AtomicInteger::get)
                .tag("plant", plantName)
                .register(meterRegistry);
    }

    // Due state of one plant; {@code change} is the number of the last request that published it.
    private record State(String name, boolean water, boolean fertilize, long change) {
    }

    // The registered gauges of one plant name; holds the values, which Micrometer only references weakly.
    private record Series(AtomicInteger water, AtomicInteger fertilize, Gauge waterGauge, Gauge fertilizeGauge) {
    }
}
