package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.UUID;

/**
 * Backend SPI supplying the {@link StateStoreEngine} and {@link EventStreamEngine} instances
 * consumed by {@link Persistence#using(PersistenceEngine)} to wire outbound persistence ports.
 */
public interface PersistenceEngine {

    /**
     * Returns the state store engine for {@link TapDto} entries keyed by tap identifier.
     */
    StateStoreEngine<String, TapDto> tapStateStore();

    /**
     * Returns the event stream engine for {@link TapEventDto} records keyed by tap identifier and
     * event {@link UUID}.
     */
    EventStreamEngine<String, UUID, TapEventDto> tapEventStream();
}
