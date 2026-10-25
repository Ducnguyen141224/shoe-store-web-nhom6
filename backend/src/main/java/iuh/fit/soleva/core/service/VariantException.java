package iuh.fit.soleva.core.service;

import lombok.Getter;

@Getter
public class VariantException extends RuntimeException {
    private final int status;
    private final String code;

    public VariantException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static VariantException missing(String name) {
        return new VariantException(404, "CATALOG_ATTRIBUTE_NOT_FOUND", "Không tìm thấy " + name + ".");
    }

    public static VariantException conflict(String code, String message) {
        return new VariantException(409, code, message);
    }
}
