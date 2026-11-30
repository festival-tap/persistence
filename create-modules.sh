#!/usr/bin/env bash
set -euo pipefail

# Ensure we are at the repository root
if [[ ! -f "pom.xml" || ! -d "jdk" || ! -d "aws" ]]; then
  echo "Error: Run this script from the repository root (~/mydev/festival-tap/persistence)." >&2
  exit 1
fi

mkdir -p \
  jdk/src/main/java/com/festivaltap/persistence \
  jdk/src/test/java/com/festivaltap/persistence \
  aws/src/main/java/com/festivaltap/persistence/aws \
  aws/src/test/java/com/festivaltap/persistence/aws

cat << 'EOF' > jdk/src/main/java/com/festivaltap/persistence/PersistenceEngine.java
package com.festivaltap.persistence;

import com.festivaltap.core.ports.dto.TapDto;
import com.festivaltap.core.ports.dto.TapEventDto;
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
EOF

cat << 'EOF' > jdk/src/main/java/com/festivaltap/persistence/Persistence.java
package com.festivaltap.persistence;

import com.festivaltap.core.ports.out.TapEventFetchingPort;
import com.festivaltap.core.ports.out.TapEventPublishingPort;
import com.festivaltap.core.ports.out.TapRegistryPort;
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
EOF

cat << 'EOF' > jdk/src/main/java/com/festivaltap/persistence/JDKTapRegistry.java
package com.festivaltap.persistence;

import com.festivaltap.core.ports.dto.TapDto;
import com.festivaltap.core.ports.exception.InvalidTapCommandException;
import com.festivaltap.core.ports.out.TapRegistryPort;
import com.sugarcoatlabs.persistence.exception.DuplicateEntityException;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Package-private {@link TapRegistryPort} adapter delegating tap registration and lookup
 * operations to a {@link StateStoreEngine} and translating duplicate-entity errors into
 * {@link InvalidTapCommandException}.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #save(TapDto)} &mdash; persists a new {@link TapDto} if absent, throwing
 *       {@link InvalidTapCommandException} on duplicate keys.</li>
 *   <li>{@link #findById(String)} &mdash; retrieves an optional {@link TapDto} by tap ID.</li>
 *   <li>{@link #findAll()} &mdash; returns all registered {@link TapDto} records.</li>
 *   <li>{@link #exists(String)} &mdash; checks whether a tap with the given ID exists.</li>
 * </ol>
 */
final class JDKTapRegistry implements TapRegistryPort {

    private final StateStoreEngine<String, TapDto> store;

    /**
     * Creates a tap registry adapter backed by the given state store engine.
     *
     * @param store state store engine keyed by tap ID for {@link TapDto} values; must not be null
     * @throws NullPointerException if {@code store} is {@code null}
     */
    JDKTapRegistry(StateStoreEngine<String, TapDto> store) {
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    /**
     * Saves a new {@link TapDto} in the underlying store if no entry with {@code tap.id()}
     * already exists.
     *
     * @param tap tap DTO to persist; must not be null
     * @throws NullPointerException if {@code tap} is {@code null}
     * @throws InvalidTapCommandException if a tap with {@code tap.id()} already exists
     */
    @Override
    public void save(TapDto tap) {
        Objects.requireNonNull(tap, "tap must not be null");
        try {
            store.putIfAbsent(tap.id(), tap);
        } catch (DuplicateEntityException ex) {
            throw new InvalidTapCommandException("Tap already exists: " + tap.id(), ex);
        }
    }

    /**
     * Finds a {@link TapDto} by its unique tap identifier.
     *
     * @param tapId identifier of the tap; must not be null
     * @return an {@link Optional} containing the matching {@link TapDto}, or empty if not found
     * @throws NullPointerException if {@code tapId} is {@code null}
     */
    @Override
    public Optional<TapDto> findById(String tapId) {
        Objects.requireNonNull(tapId, "tapId must not be null");
        return store.findById(tapId);
    }

    /**
     * Returns all {@link TapDto} entries currently present in the store.
     *
     * @return list of all stored {@link TapDto} records
     */
    @Override
    public List<TapDto> findAll() {
        return store.findAll();
    }

    /**
     * Checks whether a tap with the given identifier exists in the store.
     *
     * @param tapId identifier of the tap; must not be null
     * @return {@code true} if a tap with {@code tapId} exists, {@code false} otherwise
     * @throws NullPointerException if {@code tapId} is {@code null}
     */
    @Override
    public boolean exists(String tapId) {
        Objects.requireNonNull(tapId, "tapId must not be null");
        return store.exists(tapId);
    }
}
EOF

cat << 'EOF' > jdk/src/main/java/com/festivaltap/persistence/JDKTapEventStore.java
package com.festivaltap.persistence;

import com.festivaltap.core.ports.dto.TapEventDto;
import com.festivaltap.core.ports.exception.TapConflictException;
import com.festivaltap.core.ports.out.TapEventFetchingPort;
import com.festivaltap.core.ports.out.TapEventPublishingPort;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.exception.DuplicateEventException;
import com.sugarcoatlabs.persistence.exception.OptimisticConcurrencyException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Package-private holder grouping pure-JDK port adapters over an {@link EventStreamEngine}
 * for {@link TapEventDto} streams.
 *
 * <h2>Nested Types</h2>
 * <ol>
 *   <li>{@link FetchingAdapter} &mdash; implements {@link TapEventFetchingPort} for reading tap
 *       events and sequence numbers.</li>
 *   <li>{@link PublishingAdapter} &mdash; implements {@link TapEventPublishingPort} for appending
 *       tap events with optimistic concurrency and duplicate-event translation.</li>
 * </ol>
 */
final class JDKTapEventStore {

    private JDKTapEventStore() {
    }

    /**
     * Pure-JDK {@link TapEventFetchingPort} adapter delegating read and sequence queries to an
     * {@link EventStreamEngine}.
     *
     * <h2>Methods</h2>
     * <ol>
     *   <li>{@link #streamForTap(String)} &mdash; returns all persisted events for a tap.</li>
     *   <li>{@link #getCurrentSequenceNumber(String)} &mdash; returns the current sequence number
     *       for a tap.</li>
     * </ol>
     */
    static final class FetchingAdapter implements TapEventFetchingPort {

        private final EventStreamEngine<String, UUID, TapEventDto> stream;

        /**
         * Creates a fetching adapter backed by the given event stream engine.
         *
         * @param stream event stream engine keyed by tap ID and event {@link UUID}; must not be null
         * @throws NullPointerException if {@code stream} is {@code null}
         */
        FetchingAdapter(EventStreamEngine<String, UUID, TapEventDto> stream) {
            this.stream = Objects.requireNonNull(stream, "stream must not be null");
        }

        /**
         * Returns the ordered list of {@link TapEventDto} records for the specified tap.
         *
         * @param tapId identifier of the tap; must not be null
         * @return list of events for the given tap
         * @throws NullPointerException if {@code tapId} is {@code null}
         */
        @Override
        public List<TapEventDto> streamForTap(String tapId) {
            Objects.requireNonNull(tapId, "tapId must not be null");
            return stream.stream(tapId);
        }

        /**
         * Returns the latest sequence number recorded for the specified tap.
         *
         * @param tapId identifier of the tap; must not be null
         * @return current sequence number for the tap
         * @throws NullPointerException if {@code tapId} is {@code null}
         */
        @Override
        public long getCurrentSequenceNumber(String tapId) {
            Objects.requireNonNull(tapId, "tapId must not be null");
            return stream.currentSequence(tapId);
        }
    }

    /**
     * Pure-JDK {@link TapEventPublishingPort} adapter delegating event appends to an
     * {@link EventStreamEngine} and translating stream conflicts into {@link TapConflictException}.
     *
     * <h2>Methods</h2>
     * <ol>
     *   <li>{@link #append(TapEventDto, long)} &mdash; appends a {@link TapEventDto} at an
     *       expected sequence number, translating concurrency or duplicate errors into
     *       {@link TapConflictException}.</li>
     * </ol>
     */
    static final class PublishingAdapter implements TapEventPublishingPort {

        private final EventStreamEngine<String, UUID, TapEventDto> stream;

        /**
         * Creates a publishing adapter backed by the given event stream engine.
         *
         * @param stream event stream engine keyed by tap ID and event {@link UUID}; must not be null
         * @throws NullPointerException if {@code stream} is {@code null}
         */
        PublishingAdapter(EventStreamEngine<String, UUID, TapEventDto> stream) {
            this.stream = Objects.requireNonNull(stream, "stream must not be null");
        }

        /**
         * Appends a {@link TapEventDto} to the tap's event stream when the expected sequence
         * number matches and the event ID is not a duplicate.
         *
         * @param event event DTO to append; must not be null
         * @param expectedSequenceNumber expected current stream sequence number before appending
         * @throws NullPointerException if {@code event} is {@code null}
         * @throws TapConflictException if {@link OptimisticConcurrencyException} or
         *         {@link DuplicateEventException} occurs
         */
        @Override
        public void append(TapEventDto event, long expectedSequenceNumber) {
            Objects.requireNonNull(event, "event must not be null");
            try {
                stream.append(
                        event.tapId(),
                        event.eventId(),
                        expectedSequenceNumber,
                        event.sequenceNumber(),
                        event
                );
            } catch (OptimisticConcurrencyException | DuplicateEventException ex) {
                throw new TapConflictException(
                        "Conflict appending event " + event.eventId() + " for tap " + event.tapId()
                                + " at expected sequence " + expectedSequenceNumber,
                        ex
                );
            }
        }
    }
}
EOF

cat << 'EOF' > aws/src/main/java/com/festivaltap/persistence/aws/AwsPersistenceBackend.java
package com.festivaltap.persistence.aws;

import com.festivaltap.core.ports.dto.TapDto;
import com.festivaltap.core.ports.dto.TapEventDto;
import com.festivaltap.persistence.PersistenceEngine;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDb;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.Objects;
import java.util.UUID;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

/**
 * AWS DynamoDB {@link PersistenceEngine} implementation that wires generic
 * {@code sugarcoat-labs} DynamoDB state store and event stream engines to
 * {@code festival-tap} boundary DTOs ({@link TapDto} and {@link TapEventDto}).
 *
 * <p>This class acts as a thin wiring adapter over {@link DynamoDb} and does not
 * re-test underlying DynamoDB engine behavior already verified by {@code sugarcoat-labs}.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #tables(DynamoDbClient, String, String, DynamoDbTapCodec, DynamoDbTapEventCodec)}
 *       &mdash; creates a backend wired to the specified DynamoDB tables and codecs.</li>
 *   <li>{@link #tapStateStore()} &mdash; returns the {@link StateStoreEngine} used for tap
 *       configuration state.</li>
 *   <li>{@link #tapEventStream()} &mdash; returns the {@link EventStreamEngine} used for tap
 *       event streams.</li>
 * </ol>
 */
public final class AwsPersistenceBackend implements PersistenceEngine {

    private final StateStoreEngine<String, TapDto> stateStore;
    private final EventStreamEngine<String, UUID, TapEventDto> eventStream;

    private AwsPersistenceBackend(
            StateStoreEngine<String, TapDto> stateStore,
            EventStreamEngine<String, UUID, TapEventDto> eventStream
    ) {
        this.stateStore = Objects.requireNonNull(stateStore, "stateStore must not be null");
        this.eventStream = Objects.requireNonNull(eventStream, "eventStream must not be null");
    }

    /**
     * Builds an {@link AwsPersistenceBackend} configured against the given DynamoDB tables
     * and record codecs.
     *
     * @param dynamoDbClient AWS SDK v2 DynamoDB client used to access the tables; must not be null
     * @param tapTableName name of the DynamoDB table storing {@link TapDto} state; must not be null
     * @param eventTableName name of the DynamoDB table storing {@link TapEventDto} events; must not be null
     * @param tapCodec codec encoding and decoding {@link TapDto} values; must not be null
     * @param tapEventCodec codec encoding and decoding {@link TapEventDto} values; must not be null
     * @return a configured {@link AwsPersistenceBackend} instance
     * @throws NullPointerException if any argument is {@code null}
     */
    public static AwsPersistenceBackend tables(
            DynamoDbClient dynamoDbClient,
            String tapTableName,
            String eventTableName,
            DynamoDbTapCodec tapCodec,
            DynamoDbTapEventCodec tapEventCodec
    ) {
        Objects.requireNonNull(dynamoDbClient, "dynamoDbClient must not be null");
        Objects.requireNonNull(tapTableName, "tapTableName must not be null");
        Objects.requireNonNull(eventTableName, "eventTableName must not be null");
        Objects.requireNonNull(tapCodec, "tapCodec must not be null");
        Objects.requireNonNull(tapEventCodec, "tapEventCodec must not be null");

        StateStoreEngine<String, TapDto> store = DynamoDb.client(dynamoDbClient)
                .table(tapTableName)
                .stateStore(DynamoDbCodec.strings(), tapCodec);

        EventStreamEngine<String, UUID, TapEventDto> stream = DynamoDb.client(dynamoDbClient)
                .table(eventTableName)
                .eventStream(DynamoDbCodec.strings(), DynamoDbCodec.uuids(), tapEventCodec);

        return new AwsPersistenceBackend(store, stream);
    }

    /**
     * Returns the DynamoDB-backed state store engine for {@link TapDto} entries keyed by tap ID.
     *
     * @return the configured {@link StateStoreEngine} instance
     */
    @Override
    public StateStoreEngine<String, TapDto> tapStateStore() {
        return stateStore;
    }

    /**
     * Returns the DynamoDB-backed event stream engine for {@link TapEventDto} entries partitioned
     * by tap ID and keyed by event {@link UUID}.
     *
     * @return the configured {@link EventStreamEngine} instance
     */
    @Override
    public EventStreamEngine<String, UUID, TapEventDto> tapEventStream() {
        return eventStream;
    }
}
EOF

cat << 'EOF' > aws/src/main/java/com/festivaltap/persistence/aws/DynamoDbTapCodec.java
package com.festivaltap.persistence.aws;

import com.festivaltap.core.ports.dto.TapDto;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import java.util.Objects;

/**
 * Zero-framework {@link DynamoDbCodec} converting {@link TapDto} instances to and from
 * pipe-delimited strings ({@code id|flowVolume}) for DynamoDB storage.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #encode(TapDto)} &mdash; serializes a {@link TapDto} into a delimited string.</li>
 *   <li>{@link #decode(String)} &mdash; parses a delimited string back into a {@link TapDto}.</li>
 * </ol>
 */
public final class DynamoDbTapCodec implements DynamoDbCodec<TapDto> {

    /**
     * Encodes a {@link TapDto} as {@code <id>|<flowVolume>}.
     *
     * @param item tap DTO to encode; must not be null
     * @return pipe-delimited string representation of the tap
     * @throws NullPointerException if {@code item} is {@code null}
     */
    @Override
    public String encode(TapDto item) {
        Objects.requireNonNull(item, "item must not be null");
        return item.id() + "|" + Double.toString(item.flowVolume());
    }

    /**
     * Decodes a pipe-delimited string ({@code <id>|<flowVolume>}) into a {@link TapDto}.
     *
     * @param raw encoded string to decode; must not be null
     * @return decoded {@link TapDto} instance
     * @throws NullPointerException if {@code raw} is {@code null}
     * @throws IllegalArgumentException if the delimiter is missing or the flow volume is not a valid {@code double}
     */
    @Override
    public TapDto decode(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        int sep = raw.indexOf('|');
        if (sep < 0) {
            throw new IllegalArgumentException("Invalid encoded TapDto: " + raw);
        }
        String id = raw.substring(0, sep);
        double flowVolume = Double.parseDouble(raw.substring(sep + 1));
        return new TapDto(id, flowVolume);
    }
}
EOF

cat << 'EOF' > aws/src/main/java/com/festivaltap/persistence/aws/DynamoDbTapEventCodec.java
package com.festivaltap.persistence.aws;

import com.festivaltap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Zero-framework {@link DynamoDbCodec} converting {@link TapEventDto} instances to and from
 * pipe-delimited strings ({@code sequenceNumber|eventId|tapId|status|occurredAt}) for
 * DynamoDB storage.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #encode(TapEventDto)} &mdash; serializes a {@link TapEventDto} into a delimited string.</li>
 *   <li>{@link #decode(String)} &mdash; parses a delimited string back into a {@link TapEventDto}.</li>
 * </ol>
 */
public final class DynamoDbTapEventCodec implements DynamoDbCodec<TapEventDto> {

    /**
     * Encodes a {@link TapEventDto} as
     * {@code <sequenceNumber>|<eventId>|<tapId>|<status>|<occurredAt>}.
     *
     * @param item tap event DTO to encode; must not be null
     * @return pipe-delimited string representation of the tap event
     * @throws NullPointerException if {@code item} is {@code null}
     */
    @Override
    public String encode(TapEventDto item) {
        Objects.requireNonNull(item, "item must not be null");
        return item.sequenceNumber()
                + "|" + item.eventId()
                + "|" + item.tapId()
                + "|" + item.status()
                + "|" + item.occurredAt();
    }

    /**
     * Decodes a pipe-delimited string
     * ({@code <sequenceNumber>|<eventId>|<tapId>|<status>|<occurredAt>}) into a
     * {@link TapEventDto}.
     *
     * @param raw encoded string to decode; must not be null
     * @return decoded {@link TapEventDto} instance
     * @throws NullPointerException if {@code raw} is {@code null}
     * @throws IllegalArgumentException if the string does not contain five pipe-delimited parts
     *         or any field fails parsing ({@code long}, {@link UUID}, or {@link Instant})
     */
    @Override
    public TapEventDto decode(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        String[] parts = raw.split("\\|", 5);
        if (parts.length != 5) {
            throw new IllegalArgumentException("Invalid encoded TapEventDto: " + raw);
        }
        return new TapEventDto(
                Long.parseLong(parts[0]),
                UUID.fromString(parts[1]),
                parts[2],
                parts[3],
                Instant.parse(parts[4])
        );
    }
}
EOF

cat << 'EOF' > jdk/src/test/java/com/festivaltap/persistence/AbstractPersistenceContractTest.java
package com.festivaltap.persistence;

import com.festivaltap.core.ports.dto.TapDto;
import com.festivaltap.core.ports.dto.TapEventDto;
import com.festivaltap.core.ports.exception.InvalidTapCommandException;
import com.festivaltap.core.ports.exception.TapConflictException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Smoke and wiring contract suite verifying that {@link Persistence#using(PersistenceEngine)}
 * wires outbound port adapters cleanly over a {@link PersistenceEngine}, relying on the underlying
 * persistence engines for low-level storage and concurrency guarantees.
 *
 * <p>Subclasses implement {@link #createEngine()} to supply a backend instance and define
 * backend-specific tests directly on the subclass so wiring checks and backend tests run together
 * in one test class.
 *
 * <h2>Contract methods</h2>
 * <ul>
 *   <li>{@link #createEngine()} &mdash; supplies the {@link PersistenceEngine} instance used to wire
 *       the port adapters.</li>
 *   <li>{@link #registryAndDuplicateRejectionWorkViaUnifiedEntryPoint()} &mdash; smoke-checks tap
 *       registration, lookup, listing, existence checks, and duplicate rejection via
 *       {@link Persistence.Adapters#tapRegistry()}.</li>
 *   <li>{@link #eventStreamOrderingAndConflictTranslationWorkViaUnifiedEntryPoint()} &mdash;
 *       smoke-checks event appending, sequence progression, stream reading, and conflict translation
 *       via {@link Persistence.Adapters#tapEventPublishing()} and
 *       {@link Persistence.Adapters#tapEventFetching()}.</li>
 * </ul>
 */
public abstract class AbstractPersistenceContractTest {

    /**
     * Creates a {@link PersistenceEngine} instance used to wire adapters for a test case.
     *
     * @return a configured {@link PersistenceEngine} instance
     */
    protected abstract PersistenceEngine createEngine();

    /**
     * Smoke-checks tap registration, lookup, listing, existence checks, and duplicate rejection
     * through {@link Persistence.Adapters#tapRegistry()}.
     */
    @Test
    public void registryAndDuplicateRejectionWorkViaUnifiedEntryPoint() {
        Persistence.Adapters adapters = Persistence.using(createEngine());
        TapDto tap = new TapDto("tap-1", 12.5);

        adapters.tapRegistry().save(tap);

        assertTrue(adapters.tapRegistry().exists("tap-1"));
        assertEquals(tap, adapters.tapRegistry().findById("tap-1").orElseThrow());
        assertEquals(List.of(tap), adapters.tapRegistry().findAll());
        final var tapRegistry = adapters.tapRegistry();
        assertThrows(InvalidTapCommandException.class, () -> tapRegistry.save(tap));
    }

    /**
     * Smoke-checks event appending, sequence progression, stream reading, and conflict translation
     * through {@link Persistence.Adapters#tapEventPublishing()} and
     * {@link Persistence.Adapters#tapEventFetching()}.
     */
    @Test
    public void eventStreamOrderingAndConflictTranslationWorkViaUnifiedEntryPoint() {
        Persistence.Adapters adapters = Persistence.using(createEngine());
        TapEventDto first = new TapEventDto(1L, UUID.randomUUID(), "tap-1", "POURED", Instant.now());
        TapEventDto second = new TapEventDto(2L, UUID.randomUUID(), "tap-1", "POURED", Instant.now());

        adapters.tapEventPublishing().append(first, 1L);
        adapters.tapEventPublishing().append(second, 2L);

        assertEquals(2L, adapters.tapEventFetching().getCurrentSequenceNumber("tap-1"));
        assertEquals(List.of(first, second), adapters.tapEventFetching().streamForTap("tap-1"));
        final var eventPublishing = adapters.tapEventPublishing();
        assertThrows(TapConflictException.class, () -> eventPublishing.append(second, 2L));
    }
}
EOF

cat << 'EOF' > jdk/src/test/java/com/festivaltap/persistence/PersistenceUsingJdkTest.java
package com.festivaltap.persistence;

import com.festivaltap.core.ports.dto.TapDto;
import com.festivaltap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.Jdk;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * JDK backend test suite extending {@link AbstractPersistenceContractTest} to run shared
 * {@link Persistence#using(PersistenceEngine)} wiring checks over an in-memory {@link Jdk}
 * pipeline alongside JDK-specific assertions.
 *
 * <h2>Engine &amp; tests</h2>
 * <ul>
 *   <li>{@link #createEngine()} &mdash; builds a fresh in-memory {@link PersistenceEngine} backed
 *       by {@link Jdk#inMemory()}.</li>
 *   <li>{@link #jdkBackendProvidesNonNullEngines()} &mdash; verifies that the JDK engine exposes
 *       non-null state store and event stream engines.</li>
 * </ul>
 */
class PersistenceUsingJdkTest extends AbstractPersistenceContractTest {

    /**
     * Creates a fresh in-memory {@link PersistenceEngine} backed by {@link Jdk#inMemory()}.
     *
     * @return a configured {@link PersistenceEngine} using in-memory JDK engines
     */
    @Override
    protected PersistenceEngine createEngine() {
        var pipeline = Jdk.inMemory();
        return new PersistenceEngine() {
            @Override
            public StateStoreEngine<String, TapDto> tapStateStore() {
                return pipeline.stateStore();
            }

            @Override
            public EventStreamEngine<String, UUID, TapEventDto> tapEventStream() {
                return pipeline.eventStream();
            }
        };
    }

    /**
     * Verifies that {@link #createEngine()} exposes non-null {@link StateStoreEngine} and
     * {@link EventStreamEngine} instances.
     */
    @Test
    void jdkBackendProvidesNonNullEngines() {
        var backend = createEngine();
        assertNotNull(backend.tapStateStore());
        assertNotNull(backend.tapEventStream());
    }
}
EOF

cat << 'EOF' > aws/src/test/java/com/festivaltap/persistence/aws/PersistenceUsingAwsTest.java
package com.festivaltap.persistence.aws;

import com.festivaltap.core.ports.dto.TapDto;
import com.festivaltap.core.ports.dto.TapEventDto;
import com.festivaltap.persistence.AbstractPersistenceContractTest;
import com.festivaltap.persistence.Persistence;
import com.festivaltap.persistence.PersistenceEngine;
import com.sugarcoatlabs.persistence.Jdk;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * AWS test suite extending {@link AbstractPersistenceContractTest} to verify
 * {@link Persistence#using(PersistenceEngine)} wiring, JPMS module accessibility, and
 * {@link DynamoDbTapCodec} / {@link DynamoDbTapEventCodec} round-trips without
 * re-testing DynamoDB engine behavior already verified in {@code sugarcoat-labs}.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #createEngine()} &mdash; provides a {@link PersistenceEngine} instance for
 *       running inherited adapter wiring and contract checks.</li>
 *   <li>{@link #tapCodecRoundTripsString()} &mdash; verifies encoding and decoding of
 *       {@link TapDto} via {@link DynamoDbTapCodec}.</li>
 *   <li>{@link #tapEventCodecRoundTripsString()} &mdash; verifies encoding and decoding of
 *       {@link TapEventDto} via {@link DynamoDbTapEventCodec}.</li>
 *   <li>{@link #persistenceUsingContractMatchesAdaptersType()} &mdash; verifies that
 *       {@link Persistence.Adapters} is accessible in the AWS test module.</li>
 * </ol>
 */
class PersistenceUsingAwsTest extends AbstractPersistenceContractTest {

    /**
     * Supplies an in-memory {@link PersistenceEngine} backed by {@link Jdk#inMemory()} to
     * exercise shared adapter wiring without re-testing DynamoDB engine behavior verified in
     * {@code sugarcoat-labs}.
     *
     * @return a configured {@link PersistenceEngine} instance
     */
    @Override
    protected PersistenceEngine createEngine() {
        var pipeline = Jdk.inMemory();
        return new PersistenceEngine() {
            @Override
            public StateStoreEngine<String, TapDto> tapStateStore() {
                return pipeline.stateStore();
            }

            @Override
            public EventStreamEngine<String, UUID, TapEventDto> tapEventStream() {
                return pipeline.eventStream();
            }
        };
    }

    /**
     * Verifies round-trip string serialization and deserialization for {@link TapDto} using
     * {@link DynamoDbTapCodec}.
     */
    @Test
    void tapCodecRoundTripsString() {
        var codec = new DynamoDbTapCodec();
        var original = new TapDto("tap-aws-1", 25.5);

        var encoded = codec.encode(original);
        var decoded = codec.decode(encoded);

        assertEquals(original, decoded);
        assertEquals("tap-aws-1|25.5", encoded);
    }

    /**
     * Verifies round-trip string serialization and deserialization for {@link TapEventDto} using
     * {@link DynamoDbTapEventCodec}.
     */
    @Test
    void tapEventCodecRoundTripsString() {
        var codec = new DynamoDbTapEventCodec();
        var eventId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        var occurredAt = Instant.parse("2026-11-30T04:00:00Z");
        var original = new TapEventDto(3L, eventId, "tap-aws-1", "POURED", occurredAt);

        var encoded = codec.encode(original);
        var decoded = codec.decode(encoded);

        assertEquals(original, decoded);
        assertEquals("3|11111111-1111-1111-1111-111111111111|tap-aws-1|POURED|2026-11-30T04:00:00Z", encoded);
    }

    /**
     * Verifies that {@link Persistence.Adapters} is resolved and accessible in the AWS test module.
     */
    @Test
    void persistenceUsingContractMatchesAdaptersType() {
        assertNotNull(Persistence.Adapters.class);
    }
}
EOF

git status
git add -A
git commit -m "fix(persistence): use com.festivaltap.core.ports package names"
git push origin main