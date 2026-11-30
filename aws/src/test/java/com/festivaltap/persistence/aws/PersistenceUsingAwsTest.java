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
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PersistenceUsingAwsTest extends AbstractPersistenceContractTest {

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

    @Test
    void tapCodecRoundTripsString() {
        var codec = new DynamoDbTapCodec();
        var original = new TapDto("tap-aws-1", 25.5);

        var encoded = codec.encode(original);
        var decoded = codec.decode(encoded);

        assertEquals(original, decoded);
        assertEquals("tap-aws-1|25.5", encoded);
    }

    @Test
    void tapEventCodecRoundTripsString() {
        var codec = new DynamoDbTapEventCodec();
        var eventId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        var occurredAt = Instant.parse("2026-11-30T04:00:00Z");
        var original = new TapEventDto(3L, eventId, "tap-aws-1", "open", occurredAt);

        var encoded = codec.encode(original);
        var decoded = codec.decode(encoded);

        assertEquals(original, decoded);
        assertEquals("3|11111111-1111-1111-1111-111111111111|tap-aws-1|open|2026-11-30T04:00:00Z", encoded);
    }

    @Test
    void rejectsBlankTableNames() {
        var tapCodec = new DynamoDbTapCodec();
        var eventCodec = new DynamoDbTapEventCodec();
        try (var client = DynamoDbClient.builder().region(Region.EU_WEST_1).build()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> AwsPersistenceBackend.tables(client, " ", "events", tapCodec, eventCodec)
            );
        }
    }

    @Test
    void persistenceUsingContractMatchesAdaptersType() {
        assertNotNull(Persistence.Adapters.class);
    }
}
