package iuh.fit.soleva.core.model;

import java.io.Serial;

/**
 * Raised when a request tries to mutate a cart using an outdated version.
 */
public final class CartVersionConflictException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final long expectedVersion;
    private final long actualVersion;

    public CartVersionConflictException(long expectedVersion, long actualVersion) {
        super("Cart version conflict: expected " + expectedVersion + " but was " + actualVersion);
        this.expectedVersion = expectedVersion;
        this.actualVersion = actualVersion;
    }

    public long getExpectedVersion() {
        return expectedVersion;
    }

    public long getActualVersion() {
        return actualVersion;
    }
}
