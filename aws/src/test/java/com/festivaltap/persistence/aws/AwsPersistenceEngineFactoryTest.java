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
