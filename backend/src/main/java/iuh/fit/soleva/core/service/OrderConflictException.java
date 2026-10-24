package iuh.fit.soleva.core.service;

import lombok.Getter;

@Getter
public class OrderConflictException extends RuntimeException {
    private final String code;
    public OrderConflictException(String code, String message) {
        super(message);
        this.code = code;
    }
}
