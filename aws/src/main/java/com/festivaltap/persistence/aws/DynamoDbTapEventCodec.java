package com.festivaltap.persistence.aws;

import com.festivaltap.core.model.TapEvent;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Zero-framework {@link DynamoDbCodec} converting {@link TapEvent} instances to and from
 * pipe-delimited strings ({@code sequenceNumber|eventId|tapId|status|occurredAt}) for
 * DynamoDB storage.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #encode(TapEvent)} &mdash; serializes a {@link TapEvent} into a delimited string.</li>
 *   <li>{@link #decode(String)} &mdash; parses a delimited string back into a {@link TapEvent}.</li>
 * </ol>
 */
public final class DynamoDbTapEventCodec implements DynamoDbCodec<TapEvent> {

    /**
     * Creates a new {@link DynamoDbTapEventCodec} instance.
     */
    public DynamoDbTapEventCodec() {
    }

    /**
     * Encodes a {@link TapEvent} as
     * {@code <sequenceNumber>|<eventId>|<tapId>|<status>|<occurredAt>}.
     *
     * @param item tap event record to encode; must not be null
     * @return pipe-delimited string representation of the tap event
     * @throws NullPointerException if {@code item} is {@code null}
     */
    @Override
    public String encode(TapEvent item) {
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
     * {@link TapEvent}.
     *
     * @param raw encoded string to decode; must not be null
     * @return decoded {@link TapEvent} instance
     * @throws NullPointerException if {@code raw} is {@code null}
     * @throws IllegalArgumentException if the string does not contain five pipe-delimited parts
     *         or any field fails parsing ({@code long}, {@link UUID}, or {@link Instant})
     */
    @Override
    public TapEvent decode(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        String[] parts = raw.split("\\|", 5);
        if (parts.length != 5) {
            throw new IllegalArgumentException("Invalid encoded TapEvent: " + raw);
        }
        return new TapEvent(
                Long.parseLong(parts[0]),
                UUID.fromString(parts[1]),
                parts[2],
                parts[3],
                Instant.parse(parts[4])
        );
    }
}