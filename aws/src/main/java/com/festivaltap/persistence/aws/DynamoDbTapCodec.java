package com.festivaltap.persistence.aws;

import com.festivaltap.core.ports.dto.TapDto;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import java.util.Objects;

/**
 * Zero-framework {@link DynamoDbCodec} converting {@link TapDto} instances to and from
 * pipe-delimited strings ({@code id|flowVolume}) for DynamoDB storage.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #encode(TapDto)} &mdash; serializes a {@link TapDto} into a delimited string.</li>
 *   <li>{@link #decode(String)} &mdash; parses a delimited string back into a {@link TapDto}.</li>
 * </ol>
 */
public final class DynamoDbTapCodec implements DynamoDbCodec<TapDto> {

    /**
     * Encodes a {@link TapDto} as {@code <id>|<flowVolume>}.
     *
     * @param item tap DTO to encode; must not be null
     * @return pipe-delimited string representation of the tap
     * @throws NullPointerException if {@code item} is {@code null}
     */
    @Override
    public String encode(TapDto item) {
        Objects.requireNonNull(item, "item must not be null");
        return item.id() + "|" + Double.toString(item.flowVolume());
    }

    /**
     * Decodes a pipe-delimited string ({@code <id>|<flowVolume>}) into a {@link TapDto}.
     *
     * @param raw encoded string to decode; must not be null
     * @return decoded {@link TapDto} instance
     * @throws NullPointerException if {@code raw} is {@code null}
     * @throws IllegalArgumentException if the delimiter is missing or the flow volume is not a valid {@code double}
     */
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
