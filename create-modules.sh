#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
AWS_MAIN_DIR="${REPO_ROOT}/aws/src/main/java"
AWS_PKG_DIR="${AWS_MAIN_DIR}/com/festivaltap/persistence/aws"
AWS_TEST_PKG_DIR="${REPO_ROOT}/aws/src/test/java/com/festivaltap/persistence/aws"

mkdir -p "${AWS_PKG_DIR}" "${AWS_TEST_PKG_DIR}"

cat << 'EOF' > "${AWS_MAIN_DIR}/module-info.java"
/**
 * JPMS module descriptor for the AWS persistence module of {@code festival-tap}.
 *
 * <p>Provides AWS DynamoDB-backed engine instantiation and port wiring reusing the
 * shared connectors from {@code com.festivaltap.persistence.jdk}.
 */
module com.festivaltap.persistence.aws {
    requires com.festivaltap.core.ports;
    requires com.festivaltap.persistence.jdk;
    requires com.sugarcoatlabs.persistence;
    requires software.amazon.awssdk.services.dynamodb;

    exports com.festivaltap.persistence.aws;
}
EOF

cat << 'EOF' > "${AWS_PKG_DIR}/DynamoDbPersistenceEngineFactory.java"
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
EOF

cat << 'EOF' > "${AWS_PKG_DIR}/AwsPersistenceAdapter.java"
package com.festivaltap.persistence.aws;

import com.festival.tap.core.ports.out.TapEventFetchingPort;
import com.festival.tap.core.ports.out.TapEventPublishingPort;
import com.festival.tap.core.ports.out.TapRegistryPort;
import com.festivaltap.persistence.PersistenceEngineFactory;
import com.festivaltap.persistence.connector.TapEventStoreConnector;
import com.festivaltap.persistence.connector.TapRegistryConnector;

import java.util.Objects;

/**
 * Facade that wires a {@link PersistenceEngineFactory} onto the shared
 * {@code festival-tap} outbound port connectors ({@link TapRegistryConnector} and
 * {@link TapEventStoreConnector}).
 */
public final class AwsPersistenceAdapter {

    private final PersistenceEngineFactory engineFactory;
    private final TapRegistryConnector tapRegistryConnector;
    private final TapEventStoreConnector tapEventStoreConnector;

    /**
     * Creates an {@link AwsPersistenceAdapter} from the supplied {@link PersistenceEngineFactory}.
     *
     * @param engineFactory factory used to instantiate state store and event stream engines
     * @throws NullPointerException if {@code engineFactory} is {@code null}
     */
    public AwsPersistenceAdapter(PersistenceEngineFactory engineFactory) {
        this.engineFactory = Objects.requireNonNull(engineFactory, "engineFactory must not be null");
        this.tapRegistryConnector = new TapRegistryConnector(engineFactory.createTapStateStore());
        this.tapEventStoreConnector = new TapEventStoreConnector(engineFactory.createTapEventStream());
    }

    /**
     * Returns the underlying {@link PersistenceEngineFactory}.
     *
     * @return the configured engine factory
     */
    public PersistenceEngineFactory engineFactory() {
        return engineFactory;
    }

    /**
     * Returns the {@link TapRegistryPort} connector backed by the factory's state store engine.
     *
     * @return tap registry port implementation
     */
    public TapRegistryPort tapRegistryPort() {
        return tapRegistryConnector;
    }

    /**
     * Returns the {@link TapEventPublishingPort} connector backed by the factory's event stream engine.
     *
     * @return tap event publishing port implementation
     */
    public TapEventPublishingPort tapEventPublishingPort() {
        return tapEventStoreConnector;
    }

    /**
     * Returns the {@link TapEventFetchingPort} connector backed by the factory's event stream engine.
     *
     * @return tap event fetching port implementation
     */
    public TapEventFetchingPort tapEventFetchingPort() {
        return tapEventStoreConnector;
    }
}
EOF

cat << 'EOF' > "${AWS_TEST_PKG_DIR}/AwsPersistenceEngineFactoryTest.java"
package com.festivaltap.persistence.aws;

import com.festivaltap.persistence.AbstractPersistenceEngineFactoryTest;
import com.festivaltap.persistence.PersistenceEngineFactory;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.net.URI;

/**
 * AWS persistence contract test realization that extends
 * {@link AbstractPersistenceEngineFactoryTest} using a {@link DynamoDbPersistenceEngineFactory}.
 */
class AwsPersistenceEngineFactoryTest extends AbstractPersistenceEngineFactoryTest {

    @Override
    protected PersistenceEngineFactory createFactory() {
        DynamoDbClient client = DynamoDbClient.builder()
                .region(Region.EU_WEST_1)
                .endpointOverride(URI.create("http://localhost:8000"))
                .build();
        return DynamoDbPersistenceEngineFactory.create(
                client,
                "festival-tap-taps-test",
                "festival-tap-events-test"
        );
    }
}
EOF

echo "Rolled out AWS module files under ${REPO_ROOT}/aws"