package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.festivaltap.persistence.Persistence;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.util.Objects;
import java.util.UUID;

public final class AwsPersistence {

    private AwsPersistence() {
    }

    public static <C1, C2> Persistence.Adapters create(
            DynamoDbClient dynamoDbClient,
            String tapStateTableName,
            String tapEventsTableName,
            C1 tapCodec,
            C2 tapEventCodec
    ) {
        Objects.requireNonNull(dynamoDbClient, "dynamoDbClient must not be null");
        requireNonBlank(tapStateTableName, "tapStateTableName must not be null or blank");
        requireNonBlank(tapEventsTableName, "tapEventsTableName must not be null or blank");
        Objects.requireNonNull(tapCodec, "tapCodec must not be null");
        Objects.requireNonNull(tapEventCodec, "tapEventCodec must not be null");

        StateStoreEngine<String, TapDto> stateStore = createTapStateStore(
                dynamoDbClient, tapStateTableName, tapCodec
        );
        EventStreamEngine<String, UUID, TapEventDto> eventStream = createTapEventStream(
                dynamoDbClient, tapEventsTableName, tapEventCodec
        );
        return Persistence.fromEngines(stateStore, eventStream);
    }

    private static <C> StateStoreEngine<String, TapDto> createTapStateStore(
            DynamoDbClient dynamoDbClient,
            String tableName,
            C tapCodec
    ) {
        throw new UnsupportedOperationException(
                "Wire DynamoDb state store engine for table=" + tableName + " using " + dynamoDbClient
        );
    }

    private static <C> EventStreamEngine<String, UUID, TapEventDto> createTapEventStream(
            DynamoDbClient dynamoDbClient,
            String tableName,
            C tapEventCodec
    ) {
        throw new UnsupportedOperationException(
                "Wire DynamoDb event stream engine for table=" + tableName + " using " + dynamoDbClient
        );
    }

    private static void requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }
}
