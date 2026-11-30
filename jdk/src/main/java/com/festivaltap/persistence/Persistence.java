package com.festivaltap.persistence;

import com.festival.tap.core.ports.out.TapEventFetchingPort;
import com.festival.tap.core.ports.out.TapEventPublishingPort;
import com.festival.tap.core.ports.out.TapRegistryPort;

import java.util.Objects;

/**
 * Public entry point wiring a {@link PersistenceEngine} backend into outbound port adapters
 * defined by {@code com.festivaltap:core-ports}.
 *
 * <h2>Methods &amp; Nested Types</h2>
 * <ol>
 *   <li>{@link #using(PersistenceEngine)} &mdash; constructs an {@link Adapters} bundle backed by
 *       the given {@link PersistenceEngine}.</li>
 *   <li>{@link Adapters} &mdash; immutable record holding wired {@link TapRegistryPort},
 *       {@link TapEventFetchingPort}, and {@link TapEventPublishingPort} instances.</li>
 * </ol>
 */
public final class Persistence {

    private Persistence() {
    }

    /**
     * Creates a bundle of outbound port adapters backed by the supplied {@link PersistenceEngine}.
     *
     * @param backend persistence engine providing state store and event stream engines; must not be null
     * @return wired {@link Adapters} instance for outbound persistence ports
     * @throws NullPointerException if {@code backend} is {@code null}
     */
    public static Adapters using(PersistenceEngine backend) {
        Objects.requireNonNull(backend, "backend must not be null");
        var tapRegistry = new JDKTapRegistry(backend.tapStateStore());
        var eventStream = backend.tapEventStream();
        var tapEventFetching = new JDKTapEventStore.FetchingAdapter(eventStream);
        var tapEventPublishing = new JDKTapEventStore.PublishingAdapter(eventStream);
        return new Adapters(tapRegistry, tapEventFetching, tapEventPublishing);
    }

    /**
     * Immutable record grouping the outbound persistence port adapters wired for a
     * {@link PersistenceEngine}.
     *
     * @param tapRegistry adapter implementing {@link TapRegistryPort}; must not be null
     * @param tapEventFetching adapter implementing {@link TapEventFetchingPort}; must not be null
     * @param tapEventPublishing adapter implementing {@link TapEventPublishingPort}; must not be null
     */
    public record Adapters(
            TapRegistryPort tapRegistry,
            TapEventFetchingPort tapEventFetching,
            TapEventPublishingPort tapEventPublishing
    ) {
        /**
         * Validates that all port adapters are non-null.
         *
         * @throws NullPointerException if any adapter component is {@code null}
         */
        public Adapters {
            Objects.requireNonNull(tapRegistry, "tapRegistry must not be null");
            Objects.requireNonNull(tapEventFetching, "tapEventFetching must not be null");
            Objects.requireNonNull(tapEventPublishing, "tapEventPublishing must not be null");
        }
    }
}
