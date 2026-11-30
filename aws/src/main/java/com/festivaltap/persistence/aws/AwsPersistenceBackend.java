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
 * AWS DynamoDB {@link PersistenceEngine} implementation that wires generic
 * {@code sugarcoat-labs} DynamoDB state store and event stream engines to
 * {@code festival-tap} boundary DTOs ({@link TapDto} and {@link TapEventDto})[cite: 1, 2, 8].
 *
 * <p>This class acts as a thin wiring adapter over {@link DynamoDb} and does not
 * re-test underlying DynamoDB engine behavior already verified by {@code sugarcoat-labs}[cite: 2, 8].
 *
 * <h2>Methods</h2>
 * <ol>
 *   <li>{@link #tables(DynamoDbClient, String, String, DynamoDbTapCodec, DynamoDbTapEventCodec)}
 *       &mdash; creates a backend wired to the specified DynamoDB tables and codecs[cite: 1, 8].</li>
 *   <li>{@link #tapStateStore()} &mdash; returns the {@link StateStoreEngine} used for tap
 *       configuration state[cite: 1, 8].</li>
 *   <li>{@link #tapEventStream()} &mdash; returns the {@link EventStreamEngine} used for tap
 *       event streams[cite: 1, 8].</li>
 * </ol>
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

    /**
     * Builds an {@link AwsPersistenceBackend} configured against the given DynamoDB tables
     * and record codecs[cite: 1, 8].
     *
     * @param dynamoDbClient AWS SDK v2 DynamoDB client used to access the tables; must not be null[cite: 1, 8]
     * @param tapTableName name of the DynamoDB table storing {@link TapDto} state; must not be null[cite: 1, 8]
     * @param eventTableName name of the DynamoDB table storing {@link TapEventDto} events; must not be null[cite: 1, 8]
     * @param tapCodec codec encoding and decoding {@link TapDto} values; must not be null[cite: 1, 8]
     * @param tapEventCodec codec encoding and decoding {@link TapEventDto} values; must not be null[cite: 1, 8]
     * @return a configured {@link AwsPersistenceBackend} instance[cite: 1, 8]
     * @throws NullPointerException if any argument is {@code null}[cite: 1, 8]
     */
    public static AwsPersistenceBackend tables(
            DynamoDbClient dynamoDbClient,
            String tapTableName,
            String eventTableName,
            DynamoDbTapCodec tapCodec,
            DynamoDbTapEventCodec tapEventCodec
    ) {
        Objects.requireNonNull(dynamoDbClient, "dynamoDbClient must not be null");
        Objects.requireNonNull(tapTableName, "tapTableName must not be null");
        Objects.requireNonNull(eventTableName, "eventTableName must not be null");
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

    /**
     * Returns the DynamoDB-backed state store engine for {@link TapDto} entries keyed by tap ID[cite: 1, 8].
     *
     * @return the configured {@link StateStoreEngine} instance[cite: 1, 8]
     */
    @Override
    public StateStoreEngine<String, TapDto> tapStateStore() {
        return stateStore;
    }

    /**
     * Returns the DynamoDB-backed event stream engine for {@link TapEventDto} entries partitioned
     * by tap ID and keyed by event {@link UUID}[cite: 1, 8].
     *
     * @return the configured {@link EventStreamEngine} instance[cite: 1, 8]
     */
    @Override
    public EventStreamEngine<String, UUID, TapEventDto> tapEventStream() {
        return eventStream;
    }
}