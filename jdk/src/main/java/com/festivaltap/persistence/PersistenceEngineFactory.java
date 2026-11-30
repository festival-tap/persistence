package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.Jdk;
import com.sugarcoatlabs.persistence.PersistenceEngines;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;

import java.util.UUID;

/**
 * Factory interface for instantiating Sugarcoat persistence engines used by
 * {@code festival-tap} to store tap state snapshots and append-only tap event streams.
 *
 * <p>Implementations encapsulate how underlying {@link StateStoreEngine} and
 * {@link EventStreamEngine} instances are constructed and configured (for example,
 * pure-JDK in-memory engines for fast local/unit testing or database-backed engines
 * in higher layers), without leaking framework or transport details into the domain.
 *
 * <h2>Usage Examples</h2>
 *
 * <h3>1. Default Pure-JDK In-Memory Engines</h3>
 * <pre>{@code
 * PersistenceEngineFactory factory = PersistenceEngineFactory.jdk();
 *
 * StateStoreEngine<String, TapDto> tapStore = factory.createTapStateStore();
 * EventStreamEngine<String, UUID, TapEventDto> eventStream = factory.createTapEventStream();
 *
 * tapStore.putIfAbsent("tap-01", new TapDto("tap-01", 0.05));
 * }</pre>
 *
 * <h3>2. Custom Engine Factory Implementation</h3>
 * <pre>{@code
 * PersistenceEngineFactory customFactory = new PersistenceEngineFactory() {
 *     @Override
 *     public StateStoreEngine<String, TapDto> createTapStateStore() {
 *         return PersistenceEngines.using(Jdk.inMemory()).stateStore();
 *     }
 *
 *     @Override
 *     public EventStreamEngine<String, UUID, TapEventDto> createTapEventStream() {
 *         return PersistenceEngines.using(Jdk.inMemory()).eventStream();
 *     }
 * };
 * }</pre>
 *
 * @see StateStoreEngine
 * @see EventStreamEngine
 * @see Jdk#inMemory()
 */
public interface PersistenceEngineFactory {

    /**
     * Creates a new {@link StateStoreEngine} instance for {@link TapDto} snapshots,
     * keyed by tap identifier.
     *
     * @return a configured {@link StateStoreEngine} for tap state
     */
    StateStoreEngine<String, TapDto> createTapStateStore();

    /**
     * Creates a new {@link EventStreamEngine} instance for {@link TapEventDto} records,
     * partitioned by tap stream ID and keyed per event by {@link UUID}.
     *
     * @return a configured {@link EventStreamEngine} for tap events
     */
    EventStreamEngine<String, UUID, TapEventDto> createTapEventStream();

    /**
     * Returns a pure-JDK in-memory {@link PersistenceEngineFactory} backed by
     * {@link Jdk#inMemory()}. Each call to {@link #createTapStateStore()} or
     * {@link #createTapEventStream()} produces an isolated engine instance.
     *
     * @return a pure-JDK in-memory engine factory
     */
    static PersistenceEngineFactory jdk() {
        return new PersistenceEngineFactory() {
            @Override
            public StateStoreEngine<String, TapDto> createTapStateStore() {
                return PersistenceEngines.using(Jdk.inMemory()).stateStore();
            }

            @Override
            public EventStreamEngine<String, UUID, TapEventDto> createTapEventStream() {
                return PersistenceEngines.using(Jdk.inMemory()).eventStream();
            }
        };
    }
}