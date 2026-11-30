package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.festival.tap.core.ports.out.TapEventFetchingPort;
import com.festival.tap.core.ports.out.TapEventPublishingPort;
import com.festival.tap.core.ports.out.TapRegistryPort;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;

import java.util.Objects;
import java.util.UUID;

public final class Persistence {

    private Persistence() {
    }

    public record Adapters(
            TapRegistryPort tapRegistry,
            TapEventFetchingPort tapEventFetching,
            TapEventPublishingPort tapEventPublishing
    ) {
        public Adapters {
            Objects.requireNonNull(tapRegistry, "tapRegistry must not be null");
            Objects.requireNonNull(tapEventFetching, "tapEventFetching must not be null");
            Objects.requireNonNull(tapEventPublishing, "tapEventPublishing must not be null");
        }
    }

    public static Adapters jdk() {
        JDKTapRegistry registry = new JDKTapRegistry();
        JDKTapEventStore eventStore = new JDKTapEventStore();
        return new Adapters(registry, eventStore, eventStore);
    }

    public static Adapters fromEngines(
            StateStoreEngine<String, TapDto> tapStateStore,
            EventStreamEngine<String, UUID, TapEventDto> tapEventStream
    ) {
        JDKTapRegistry registry = new JDKTapRegistry(tapStateStore);
        JDKTapEventStore eventStore = new JDKTapEventStore(tapEventStream);
        return new Adapters(registry, eventStore, eventStore);
    }
}
