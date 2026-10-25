package iuh.fit.soleva.core.model;

/**
 * Dependency-free executable checks for the session cart.
 *
 * <p>Run this class directly from IntelliJ IDEA. It throws AssertionError if a
 * rule is broken and prints a success summary when all checks pass.</p>
 */
public final class SessionCartDemo {

    private SessionCartDemo() {
    }

    public static void main(String[] args) {
        SessionCart firstBrowser = new SessionCart();
        SessionCart secondBrowser = new SessionCart();

        check(firstBrowser.getVersion() == 0, "A new cart must start at version 0");
        check(firstBrowser.getItems().isEmpty(), "A new cart must be empty");

        firstBrowser.addItem(101L, 2, 0);
        check(firstBrowser.getVersion() == 1, "Adding a line must increment the version");
        check(firstBrowser.getTotalQuantity() == 2, "The first quantity must be stored");

        firstBrowser.addItem(101L, 1, 1);
        check(firstBrowser.getLineCount() == 1, "The same variant must be merged");
        check(firstBrowser.getTotalQuantity() == 3, "Merged quantity must be correct");

        firstBrowser.addItem(202L, 1, 2);
        check(firstBrowser.getLineCount() == 2, "A different variant must create another line");

        expectVersionConflict(() -> firstBrowser.setQuantity(101L, 5, 1));
        check(firstBrowser.getTotalQuantity() == 4, "A stale request must not change the cart");

        firstBrowser.setQuantity(101L, 5, 3);
        check(firstBrowser.getVersion() == 4, "Changing quantity must increment the version");
        check(firstBrowser.getTotalQuantity() == 6, "Absolute quantity must be applied");

        firstBrowser.selectCoupon("  soleva10  ", 4);
        check("SOLEVA10".equals(firstBrowser.getCouponCode()), "Coupon must be normalized");

        firstBrowser.removeItem(202L, 5);
        check(firstBrowser.getLineCount() == 1, "Removing a line must update the cart");
        check(firstBrowser.getVersion() == 6, "Removing a line must increment the version");

        expectIllegalArgument(() -> firstBrowser.addItem(303L, 0, 6));
        check(firstBrowser.getVersion() == 6, "Invalid quantity must not change the version");

        check(secondBrowser.getItems().isEmpty(), "Two browser sessions must have independent carts");
        check(secondBrowser.getVersion() == 0, "The second browser cart must remain unchanged");

        System.out.println("All SessionCart checks passed.");
        System.out.printf(
                "First browser: version=%d, lines=%d, totalQuantity=%d, coupon=%s%n",
                firstBrowser.getVersion(),
                firstBrowser.getLineCount(),
                firstBrowser.getTotalQuantity(),
                firstBrowser.getCouponCode()
        );
        System.out.printf(
                "Second browser: version=%d, lines=%d%n",
                secondBrowser.getVersion(),
                secondBrowser.getLineCount()
        );
    }

    private static void expectVersionConflict(Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Expected CartVersionConflictException");
        } catch (CartVersionConflictException expected) {
            check(expected.getExpectedVersion() == 1, "Conflict must expose the expected version");
            check(expected.getActualVersion() == 3, "Conflict must expose the actual version");
        }
    }

    private static void expectIllegalArgument(Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // Expected path.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
