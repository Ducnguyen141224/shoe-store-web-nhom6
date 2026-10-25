package iuh.fit.soleva.core.service;

import lombok.Getter;

@Getter
public class CatalogException extends RuntimeException {
    private final int status;
    private final String code;

    public CatalogException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
