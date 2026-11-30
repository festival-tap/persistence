package com.festivaltap.persistence.aws;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertThrows;

class AwsPersistenceTest {

    @Test
    void rejectsBlankTableNames() {
        DynamoDbClient client = DynamoDbClient.builder()
                .region(Region.EU_WEST_1)
                .endpointOverride(URI.create("http://localhost:8000"))
                .build();

        assertThrows(
                IllegalArgumentException.class,
                () -> AwsPersistence.create(client, " ", "tap-events", "tapCodec", "eventCodec")
        );
    }
}
