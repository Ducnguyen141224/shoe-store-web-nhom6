package iuh.fit.soleva.core.service;

import lombok.Getter;

import java.util.List;

@Getter
public class ProductException extends RuntimeException {

    public enum Reason {
        NOT_FOUND, DUPLICATE_CODE, DUPLICATE_SLUG, INVALID_PRICE,
        VERSION_REQUIRED, STALE_VERSION, INVALID_STATUS_TRANSITION, INVALID_FILTER,
        PUBLISH_INCOMPLETE, PRODUCT_IN_ORDERS, PRODUCT_IN_USE, RELATED_SCHEMA_NOT_READY
    }

    private final Reason reason;
    private final List<String> missingFields;

    public ProductException(Reason reason, String message) {
        this(reason, message, List.of());
    }

    public ProductException(Reason reason, String message, List<String> missingFields) {
        super(message);
        this.reason = reason;
        this.missingFields = List.copyOf(missingFields);
    }
}
