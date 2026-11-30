package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Abstract contract test suite for any {@link PersistenceEngineFactory} realization
 * ({@code jdk}, {@code aws}, or custom engine factories).
 *
 * <p><strong>Purpose:</strong> The underlying {@link StateStoreEngine} and
 * {@link EventStreamEngine} implementations in {@code sugarcoat-labs} are already
 * exhaustively tested by their own suites. This abstract contract verifies that a
 * concrete {@link PersistenceEngineFactory} produces isolated engines for
 * {@link TapDto} and {@link TapEventDto} and supports core happy-path operations
 * consistently across backend realizations.
 *
 * <h2>Contract Test Methods</h2>
 * <ul>
 *   <li>{@link #createsIsolatedEngineInstancesPerInvocation()} — Verifies that each factory
 *       invocation yields distinct, non-shared engine instances with independent state.</li>
 *   <li>{@link #tapStateStoreSupportsHappyPathCrudOperations()} — Verifies create, lookup,
 *       existence check, replacement, listing, and deletion on {@link TapDto} records.</li>
 *   <li>{@link #tapEventStreamSupportsHappyPathAppendAndChronologicalReads()} — Verifies
 *       empty initial stream state, sequential 1-indexed appends, sequence tracking, and
 *       chronological reads of {@link TapEventDto} entries.</li>
 * </ul>
 */
public abstract class AbstractPersistenceEngineFactoryTest {

    protected PersistenceEngineFactory factory;

    /**
     * Supplies the concrete {@link PersistenceEngineFactory} under test.
     *
     * @return a configured {@link PersistenceEngineFactory} instance
     */
    protected abstract PersistenceEngineFactory createFactory();

    @BeforeEach
    void setUpFactory() {
        this.factory = Objects.requireNonNull(createFactory(), "createFactory() must not return null");
    }

    @Test
    void createsIsolatedEngineInstancesPerInvocation() {
        StateStoreEngine<String, TapDto> storeA = factory.createTapStateStore();
        StateStoreEngine<String, TapDto> storeB = factory.createTapStateStore();
        EventStreamEngine<String, UUID, TapEventDto> streamA = factory.createTapEventStream();
        EventStreamEngine<String, UUID, TapEventDto> streamB = factory.createTapEventStream();

        assertNotNull(storeA);
        assertNotNull(storeB);
        assertNotSame(storeA, storeB);

        assertNotNull(streamA);
        assertNotNull(streamB);
        assertNotSame(streamA, streamB);

        TapDto tap = new TapDto("tap-01", 0.05);
        storeA.putIfAbsent(tap.id(), tap);

        assertTrue(storeA.exists("tap-01"));
        assertFalse(storeB.exists("tap-01"));
    }

    @Test
    void tapStateStoreSupportsHappyPathCrudOperations() {
        StateStoreEngine<String, TapDto> stateStore = factory.createTapStateStore();

        TapDto tap1 = new TapDto("tap-01", 0.05);
        TapDto tap2 = new TapDto("tap-02", 0.08);

        stateStore.putIfAbsent(tap1.id(), tap1);
        stateStore.put(tap2.id(), tap2);

        assertTrue(stateStore.exists("tap-01"));
        assertEquals(Optional.of(tap1), stateStore.findById("tap-01"));
        assertEquals(2, stateStore.findAll().size());

        TapDto updatedTap1 = new TapDto("tap-01", 0.10);
        stateStore.replace("tap-01", updatedTap1);
        assertEquals(Optional.of(updatedTap1), stateStore.findById("tap-01"));

        assertTrue(stateStore.deleteById("tap-02"));
        assertFalse(stateStore.exists("tap-02"));
        assertEquals(List.of(updatedTap1), stateStore.findAll());
    }

    @Test
    void tapEventStreamSupportsHappyPathAppendAndChronologicalReads() {
        EventStreamEngine<String, UUID, TapEventDto> eventStream = factory.createTapEventStream();
        String tapId = "tap-01";

        assertEquals(0L, eventStream.currentSequence(tapId));
        assertTrue(eventStream.stream(tapId).isEmpty());

        TapEventDto opened = new TapEventDto(
                1L,
                UUID.randomUUID(),
                tapId,
                "open",
                Instant.parse("2026-11-29T21:00:00Z")
        );
        TapEventDto poured = new TapEventDto(
                2L,
                UUID.randomUUID(),
                tapId,
                "dispensed",
                Instant.parse("2026-11-29T21:01:00Z")
        );
        TapEventDto closed = new TapEventDto(
                3L,
                UUID.randomUUID(),
                tapId,
                "closed",
                Instant.parse("2026-11-29T21:02:00Z")
        );

        eventStream.append(tapId, opened.eventId(), opened.sequenceNumber(), 1L, opened);
        eventStream.append(tapId, poured.eventId(), poured.sequenceNumber(), 2L, poured);
        eventStream.append(tapId, closed.eventId(), closed.sequenceNumber(), 3L, closed);

        assertEquals(3L, eventStream.currentSequence(tapId));
        assertEquals(List.of(opened, poured, closed), eventStream.stream(tapId));
    }
}