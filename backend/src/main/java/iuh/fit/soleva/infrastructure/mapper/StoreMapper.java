package iuh.fit.soleva.infrastructure.mapper;
import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.*;
import java.math.BigDecimal;
import java.util.List;
public final class StoreMapper {
 private StoreMapper() {}
 public static String money(BigDecimal value) { return value==null?null:value.toPlainString(); }
 public static VariantResponse variant(ProductVariant v) { return new VariantResponse(v.getId().toString(),v.getSku(),v.getColor().getName(),v.getSize().getLabel(),v.getStockQuantity(),v.isActive(),v.getVersion()); }
 public static ProductResponse product(Product p,List<ProductVariant> variants) { return new ProductResponse(p.getId().toString(),p.getSlug(),p.getName(),money(p.getPrice()),null,p.getLifecycleStatus()==Product.LifecycleStatus.ACTIVE,p.getVersion(),variants.stream().map(StoreMapper::variant).toList()); }
 public static CouponResponse coupon(Coupon c) { return new CouponResponse(c.id.toString(),c.code,c.discountType,money(c.discountValue),money(c.maximumDiscount),money(c.minimumSubtotal),c.startsAt,c.expiresAt,c.usageLimit==null?Integer.MAX_VALUE:c.usageLimit,c.perUserLimit==null?Integer.MAX_VALUE:c.perUserLimit,c.usedCount,c.active,c.version); }
 public static ContactResponse contact(ContactMessage c) { return new ContactResponse(c.id.toString(),c.fullName,c.email,c.subject,c.message,c.status,c.createdAt); }
}
