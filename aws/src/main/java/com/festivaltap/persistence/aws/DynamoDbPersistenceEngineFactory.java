package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.dto.TapDto;
import com.festival.tap.core.ports.dto.TapEventDto;
import com.festivaltap.persistence.PersistenceEngineFactory;
import com.sugarcoatlabs.persistence.event.EventStreamEngine;
import com.sugarcoatlabs.persistence.state.StateStoreEngine;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.util.Objects;
import java.util.UUID;

/**
 * AWS DynamoDB implementation of {@link PersistenceEngineFactory} for {@code festival-tap}
 * tap state snapshots and tap event streams.
 */
public final class DynamoDbPersistenceEngineFactory implements PersistenceEngineFactory {

    private final DynamoDbClient dynamoDbClient;
    private final String tapStateTableName;
    private final String tapEventsTableName;

    private DynamoDbPersistenceEngineFactory(
            DynamoDbClient dynamoDbClient,
            String tapStateTableName,
            String tapEventsTableName
    ) {
        this.dynamoDbClient = Objects.requireNonNull(dynamoDbClient, "dynamoDbClient must not be null");
        this.tapStateTableName = requireNonBlank(tapStateTableName, "tapStateTableName must not be null or blank");
        this.tapEventsTableName = requireNonBlank(tapEventsTableName, "tapEventsTableName must not be null or blank");
    }

    /**
     * Creates a new {@link DynamoDbPersistenceEngineFactory} configured with the given
     * {@link DynamoDbClient} and DynamoDB table names.
     *
     * @param dynamoDbClient AWS SDK DynamoDB synchronous client
     * @param tapStateTableName DynamoDB table storing {@link TapDto} state snapshots
     * @param tapEventsTableName DynamoDB table storing {@link TapEventDto} event streams
     * @return a configured {@link DynamoDbPersistenceEngineFactory}
     */
    public static DynamoDbPersistenceEngineFactory create(
            DynamoDbClient dynamoDbClient,
            String tapStateTableName,
            String tapEventsTableName
    ) {
        return new DynamoDbPersistenceEngineFactory(dynamoDbClient, tapStateTableName, tapEventsTableName);
    }

    /**
     * Exposes the underlying {@link DynamoDbClient} for engine builders or lifecycle management.
     *
     * @return the configured {@link DynamoDbClient}
     */
    public DynamoDbClient dynamoDbClient() {
        return dynamoDbClient;
    }

    /**
     * Returns the DynamoDB table name used for tap state snapshots.
     *
     * @return tap state table name
     */
    public String tapStateTableName() {
        return tapStateTableName;
    }

    /**
     * Returns the DynamoDB table name used for tap event streams.
     *
     * @return tap events table name
     */
    public String tapEventsTableName() {
        return tapEventsTableName;
    }

    @Override
    public StateStoreEngine<String, TapDto> createTapStateStore() {
        // Wire to your com.sugarcoatlabs DynamoDB state store builder using:
        // dynamoDbClient, tapStateTableName, String.class, TapDto.class
        throw new UnsupportedOperationException(
                "Configure sugarcoat-labs DynamoDB StateStoreEngine for table: " + tapStateTableName
        );
    }

    @Override
    public EventStreamEngine<String, UUID, TapEventDto> createTapEventStream() {
        // Wire to your com.sugarcoatlabs DynamoDB event stream builder using:
        // dynamoDbClient, tapEventsTableName, String.class, UUID.class, TapEventDto.class
        throw new UnsupportedOperationException(
                "Configure sugarcoat-labs DynamoDB EventStreamEngine for table: " + tapEventsTableName
        );
    }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}
