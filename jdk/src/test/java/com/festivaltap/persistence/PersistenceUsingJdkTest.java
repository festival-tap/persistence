package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.Jdk;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class PersistenceUsingJdkTest extends AbstractPersistenceContractTest {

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

    @Test
    void jdkBackendProvidesNonNullEngines() {
        var backend = createEngine();
        assertNotNull(backend.tapStateStore());
        assertNotNull(backend.tapEventStream());
    }
}
