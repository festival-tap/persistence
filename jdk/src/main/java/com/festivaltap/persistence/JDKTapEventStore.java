package com.festivaltap.persistence;

import com.festival.tap.core.ports.dto.TapEventDto;
import com.festival.tap.core.ports.exception.TapConflictException;
import com.festival.tap.core.ports.out.TapEventFetchingPort;
import com.festival.tap.core.ports.out.TapEventPublishingPort;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.exception.DuplicateEventException;
import com.sugarcoatlabs.persistence.exception.OptimisticConcurrencyException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Package-private holder grouping pure-JDK port adapters over an {@link EventStreamEngine}
 * for {@link TapEventDto} streams.
 */
final class JDKTapEventStore {

    private static final String SEQUENCE_CONFLICT_CODE = "SEQUENCE_CONFLICT";

    private JDKTapEventStore() {
    }

    static final class FetchingAdapter implements TapEventFetchingPort {

        private final EventStreamEngine<String, UUID, TapEventDto> stream;

        FetchingAdapter(EventStreamEngine<String, UUID, TapEventDto> stream) {
            this.stream = Objects.requireNonNull(stream, "stream must not be null");
        }

        @Override
        public long getCurrentSequenceNumber(String tapId) {
            requireNonBlankTapId(tapId);
            return stream.currentSequence(tapId);
        }

        @Override
        public List<TapEventDto> streamForTap(String tapId) {
            requireNonBlankTapId(tapId);
            return List.copyOf(stream.stream(tapId));
        }
    }

    static final class PublishingAdapter implements TapEventPublishingPort {

        private final EventStreamEngine<String, UUID, TapEventDto> stream;

        PublishingAdapter(EventStreamEngine<String, UUID, TapEventDto> stream) {
            this.stream = Objects.requireNonNull(stream, "stream must not be null");
        }

        @Override
        public void append(TapEventDto event, long expectedSequenceNumber) {
            if (event == null) {
                throw new IllegalArgumentException("event must not be null");
            }
            if (expectedSequenceNumber < 1L) {
                throw new IllegalArgumentException("expectedSequenceNumber must be >= 1, got: " + expectedSequenceNumber);
            }
            requireNonBlankTapId(event.tapId());
            if (event.eventId() == null) {
                throw new IllegalArgumentException("event.eventId must not be null");
            }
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
                        SEQUENCE_CONFLICT_CODE,
                        ex
                );
            }
        }
    }

    private static void requireNonBlankTapId(String tapId) {
        if (tapId == null || tapId.isBlank()) {
            throw new IllegalArgumentException("tapId must not be null or blank");
        }
    }
}
