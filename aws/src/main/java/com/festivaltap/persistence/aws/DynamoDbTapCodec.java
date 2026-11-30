package com.festivaltap.persistence.aws;

import com.festivaltap.core.model.Tap;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import java.util.Objects;

/**
 * Zero-framework {@link DynamoDbCodec} converting {@link Tap} instances to and from
 * pipe-delimited strings ({@code id|flowVolume}) for DynamoDB storage.
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #encode(Tap)} &mdash; serializes a {@link Tap} into a delimited string.</li>
 *   <li>{@link #decode(String)} &mdash; parses a delimited string back into a {@link Tap}.</li>
 * </ol>
 */
public final class DynamoDbTapCodec implements DynamoDbCodec<Tap> {

    /**
     * Creates a new {@link DynamoDbTapCodec} instance.
     */
    public DynamoDbTapCodec() {
    }

    /**
     * Encodes a {@link Tap} as {@code <id>|<flowVolume>}.
     *
     * @param item tap record to encode; must not be null
     * @return pipe-delimited string representation of the tap
     * @throws NullPointerException if {@code item} is {@code null}
     */
    @Override
    public String encode(Tap item) {
        Objects.requireNonNull(item, "item must not be null");
        return item.id() + "|" + Double.toString(item.flowVolume());
    }

    /**
     * Decodes a pipe-delimited string ({@code <id>|<flowVolume>}) into a {@link Tap}.
     *
     * @param raw encoded string to decode; must not be null
     * @return decoded {@link Tap} instance
     * @throws NullPointerException if {@code raw} is {@code null}
     * @throws IllegalArgumentException if the delimiter is missing or the flow volume is not a valid {@code double}
     */
    @Override
    public Tap decode(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        int sep = raw.indexOf('|');
        if (sep < 0) {
            throw new IllegalArgumentException("Invalid encoded Tap: " + raw);
        }
        String id = raw.substring(0, sep);
        double flowVolume = Double.parseDouble(raw.substring(sep + 1));
        return new Tap(id, flowVolume);
    }
}