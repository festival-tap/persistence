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
 */
public final class DynamoDbTapEventCodec implements DynamoDbCodec<TapEventDto> {

    public DynamoDbTapEventCodec() {
    }

    @Override
    public String encode(TapEventDto item) {
        Objects.requireNonNull(item, "item must not be null");
        return item.sequenceNumber()
                + "|" + item.eventId()
                + "|" + item.tapId()
                + "|" + item.status()
                + "|" + item.occurredAt();
    }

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