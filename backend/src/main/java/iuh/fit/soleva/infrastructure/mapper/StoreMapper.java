package iuh.fit.soleva.infrastructure.mapper;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.*;
import java.math.BigDecimal;
import java.util.List;

public final class StoreMapper {
    private StoreMapper() { }
    public static String money(BigDecimal value) { return value == null ? null : value.toPlainString(); }
    public static UserResponse user(UserAccount u) {
        return new UserResponse(u.id.toString(), u.fullName, u.normalizedEmail, u.role);
    }
    public static VariantResponse variant(ProductVariant v) {
        return new VariantResponse(v.id.toString(), v.sku, v.color, v.size, v.stockQuantity, v.active, v.version);
    }
    public static ProductResponse product(Product p, List<ProductVariant> variants) {
        return new ProductResponse(p.getId().toString(), p.getSlug(), p.getName(), money(p.getPrice()), p.getImageUrl(),
                p.isActive(), p.getVersion(), variants.stream().map(StoreMapper::variant).toList());
    }
    public static CouponResponse coupon(Coupon c) {
        return new CouponResponse(c.id.toString(), c.code, c.discountType, money(c.discountValue),
                money(c.maximumDiscount), money(c.minimumSubtotal), c.startsAt, c.expiresAt,
                c.usageLimit, c.perUserLimit, c.usedCount, c.active, c.version);
    }
    public static ContactResponse contact(ContactMessage c) {
        return new ContactResponse(c.id.toString(), c.fullName, c.email, c.subject, c.message, c.status, c.createdAt);
    }
    public static OrderResponse order(StoreOrder o) {
        return new OrderResponse(o.id.toString(), o.orderCode, o.recipient, o.phone, o.address,
                o.status, o.paymentMethod, o.paymentStatus,
                new MoneyTotals(money(o.subtotal), money(o.discountAmount), money(o.shippingFee), money(o.totalAmount), "VND"),
                o.couponCode, o.orderedAt, o.items.stream().map(i -> new OrderLine(i.variant.getId().toString(),
                    i.productName, i.sku, i.color, i.sizeLabel, i.quantity, money(i.unitPrice), money(i.lineTotal))).toList());
    }
}
