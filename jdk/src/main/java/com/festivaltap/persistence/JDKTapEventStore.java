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

final class JDKTapEventStore {

    private JDKTapEventStore() {
    }

    static final class FetchingAdapter implements TapEventFetchingPort {

        private final EventStreamEngine<String, UUID, TapEventDto> stream;

        FetchingAdapter(EventStreamEngine<String, UUID, TapEventDto> stream) {
            this.stream = Objects.requireNonNull(stream, "stream must not be null");
        }

        @Override
        public List<TapEventDto> streamForTap(String tapId) {
            Objects.requireNonNull(tapId, "tapId must not be null");
            return stream.stream(tapId);
        }

        @Override
        public long getCurrentSequenceNumber(String tapId) {
            Objects.requireNonNull(tapId, "tapId must not be null");
            return stream.currentSequence(tapId);
        }
    }

    static final class PublishingAdapter implements TapEventPublishingPort {

        private final EventStreamEngine<String, UUID, TapEventDto> stream;

        PublishingAdapter(EventStreamEngine<String, UUID, TapEventDto> stream) {
            this.stream = Objects.requireNonNull(stream, "stream must not be null");
        }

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
