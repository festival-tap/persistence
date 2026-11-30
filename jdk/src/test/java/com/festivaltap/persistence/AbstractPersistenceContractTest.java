package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.festival.tap.core.ports.exception.InvalidTapCommandException;
import com.festival.tap.core.ports.exception.PortErrorCategory;
import com.festival.tap.core.ports.exception.TapConflictException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class AbstractPersistenceContractTest {

    protected abstract PersistenceEngine createEngine();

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
        assertThrows(IllegalArgumentException.class, () -> tapRegistry.findById(" "));
    }

    @Test
    public void eventStreamOrderingAndConflictTranslationWorkViaUnifiedEntryPoint() {
        Persistence.Adapters adapters = Persistence.using(createEngine());
        TapEventDto first = new TapEventDto(1L, UUID.randomUUID(), "tap-1", "open", Instant.now());
        TapEventDto second = new TapEventDto(2L, UUID.randomUUID(), "tap-1", "close", Instant.now());

        adapters.tapEventPublishing().append(first, 1L);
        adapters.tapEventPublishing().append(second, 2L);

        assertEquals(2L, adapters.tapEventFetching().getCurrentSequenceNumber("tap-1"));
        assertEquals(List.of(first, second), adapters.tapEventFetching().streamForTap("tap-1"));

        final var eventPublishing = adapters.tapEventPublishing();
        TapConflictException conflict = assertThrows(
                TapConflictException.class,
                () -> eventPublishing.append(second, 2L)
        );
        assertEquals(PortErrorCategory.CONFLICT, conflict.category());
        assertEquals("SEQUENCE_CONFLICT", conflict.errorCode());
        assertThrows(IllegalArgumentException.class, () -> eventPublishing.append(second, 0L));
    }
}
