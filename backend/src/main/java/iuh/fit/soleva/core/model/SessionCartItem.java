package iuh.fit.soleva.core.model;

import java.io.Serial;
import java.io.Serializable;

/**
 * A cart line stored in the HTTP session.
 *
 * <p>Only the stable variant identifier and requested quantity are stored here.
 * Product information, price and stock must always be read again from their
 * authoritative services when the cart is displayed or checked out.</p>
 */
public record SessionCartItem(long variantId, int quantity) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public SessionCartItem {
        if (variantId <= 0) {
            throw new IllegalArgumentException("variantId must be greater than 0");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be greater than 0");
        }
    }
}
