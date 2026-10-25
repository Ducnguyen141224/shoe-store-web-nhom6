package iuh.fit.soleva;

import iuh.fit.soleva.core.entity.*;
import java.util.function.Consumer;

/** Test data using the shared entities after merging the five modules. */
public final class IntegratedFixtures {
    private IntegratedFixtures() {}
    public static Order orderFixture(Consumer<Order> init) { var value=new Order(); init.accept(value); return value; }
    public static OrderItem itemFixture(Consumer<OrderItem> init) { var value=new OrderItem(); init.accept(value); return value; }
    public static ProductVariant variantFixture(Consumer<ProductVariant> init) { var value=new ProductVariant(); init.accept(value); return value; }
    public static UserAccount userFixture(Consumer<UserAccount> init) { var value=new UserAccount(); init.accept(value); return value; }
}
