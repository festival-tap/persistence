package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.Jdk;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * JDK backend test suite extending {@link AbstractPersistenceContractTest} to run shared
 * {@link Persistence#using(PersistenceEngine)} wiring checks over an in-memory {@link Jdk}
 * pipeline alongside JDK-specific assertions.
 *
 * <h2>Engine &amp; tests</h2>
 * <ul>
 *   <li>{@link #createEngine()} &mdash; builds a fresh in-memory {@link PersistenceEngine} backed
 *       by {@link Jdk#inMemory()}.</li>
 *   <li>{@link #jdkBackendProvidesNonNullEngines()} &mdash; verifies that the JDK engine exposes
 *       non-null state store and event stream engines.</li>
 * </ul>
 */
class PersistenceUsingJdkTest extends AbstractPersistenceContractTest {

    /**
     * Creates a fresh in-memory {@link PersistenceEngine} backed by {@link Jdk#inMemory()}.
     *
     * @return a configured {@link PersistenceEngine} using in-memory JDK engines
     */
    @Override
    protected PersistenceEngine createEngine() {
        var pipeline = Jdk.inMemory();
        return new PersistenceEngine() {
            @Override
            public StateStoreEngine<String, TapDto> tapStateStore() {
                return pipeline.stateStore();
            }

            @Override
            public EventStreamEngine<String, UUID, TapEventDto> tapEventStream() {
                return pipeline.eventStream();
            }
        };
    }

    /**
     * Verifies that {@link #createEngine()} exposes non-null {@link StateStoreEngine} and
     * {@link EventStreamEngine} instances.
     */
    @Test
    void jdkBackendProvidesNonNullEngines() {
        var backend = createEngine();
        assertNotNull(backend.tapStateStore());
        assertNotNull(backend.tapEventStream());
    }
}
