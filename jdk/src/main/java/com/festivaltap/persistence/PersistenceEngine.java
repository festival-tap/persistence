package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.UUID;

public interface PersistenceEngine {
    StateStoreEngine<String, TapDto> tapStateStore();

    EventStreamEngine<String, UUID, TapEventDto> tapEventStream();
}
