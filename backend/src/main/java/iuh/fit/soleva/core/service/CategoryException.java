package iuh.fit.soleva.core.service;

import lombok.Getter;

@Getter
public class CategoryException extends RuntimeException {

    public enum Reason {
        NOT_FOUND, DUPLICATE_CODE, DUPLICATE_SLUG, CATEGORY_IN_USE
    }

    private final Reason reason;

    public CategoryException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }
}
