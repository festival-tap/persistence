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
