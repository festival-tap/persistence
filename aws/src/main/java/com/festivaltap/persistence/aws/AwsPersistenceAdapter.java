package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.out.TapEventFetchingPort;
import com.festival.tap.core.ports.out.TapEventPublishingPort;
import com.festival.tap.core.ports.out.TapRegistryPort;
import com.festivaltap.persistence.PersistenceEngineFactory;
import com.festivaltap.persistence.connector.TapEventStoreConnector;
import com.festivaltap.persistence.connector.TapRegistryConnector;

import java.util.Objects;

/**
 * Facade that wires a {@link PersistenceEngineFactory} onto the shared
 * {@code festival-tap} outbound port connectors ({@link TapRegistryConnector} and
 * {@link TapEventStoreConnector}).
 */
public final class AwsPersistenceAdapter {

    private final PersistenceEngineFactory engineFactory;
    private final TapRegistryConnector tapRegistryConnector;
    private final TapEventStoreConnector tapEventStoreConnector;

    /**
     * Creates an {@link AwsPersistenceAdapter} from the supplied {@link PersistenceEngineFactory}.
     *
     * @param engineFactory factory used to instantiate state store and event stream engines
     * @throws NullPointerException if {@code engineFactory} is {@code null}
     */
    public AwsPersistenceAdapter(PersistenceEngineFactory engineFactory) {
        this.engineFactory = Objects.requireNonNull(engineFactory, "engineFactory must not be null");
        this.tapRegistryConnector = new TapRegistryConnector(engineFactory.createTapStateStore());
        this.tapEventStoreConnector = new TapEventStoreConnector(engineFactory.createTapEventStream());
    }

    /**
     * Returns the underlying {@link PersistenceEngineFactory}.
     *
     * @return the configured engine factory
     */
    public PersistenceEngineFactory engineFactory() {
        return engineFactory;
    }

    /**
     * Returns the {@link TapRegistryPort} connector backed by the factory's state store engine.
     *
     * @return tap registry port implementation
     */
    public TapRegistryPort tapRegistryPort() {
        return tapRegistryConnector;
    }

    /**
     * Returns the {@link TapEventPublishingPort} connector backed by the factory's event stream engine.
     *
     * @return tap event publishing port implementation
     */
    public TapEventPublishingPort tapEventPublishingPort() {
        return tapEventStoreConnector;
    }

    /**
     * Returns the {@link TapEventFetchingPort} connector backed by the factory's event stream engine.
     *
     * @return tap event fetching port implementation
     */
    public TapEventFetchingPort tapEventFetchingPort() {
        return tapEventStoreConnector;
    }
}
