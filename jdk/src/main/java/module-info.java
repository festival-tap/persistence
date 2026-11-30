/**
 * JPMS module descriptor for the pure-JDK persistence module of {@code festival-tap}.
 *
 * <p>This module provides pure-JDK in-memory engine instantiation for tap state and tap
 * event streams, exports {@code com.festivaltap.persistence} to general callers, and
 * exports {@code com.festivaltap.persistence.connector} exclusively to
 * {@code com.festivaltap.persistence.aws} so port adapters remain encapsulated from
 * external consumers while remaining reusable across internal persistence modules.
 *
 * <h2>Module Dependencies</h2>
 * <ul>
 *   <li>{@code requires transitive com.festivaltap.core.ports} — exposes the outbound port
 *       contracts ({@code TapDto}, {@code TapEventDto}, {@code TapRegistryPort},
 *       {@code TapEventFetchingPort}, {@code TapEventPublishingPort}, and port exceptions)
 *       transitively to consumers of this module.</li>
 *   <li>{@code requires transitive com.sugarcoatlabs.persistence} — brings in the Sugarcoat
 *       persistence engine interfaces and pure-JDK in-memory realizations ({@code Jdk},
 *       {@code PersistenceEngines}, {@code StateStoreEngine}, and {@code EventStreamEngine})
 *       transitively.</li>
 * </ul>
 *
 * <h2>Exported Packages &amp; Public Types</h2>
 * <p>Exports {@code com.festivaltap.persistence} unconditionally, making the following public
 * types accessible to callers:
 * <ul>
 *   <li>{@link com.festivaltap.persistence.PersistenceEngineFactory} — factory interface for
 *       instantiating {@code StateStoreEngine<String, TapDto>} and
 *       {@code EventStreamEngine<String, UUID, TapEventDto>}, including {@code jdk()}.</li>
 * </ul>
 *
 * <p>Exports {@code com.festivaltap.persistence.connector} conditionally to
 * {@code com.festivaltap.persistence.aws}, making the following port-to-engine connectors
 * accessible to that module:
 * <ul>
 *   <li>{@link com.festivaltap.persistence.connector.TapRegistryConnector} — adapts
 *       {@code TapRegistryPort} onto {@code StateStoreEngine<String, TapDto>}.</li>
 *   <li>{@link com.festivaltap.persistence.connector.TapEventStoreConnector} — adapts
 *       {@code TapEventFetchingPort} and {@code TapEventPublishingPort} onto
 *       {@code EventStreamEngine<String, UUID, TapEventDto>}.</li>
 * </ul>
 */
module com.festivaltap.persistence.jdk {
    requires transitive com.festivaltap.core.ports;
    requires transitive com.sugarcoatlabs.persistence;

    exports com.festivaltap.persistence;
    exports com.festivaltap.persistence.connector to com.festivaltap.persistence.aws;
}