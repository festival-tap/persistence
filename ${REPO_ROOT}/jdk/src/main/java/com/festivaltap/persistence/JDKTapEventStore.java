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
