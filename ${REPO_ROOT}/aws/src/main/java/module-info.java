/**
 * JPMS module descriptor for the AWS DynamoDB persistence adapter module
 * ({@code com.festivaltap:aws}), wiring {@code sugarcoat-labs} DynamoDB engines to
 * {@code festival-tap} boundary ports without re-testing DynamoDB engine behavior already
 * verified in {@code sugarcoat-labs}.
 *
 * <h2>Module Dependencies ({@code requires})</h2>
 * <ul>
 *   <li>{@code requires transitive com.festivaltap.core.ports} &mdash; exposes boundary DTOs and
 *       ports to callers of this module.</li>
 *   <li>{@code requires transitive com.festivaltap.persistence.jdk} &mdash; re-exports the core
 *       {@code Persistence} entry point and {@code PersistenceEngine} SPI from the JDK
 *       module.</li>
 *   <li>{@code requires com.sugarcoatlabs.persistence} &mdash; provides direct access to
 *       {@code StateStoreEngine} and {@code EventStreamEngine} types used in
 *       {@link com.festivaltap.persistence.aws.AwsPersistenceBackend} rather than relying solely on
 *       transitive visibility from the JDK module.</li>
 *   <li>{@code requires com.sugarcoatlabs.persistence.dynamodb} &mdash; provides direct access to
 *       {@code DynamoDb} and {@code DynamoDbCodec} used to wire DynamoDB tables and implement
 *       record codecs.</li>
 *   <li>{@code requires software.amazon.awssdk.services.dynamodb} &mdash; provides the AWS SDK v2
 *       {@code DynamoDbClient} type passed into
 *       {@link com.festivaltap.persistence.aws.AwsPersistenceBackend#tables}.</li>
 * </ul>
 *
 * <h2>Exported Types ({@code com.festivaltap.persistence.aws})</h2>
 * <ul>
 *   <li>{@link com.festivaltap.persistence.aws.AwsPersistenceBackend} &mdash; exported as the
 *       public DynamoDB {@code PersistenceEngine} realization and {@code tables(...)} factory for
 *       wiring callers.</li>
 *   <li>{@link com.festivaltap.persistence.aws.DynamoDbTapCodec} &mdash; exported because it is
 *       part of the public {@link com.festivaltap.persistence.aws.AwsPersistenceBackend#tables}
 *       factory signature for encoding and decoding {@code TapDto} values.</li>
 *   <li>{@link com.festivaltap.persistence.aws.DynamoDbTapEventCodec} &mdash; exported because it
 *       is part of the public {@link com.festivaltap.persistence.aws.AwsPersistenceBackend#tables}
 *       factory signature for encoding and decoding {@code TapEventDto} values.</li>
 * </ul>
 */
module com.festivaltap.persistence.aws {
    requires transitive com.festivaltap.core.ports;
    requires transitive com.festivaltap.persistence.jdk;
    requires com.sugarcoatlabs.persistence;
    requires com.sugarcoatlabs.persistence.dynamodb;
    requires software.amazon.awssdk.services.dynamodb;

    exports com.festivaltap.persistence.aws;
}
