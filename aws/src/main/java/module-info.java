module com.festivaltap.persistence.aws {
    requires com.festivaltap.core.ports;
    requires com.festivaltap.persistence.jdk;
    requires com.sugarcoatlabs.persistence;
    requires software.amazon.awssdk.services.dynamodb;

    exports com.festivaltap.persistence.aws;
}
