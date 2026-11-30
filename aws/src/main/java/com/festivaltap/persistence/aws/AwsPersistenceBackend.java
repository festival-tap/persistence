package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.festivaltap.persistence.PersistenceEngine;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDb;
import com.sugarcoatlabs.persistence.dynamodb.DynamoDbCodec;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import java.util.Objects;
import java.util.UUID;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

/**
 * AWS DynamoDB {@link PersistenceEngine} implementation wiring {@code sugarcoat-labs}
 * DynamoDB state store and event stream engines to {@link TapDto} and {@link TapEventDto}.
 */
public final class AwsPersistenceBackend implements PersistenceEngine {

    private final StateStoreEngine<String, TapDto> stateStore;
    private final EventStreamEngine<String, UUID, TapEventDto> eventStream;

    private AwsPersistenceBackend(
            StateStoreEngine<String, TapDto> stateStore,
            EventStreamEngine<String, UUID, TapEventDto> eventStream
    ) {
        this.stateStore = Objects.requireNonNull(stateStore, "stateStore must not be null");
        this.eventStream = Objects.requireNonNull(eventStream, "eventStream must not be null");
    }

    public static AwsPersistenceBackend tables(
            DynamoDbClient dynamoDbClient,
            String tapTableName,
            String eventTableName,
            DynamoDbTapCodec tapCodec,
            DynamoDbTapEventCodec tapEventCodec
    ) {
        Objects.requireNonNull(dynamoDbClient, "dynamoDbClient must not be null");
        requireNonBlank(tapTableName, "tapTableName");
        requireNonBlank(eventTableName, "eventTableName");
        Objects.requireNonNull(tapCodec, "tapCodec must not be null");
        Objects.requireNonNull(tapEventCodec, "tapEventCodec must not be null");

        StateStoreEngine<String, TapDto> store = DynamoDb.client(dynamoDbClient)
                .table(tapTableName)
                .stateStore(DynamoDbCodec.strings(), tapCodec);

        EventStreamEngine<String, UUID, TapEventDto> stream = DynamoDb.client(dynamoDbClient)
                .table(eventTableName)
                .eventStream(DynamoDbCodec.strings(), DynamoDbCodec.uuids(), tapEventCodec);

        return new AwsPersistenceBackend(store, stream);
    }

    @Override
    public StateStoreEngine<String, TapDto> tapStateStore() {
        return stateStore;
    }

    @Override
    public EventStreamEngine<String, UUID, TapEventDto> tapEventStream() {
        return eventStream;
    }

    private static void requireNonBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be null or blank");
        }
    }
}
