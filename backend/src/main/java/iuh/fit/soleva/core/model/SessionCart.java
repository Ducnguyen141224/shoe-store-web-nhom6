package iuh.fit.soleva.core.model;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Mutable cart state owned by one HTTP session.
 *
 * <p>Every mutating operation checks the caller's expected cart version. The
 * synchronized methods also prevent two requests belonging to the same session
 * from changing this object at the same time.</p>
 */
public final class SessionCart implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final LinkedHashMap<Long, SessionCartItem> items = new LinkedHashMap<>();
    private long version;
    private String couponCode;
    private final String identity = UUID.randomUUID().toString();

    public synchronized String getIdentity() {
        return identity;
    }

    /** API PUT uses an absolute quantity, including when the line is new. */
    public synchronized void putQuantity(long variantId, int quantity, long expectedVersion) {
        requireCurrentVersion(expectedVersion);
        if (items.containsKey(variantId)) {
            setQuantity(variantId, quantity, expectedVersion);
        } else {
            addItem(variantId, quantity, expectedVersion);
        }
    }

    public synchronized List<SessionCartItem> getItems() {
        return List.copyOf(new ArrayList<>(items.values()));
    }

    public synchronized long getVersion() {
        return version;
    }

    public synchronized String getCouponCode() {
        return couponCode;
    }

    public synchronized int getLineCount() {
        return items.size();
    }

    public synchronized int getTotalQuantity() {
        int total = 0;
        for (SessionCartItem item : items.values()) {
            total = Math.addExact(total, item.quantity());
        }
        return total;
    }

    /**
     * Adds a new line or increases the quantity of an existing variant.
     */
    public synchronized void addItem(long variantId, int quantity, long expectedVersion) {
        requireCurrentVersion(expectedVersion);
        validateVariantId(variantId);
        validateQuantity(quantity);

        SessionCartItem current = items.get(variantId);
        int newQuantity = quantity;
        if (current != null) {
            try {
                newQuantity = Math.addExact(current.quantity(), quantity);
            } catch (ArithmeticException exception) {
                throw new IllegalArgumentException("quantity is too large", exception);
            }
        }

        items.put(variantId, new SessionCartItem(variantId, newQuantity));
        incrementVersion();
    }

    /**
     * Replaces a line quantity with an absolute value.
     */
    public synchronized void setQuantity(long variantId, int quantity, long expectedVersion) {
        requireCurrentVersion(expectedVersion);
        validateVariantId(variantId);
        validateQuantity(quantity);

        SessionCartItem current = requireItem(variantId);
        if (current.quantity() == quantity) {
            return;
        }

        items.put(variantId, new SessionCartItem(variantId, quantity));
        incrementVersion();
    }

    /**
     * Removes a line. Removing a missing line is an idempotent no-op.
     */
    public synchronized void removeItem(long variantId, long expectedVersion) {
        requireCurrentVersion(expectedVersion);
        validateVariantId(variantId);

        if (items.remove(variantId) != null) {
            incrementVersion();
        }
    }

    /**
     * Clears all selected items and the selected coupon.
     */
    public synchronized void clear(long expectedVersion) {
        requireCurrentVersion(expectedVersion);
        if (items.isEmpty() && couponCode == null) {
            return;
        }

        items.clear();
        couponCode = null;
        incrementVersion();
    }

    /**
     * Stores a normalized coupon selection. Coupon validity is checked later by
     * the promotion/pricing service, not by this session model.
     */
    public synchronized void selectCoupon(String code, long expectedVersion) {
        requireCurrentVersion(expectedVersion);
        String normalizedCode = normalizeCouponCode(code);
        if (Objects.equals(couponCode, normalizedCode)) {
            return;
        }

        couponCode = normalizedCode;
        incrementVersion();
    }

    public synchronized void removeCoupon(long expectedVersion) {
        requireCurrentVersion(expectedVersion);
        if (couponCode == null) {
            return;
        }

        couponCode = null;
        incrementVersion();
    }

    private SessionCartItem requireItem(long variantId) {
        SessionCartItem item = items.get(variantId);
        if (item == null) {
            throw new IllegalArgumentException("Cart does not contain variantId " + variantId);
        }
        return item;
    }

    private void requireCurrentVersion(long expectedVersion) {
        if (expectedVersion < 0) {
            throw new IllegalArgumentException("expectedVersion must not be negative");
        }
        if (expectedVersion != version) {
            throw new CartVersionConflictException(expectedVersion, version);
        }
        if (version == Long.MAX_VALUE) {
            throw new IllegalStateException("cart version limit reached");
        }
    }

    private static void validateVariantId(long variantId) {
        if (variantId <= 0) {
            throw new IllegalArgumentException("variantId must be greater than 0");
        }
    }

    private static void validateQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be greater than 0");
        }
    }

    private static String normalizeCouponCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("coupon code must not be blank");
        }
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private void incrementVersion() {
        if (version == Long.MAX_VALUE) {
            throw new IllegalStateException("cart version limit reached");
        }
        version++;
    }
}
