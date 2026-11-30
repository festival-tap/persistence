package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.UUID;

/**
 * Backend SPI supplying the {@link StateStoreEngine} and {@link EventStreamEngine} instances
 * consumed by {@link Persistence#using(PersistenceEngine)} to wire outbound persistence ports.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #tapStateStore()} &mdash; provides the state store engine managing {@link TapDto}
 *       records keyed by tap ID.</li>
 *   <li>{@link #tapEventStream()} &mdash; provides the event stream engine managing
 *       {@link TapEventDto} records keyed by tap ID and event {@link UUID}.</li>
 * </ol>
 */
public interface PersistenceEngine {

    /**
     * Returns the state store engine for {@link TapDto} entities keyed by tap identifier.
     *
     * @return state store engine for tap state persistence
     */
    StateStoreEngine<String, TapDto> tapStateStore();

    /**
     * Returns the event stream engine for {@link TapEventDto} records keyed by tap identifier and
     * event {@link UUID}.
     *
     * @return event stream engine for tap event persistence
     */
    EventStreamEngine<String, UUID, TapEventDto> tapEventStream();
}
