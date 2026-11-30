package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.dto.TapDto;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import java.util.Objects;

/**
 * Zero-framework {@link DynamoDbCodec} converting {@link TapDto} instances to and from
 * pipe-delimited strings ({@code id|flowVolume}) for DynamoDB storage[cite: 1].
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #encode(TapDto)} &mdash; serializes a {@link TapDto} into a delimited string[cite: 1].</li>
 *   <li>{@link #decode(String)} &mdash; parses a delimited string back into a {@link TapDto}[cite: 1].</li>
 * </ol>
 */
public final class DynamoDbTapCodec implements DynamoDbCodec<TapDto> {

    /**
     * Encodes a {@link TapDto} as {@code <id>|<flowVolume>}[cite: 1].
     *
     * @param item tap DTO to encode; must not be null[cite: 1]
     * @return pipe-delimited string representation of the tap[cite: 1]
     * @throws NullPointerException if {@code item} is {@code null}[cite: 1]
     */
    @Override
    public String encode(TapDto item) {
        Objects.requireNonNull(item, "item must not be null");
        return item.id() + "|" + Double.toString(item.flowVolume());
    }

    /**
     * Decodes a pipe-delimited string ({@code <id>|<flowVolume>}) into a {@link TapDto}[cite: 1].
     *
     * @param raw encoded string to decode; must not be null[cite: 1]
     * @return decoded {@link TapDto} instance[cite: 1]
     * @throws NullPointerException if {@code raw} is {@code null}[cite: 1]
     * @throws IllegalArgumentException if the delimiter is missing or the flow volume is not a valid {@code double}[cite: 1]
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