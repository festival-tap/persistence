/**
 * JPMS module descriptor for the pure-JDK persistence module
 * ({@code com.festivaltap:jdk}), providing the unified {@code Persistence.using(...)}
 * entry point and port adapters over {@code sugarcoat-labs} core persistence engines
 * without AWS SDK or DynamoDB dependencies.
 *
 * <h2>Module Dependencies ({@code requires})</h2>
 * <ul>
 *   <li>{@code requires transitive com.festivaltap.core.ports} &mdash; re-exports the core
 *       boundary DTOs, outbound port interfaces, and exceptions so consumers of this module
 *       automatically get the port contract types.</li>
 *   <li>{@code requires transitive com.sugarcoatlabs.persistence} &mdash; re-exports the core
 *       {@code sugarcoat-labs} persistence engine types ({@code StateStoreEngine} and
 *       {@code EventStreamEngine}) exposed by {@link com.festivaltap.persistence.PersistenceEngine}.</li>
 * </ul>
 *
 * <h2>Exported Types ({@code com.festivaltap.persistence})</h2>
 * <ul>
 *   <li>{@link com.festivaltap.persistence.Persistence} &mdash; exported as the unified entry point wiring
 *       {@link com.festivaltap.persistence.PersistenceEngine} implementations into {@link com.festivaltap.persistence.Persistence.Adapters} for
 *       outbound ports.</li>
 *   <li>{@link com.festivaltap.persistence.PersistenceEngine} &mdash; exported as the backend SPI exposing state store and
 *       event stream engines for tap configurations and tap events.</li>
 * </ul>
 */
module com.festivaltap.persistence.jdk {
    requires transitive com.festivaltap.core.ports;
    requires transitive com.sugarcoatlabs.persistence;

    exports com.festivaltap.persistence;
}