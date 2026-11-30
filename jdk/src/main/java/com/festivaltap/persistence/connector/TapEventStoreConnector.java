package com.festivaltap.persistence.connector;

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
 * Connector that adapts the outbound event-store ports ({@link TapEventPublishingPort} and
 * {@link TapEventFetchingPort}) onto a generic {@link EventStreamEngine}
 * ({@code EventStreamEngine<String, UUID, TapEventDto>}).
 *
 * <h2>What Is Connected &amp; Transformed</h2>
 * <ul>
 *   <li><strong>Outbound Ports (Consumer Side):</strong> Implements
 *       {@link TapEventPublishingPort#append(TapEventDto, long)},
 *       {@link TapEventFetchingPort#getCurrentSequenceNumber(String)}, and
 *       {@link TapEventFetchingPort#streamForTap(String)}.</li>
 *   <li><strong>Persistence Engine (Provider Side):</strong> Delegates to
 *       {@link EventStreamEngine}{@code <String, UUID, TapEventDto>}, where:
 *       <ul>
 *         <li>{@code String} is the stream partition identifier (mapped from {@link TapEventDto#tapId()}
 *             or the {@code tapId} query parameter),</li>
 *         <li>{@link UUID} is the unique event identifier (mapped from {@link TapEventDto#eventId()}), and</li>
 *         <li>{@link TapEventDto} is the immutable event payload stored in sequence order.</li>
 *       </ul>
 *   </li>
 *   <li><strong>Command &amp; Argument Transformation:</strong> Validates non-null {@link TapEventDto},
 *       {@code expectedSequenceNumber >= 1}, non-null {@link TapEventDto#eventId()}, and
 *       non-null/non-blank {@code tapId}, decomposing {@link TapEventDto} fields into
 *       {@link EventStreamEngine#append(Object, Object, long, long, Object)} arguments.</li>
 *   <li><strong>Exception Translation:</strong> Catches engine concurrency and idempotency failures
 *       ({@link OptimisticConcurrencyException} and {@link DuplicateEventException}) and translates
 *       them into the port contract's {@link TapConflictException} (with error code
 *       {@code "SEQUENCE_CONFLICT"}).</li>
 * </ul>
 *
 * @see TapEventPublishingPort
 * @see TapEventFetchingPort
 * @see EventStreamEngine
 * @see TapEventDto
 * @see TapConflictException
 */
public final class TapEventStoreConnector
        implements TapEventFetchingPort, TapEventPublishingPort {

    private final EventStreamEngine<String, UUID, TapEventDto> eventStream;

    /**
     * Creates a new connector backed by the given {@link EventStreamEngine}.
     *
     * @param eventStream underlying event stream engine for {@link TapEventDto} entries
     * @throws NullPointerException if {@code eventStream} is {@code null}
     */
    public TapEventStoreConnector(EventStreamEngine<String, UUID, TapEventDto> eventStream) {
        this.eventStream = Objects.requireNonNull(eventStream, "eventStream must not be null");
    }

    /**
     * Appends a {@link TapEventDto} to its tap stream under optimistic concurrency control,
     * translating {@link OptimisticConcurrencyException} or {@link DuplicateEventException} into
     * {@link TapConflictException}.
     *
     * @param event event DTO to append
     * @param expectedSequenceNumber expected 1-indexed sequence number for the stream
     * @throws IllegalArgumentException if {@code event} is {@code null} or
     *         {@code expectedSequenceNumber < 1}
     * @throws NullPointerException if {@code event.eventId()} is {@code null}
     * @throws TapConflictException if a sequence or duplicate event conflict occurs
     */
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

    /**
     * Returns the current sequence number for the given tap stream ({@code 0L} if empty).
     *
     * @param tapId tap stream identifier
     * @return current sequence number for {@code tapId}
     * @throws IllegalArgumentException if {@code tapId} is {@code null} or blank
     */
    @Override
    public long getCurrentSequenceNumber(String tapId) {
        validateTapId(tapId);
        return eventStream.currentSequence(tapId);
    }

    /**
     * Returns the ordered event stream for the given tap identifier.
     *
     * @param tapId tap stream identifier
     * @return chronological list of {@link TapEventDto} entries for {@code tapId}
     * @throws IllegalArgumentException if {@code tapId} is {@code null} or blank
     */
    @Override
    public List<TapEventDto> streamForTap(String tapId) {
        validateTapId(tapId);
        return eventStream.stream(tapId);
    }

    private void validateTapId(String tapId) {
        if (tapId == null || tapId.isBlank()) {
            throw new IllegalArgumentException("tapId must not be null or blank");
        }
    }
}
