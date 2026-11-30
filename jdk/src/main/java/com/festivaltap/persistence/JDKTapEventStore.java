package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapEventDto;
import com.festival.tap.core.ports.exception.TapConflictException;
import com.festival.tap.core.ports.out.TapEventFetchingPort;
import com.festival.tap.core.ports.out.TapEventPublishingPort;
import com.sugarcoatlabs.persistence.Jdk;
import com.sugarcoatlabs.persistence.PersistenceEngines;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.exception.DuplicateEventException;
import com.sugarcoatlabs.persistence.exception.OptimisticConcurrencyException;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class JDKTapEventStore implements TapEventFetchingPort, TapEventPublishingPort {

    private final EventStreamEngine<String, UUID, TapEventDto> eventStream;

    public JDKTapEventStore() {
        this(PersistenceEngines.using(Jdk.inMemory()).eventStream());
    }

    public JDKTapEventStore(EventStreamEngine<String, UUID, TapEventDto> eventStream) {
        this.eventStream = Objects.requireNonNull(eventStream, "eventStream must not be null");
    }

    @Override
    public void append(TapEventDto event, long expectedSequenceNumber) {
        if (event == null) {
            throw new IllegalArgumentException("TapEventDto must not be null");
        }
        if (expectedSequenceNumber < 1) {
            throw new IllegalArgumentException("expectedSequenceNumber must be >= 1");
        }
        Objects.requireNonNull(event.eventId(), "TapEventDto.eventId must not be null");
        try {
            eventStream.append(
                    event.tapId(),
                    event.eventId(),
                    event.sequenceNumber(),
                    expectedSequenceNumber,
                    event
            );
        } catch (OptimisticConcurrencyException | DuplicateEventException ex) {
            throw new TapConflictException(
                    "Sequence or duplicate event conflict for tapId=" + event.tapId()
                            + ", expectedSequence=" + expectedSequenceNumber
                            + ", currentSequence=" + eventStream.currentSequence(event.tapId()),
                    "SEQUENCE_CONFLICT",
                    ex
            );
        }
    }

    @Override
    public long getCurrentSequenceNumber(String tapId) {
        validateTapId(tapId);
        return eventStream.currentSequence(tapId);
    }

    @Override
    public List<TapEventDto> streamForTap(String tapId) {
        validateTapId(tapId);
        return eventStream.stream(tapId);
    }

    private static void validateTapId(String tapId) {
        if (tapId == null || tapId.isBlank()) {
            throw new IllegalArgumentException("tapId must not be null or blank");
        }
    }
}
