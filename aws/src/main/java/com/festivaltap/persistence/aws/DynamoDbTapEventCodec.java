package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.dto.TapEventDto;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Zero-framework {@link DynamoDbCodec} converting {@link TapEventDto} instances to and from
 * pipe-delimited strings ({@code sequenceNumber|eventId|tapId|status|occurredAt}) for
 * DynamoDB storage.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #encode(TapEventDto)} &mdash; serializes a {@link TapEventDto} into a delimited string.</li>
 *   <li>{@link #decode(String)} &mdash; parses a delimited string back into a {@link TapEventDto}.</li>
 * </ol>[cite: 1]
 */
public final class DynamoDbTapEventCodec implements DynamoDbCodec<TapEventDto> {

    /**
     * Encodes a {@link TapEventDto} as
     * {@code <sequenceNumber>|<eventId>|<tapId>|<status>|<occurredAt>}.
     *
     * @param item tap event DTO to encode; must not be null
     * @return pipe-delimited string representation of the tap event
     * @throws NullPointerException if {@code item} is {@code null}[cite: 1]
     */
    @Override
    public String encode(TapEventDto item) {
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
     * {@link TapEventDto}.
     *
     * @param raw encoded string to decode; must not be null
     * @return decoded {@link TapEventDto} instance
     * @throws NullPointerException if {@code raw} is {@code null}
     * @throws IllegalArgumentException if the string does not contain five pipe-delimited parts
     *         or any field fails parsing ({@code long}, {@link UUID}, or {@link Instant})[cite: 1]
     */
    @Override
    public TapEventDto decode(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        String[] parts = raw.split("\\|", 5);
        if (parts.length != 5) {
            throw new IllegalArgumentException("Invalid encoded TapEventDto: " + raw);
        }
        return new TapEventDto(
                Long.parseLong(parts[0]),
                UUID.fromString(parts[1]),
                parts[2],
                parts[3],
                Instant.parse(parts[4])
        );
    }
}