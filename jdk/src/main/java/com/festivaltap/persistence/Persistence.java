package com.festivaltap.persistence;

import com.festival.tap.core.ports.out.TapEventFetchingPort;
import com.festival.tap.core.ports.out.TapEventPublishingPort;
import com.festival.tap.core.ports.out.TapRegistryPort;
import java.util.Objects;

public final class Persistence {

    private Persistence() {
    }

    public static Adapters using(PersistenceEngine backend) {
        Objects.requireNonNull(backend, "backend must not be null");
        var tapRegistry = new JDKTapRegistry(backend.tapStateStore());
        var eventStream = backend.tapEventStream();
        var tapEventFetching = new JDKTapEventStore.FetchingAdapter(eventStream);
        var tapEventPublishing = new JDKTapEventStore.PublishingAdapter(eventStream);
        return new Adapters(tapRegistry, tapEventFetching, tapEventPublishing);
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
}
