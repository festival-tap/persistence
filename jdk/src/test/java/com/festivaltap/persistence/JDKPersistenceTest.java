package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.festival.tap.core.ports.exception.InvalidTapCommandException;
import com.festival.tap.core.ports.exception.TapConflictException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JDKPersistenceTest {

    @Test
    void registrySavesAndRejectsDuplicates() {
        Persistence.Adapters adapters = Persistence.jdk();
        TapDto tap = new TapDto("tap-1", 0.05);

        adapters.tapRegistry().save(tap);
        assertTrue(adapters.tapRegistry().exists("tap-1"));
        assertEquals(tap, adapters.tapRegistry().findById("tap-1").orElseThrow());
        assertThrows(InvalidTapCommandException.class, () -> adapters.tapRegistry().save(tap));
    }

    @Test
    void eventStoreAppendsInOrderAndTranslatesConflicts() {
        Persistence.Adapters adapters = Persistence.jdk();
        String tapId = "tap-1";

        TapEventDto first = new TapEventDto(1L, UUID.randomUUID(), tapId, "open", Instant.now());
        adapters.tapEventPublishing().append(first, 1L);

        assertEquals(1L, adapters.tapEventFetching().getCurrentSequenceNumber(tapId));
        assertEquals(List.of(first), adapters.tapEventFetching().streamForTap(tapId));

        TapEventDto conflicting = new TapEventDto(2L, UUID.randomUUID(), tapId, "closed", Instant.now());
        assertThrows(TapConflictException.class, () -> adapters.tapEventPublishing().append(conflicting, 1L));
    }
}
