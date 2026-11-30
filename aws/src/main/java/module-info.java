module com.festivaltap.persistence.aws {
    requires transitive com.festivaltap.core.ports;
    requires transitive com.festivaltap.persistence.jdk;
    requires com.sugarcoatlabs.persistence;
    requires com.sugarcoatlabs.persistence.dynamodb;
    requires software.amazon.awssdk.services.dynamodb;

    exports com.festivaltap.persistence.aws;
}