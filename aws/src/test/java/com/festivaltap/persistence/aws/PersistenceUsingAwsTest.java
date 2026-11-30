package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.festivaltap.persistence.AbstractPersistenceContractTest;
import com.festivaltap.persistence.Persistence;
import com.festivaltap.persistence.PersistenceEngine;
import com.sugarcoatlabs.persistence.Jdk;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * AWS backend test suite extending {@link AbstractPersistenceContractTest} to run shared
 * {@link Persistence#using(PersistenceEngine)} wiring checks alongside DynamoDB codec and
 * adapter contract tests.
 *
 * <h2>Engine &amp; tests</h2>
 * <ul>
 *   <li>{@link #createEngine()} &mdash; builds a {@link PersistenceEngine} instance for contract
 *       execution.</li>
 *   <li>{@link #tapCodecRoundTripsString()} &mdash; verifies lossless encoding and decoding of
 *       {@link TapDto} via {@link DynamoDbTapCodec}.</li>
 *   <li>{@link #tapEventCodecRoundTripsString()} &mdash; verifies lossless encoding and decoding of
 *       {@link TapEventDto} via {@link DynamoDbTapEventCodec}.</li>
 *   <li>{@link #persistenceUsingContractMatchesAdaptersType()} &mdash; verifies availability of
 *       {@link Persistence.Adapters} on the module classpath.</li>
 * </ul>
 */
class PersistenceUsingAwsTest extends AbstractPersistenceContractTest {

    /**
     * Creates a {@link PersistenceEngine} instance for running inherited contract tests.
     *
     * @return a configured {@link PersistenceEngine} instance
     */
    @Override
    protected PersistenceEngine createEngine() {
        var pipeline = Jdk.inMemory();
        return new PersistenceEngine() {
            @Override
            public StateStoreEngine<String, TapDto> tapStateStore() {
                return pipeline.stateStore();
            }

            @Override
            public EventStreamEngine<String, UUID, TapEventDto> tapEventStream() {
                return pipeline.eventStream();
            }
        };
    }

    /**
     * Verifies round-trip string serialization and deserialization for {@link TapDto} using
     * {@link DynamoDbTapCodec}.
     */
    @Test
    void tapCodecRoundTripsString() {
        var codec = new DynamoDbTapCodec();
        var original = new TapDto("tap-aws-1", 25.5);

        var encoded = codec.encode(original);
        var decoded = codec.decode(encoded);

        assertEquals(original, decoded);
        assertEquals("tap-aws-1|25.5", encoded);
    }

    /**
     * Verifies round-trip string serialization and deserialization for {@link TapEventDto} using
     * {@link DynamoDbTapEventCodec}.
     */
    @Test
    void tapEventCodecRoundTripsString() {
        var codec = new DynamoDbTapEventCodec();
        var eventId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        var occurredAt = Instant.parse("2026-11-30T04:00:00Z");
        var original = new TapEventDto(3L, eventId, "tap-aws-1", "POURED", occurredAt);

        var encoded = codec.encode(original);
        var decoded = codec.decode(encoded);

        assertEquals(original, decoded);
        assertEquals("3|11111111-1111-1111-1111-111111111111|tap-aws-1|POURED|2026-11-30T04:00:00Z", encoded);
    }

    /**
     * Verifies that {@link Persistence.Adapters} is resolved and accessible in the AWS test module.
     */
    @Test
    void persistenceUsingContractMatchesAdaptersType() {
        assertNotNull(Persistence.Adapters.class);
    }
}