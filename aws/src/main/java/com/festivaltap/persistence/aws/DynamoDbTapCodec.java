package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.dto.TapDto;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import java.util.Objects;

/**
 * Zero-framework {@link DynamoDbCodec} converting {@link TapDto} instances to and from
 * pipe-delimited strings ({@code id|flowVolume}) for DynamoDB storage.
 */
public final class DynamoDbTapCodec implements DynamoDbCodec<TapDto> {

    public DynamoDbTapCodec() {
    }

    @Override
    public String encode(TapDto item) {
        Objects.requireNonNull(item, "item must not be null");
        return item.id() + "|" + Double.toString(item.flowVolume());
    }

    @Override
    public TapDto decode(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        int sep = raw.indexOf('|');
        if (sep < 0) {
            throw new IllegalArgumentException("Invalid encoded TapDto: " + raw);
        }
        String id = raw.substring(0, sep);
        double flowVolume = Double.parseDouble(raw.substring(sep + 1));
        return new TapDto(id, flowVolume);
    }
}
