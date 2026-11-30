package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.festival.tap.core.ports.exception.InvalidTapCommandException;
import com.festival.tap.core.ports.exception.TapConflictException;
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
