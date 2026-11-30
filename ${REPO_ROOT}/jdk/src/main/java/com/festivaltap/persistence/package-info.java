/**
 * Pure-JDK persistence package ({@code com.festivaltap.persistence}) providing the unified
 * {@link Persistence#using(PersistenceEngine)} entry point, outbound port adapters for
 * {@code com.festivaltap:ports}, and the {@link PersistenceEngine} SPI over
 * {@code sugarcoat-labs} core engines without AWS SDK dependencies.
 *
 * <h2>Client API &amp; Capabilities</h2>
 * <ul>
 *   <li><strong>Unified Entry Point ({@link Persistence}):</strong> Invoking
 *       {@link Persistence#using(PersistenceEngine)} with a {@link PersistenceEngine}
 *       implementation returns a {@link Persistence.Adapters} bundle exposing
 *       {@code TapRegistryPort}, {@code TapEventFetchingPort}, and
 *       {@code TapEventPublishingPort} with boundary DTOs and domain exception translation.</li>
 *   <li><strong>Backend SPI ({@link PersistenceEngine}):</strong> Implementing
 *       {@link PersistenceEngine#tapStateStore()} and {@link PersistenceEngine#tapEventStream()}
 *       integrates state store and event stream engines with {@link Persistence#using(PersistenceEngine)}.</li>
 *   <li><strong>Pure-JDK Dependency Footprint:</strong> Keeps pure-JDK persistence and port
 *       adapter wiring free of AWS SDK and DynamoDB engine dependencies.</li>
 * </ul>
 *
 * <h2>Usage Examples</h2>
 *
 * <h3>1. Wiring a {@link PersistenceEngine}</h3>
 * <pre>{@code
 * Persistence.Adapters adapters = Persistence.using(engine);
 * adapters.tapRegistry().save(new TapDto("tap-1", 12.5));
 * }</pre>
 *
 * <h3>2. Consuming Outbound Ports Through {@link Persistence.Adapters}</h3>
 * <pre>{@code
 * var event = new TapEventDto(1L, UUID.randomUUID(), "tap-1", "POURED", Instant.now());
 * adapters.tapEventPublishing().append(event, 1L);
 *
 * long sequence = adapters.tapEventFetching().getCurrentSequenceNumber("tap-1");
 * var stream = adapters.tapEventFetching().streamForTap("tap-1");
 * }</pre>
 */
package com.festivaltap.persistence;
