package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.model.CheckoutCart;
import iuh.fit.soleva.core.model.CheckoutQuote;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CheckoutPricingService {
    private final CheckoutDataRepository data;
    private final ObjectMapper json;
    private final PromotionService promotions;
    @Value("${soleva.shipping.threshold:1500000}")
    private BigDecimal threshold;
    @Value("${soleva.shipping.fee:30000}")
    private BigDecimal fee;

    public static CheckoutCart select(CheckoutCart cart, String cartId, List<Long> variantIds) {
        if (cartId != null && !cart.identity.equals(cartId)) {
            throw conflict("CART_SELECTION_CHANGED", "Giỏ hàng đã thay đổi. Vui lòng chọn lại sản phẩm.");
        }
        if (variantIds == null) return cart;

        var selectedIds = new HashSet<>(variantIds);
        if (selectedIds.isEmpty()) throw conflict("EMPTY_SELECTION", "Vui lòng chọn sản phẩm để thanh toán.");
        if (selectedIds.size() != variantIds.size()) {
            throw conflict("DUPLICATE_VARIANT", "Mỗi biến thể chỉ được chọn một lần.");
        }
        var lines = cart.lines.stream().filter(line -> selectedIds.contains(line.variantId())).toList();
        if (lines.size() != selectedIds.size()) {
            throw conflict("CART_SELECTION_CHANGED", "Sản phẩm đã chọn không còn trong giỏ. Vui lòng chọn lại.");
        }
        var selection = new CheckoutCart(cart.identity);
        selection.lines = lines;
        selection.version = cart.version;
        selection.couponCode = cart.couponCode;
        return selection;
    }

    public CheckoutQuote calculate(CheckoutCart cart, Long userId, boolean lock) {
        if (cart.lines.isEmpty()) throw conflict("EMPTY_CART", "Giỏ hàng trống.");
        if (cart.lines.size()>100) throw conflict("CART_LIMIT", "Mỗi đơn hàng tối đa 100 biến thể. Vui lòng giảm số mẫu đã chọn.");
        var lines = new ArrayList<CheckoutQuote.Line>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (var entry : cart.lines.stream().sorted(Comparator.comparingLong(CheckoutCart.Line::variantId)).toList()) {
            var row = data.variant(entry.variantId(), lock);
            requirePurchasable(row, entry.quantity(), lock);
            BigDecimal price = unitPrice(row);
            lines.add(new CheckoutQuote.Line(entry.variantId(), entry.quantity(),
                    (String)row.get("code"), (String)row.get("sku"), (String)row.get("name"),
                    (String)row.get("color_name"), (String)row.get("size_label"), price,
                    (String)row.get("storage_key"), (String)row.get("media_kind"),
                    row.get("sprite_index") == null ? null : ((Number)row.get("sprite_index")).byteValue()));
            subtotal = subtotal.add(price.multiply(BigDecimal.valueOf(entry.quantity())));
        }
        CheckoutQuote.CouponPolicy coupon = coupon(cart.couponCode, userId, subtotal, lock);
        BigDecimal discount = OrderPricing.discount(subtotal, coupon);
        BigDecimal shipping = OrderPricing.shipping(subtotal, threshold, fee);
        String fingerprint = hash(encode(Arrays.asList(cart.identity, cart.version, userId,
                lines, coupon, threshold, fee, subtotal, discount, shipping)));
        return new CheckoutQuote(UUID.randomUUID().toString(), fingerprint, cart.version,
                Instant.now().plusSeconds(600), userId, List.copyOf(lines), subtotal, discount,
                shipping, subtotal.subtract(discount).add(shipping), threshold, fee, coupon);
    }

    public void requireAvailable(Map<String,Object> row, int quantity) {
        if (quantity <= 0 || quantity > 999) throw conflict("INVALID_QUANTITY", "Số lượng phải từ 1 đến 999.");
        if (row == null || !truth(row.get("active")) || !truth(row.get("color_active"))
                || !truth(row.get("size_active")) || !"ACTIVE".equals(row.get("lifecycle_status"))) {
            throw conflict("VARIANT_UNAVAILABLE", "Biến thể không còn được bán.");
        }
        if(!(row.get("price") instanceof BigDecimal price) || price.signum()<=0)
            throw conflict("VARIANT_UNAVAILABLE","Sản phẩm chưa có giá bán hợp lệ.");
        if (((Number)row.get("stock_quantity")).intValue() < quantity)
            throw conflict("INSUFFICIENT_STOCK", "Không đủ tồn cho SKU " + row.get("sku"));
    }

    public BigDecimal unitPrice(Map<String,Object> row) {
        BigDecimal base = row.get("price") instanceof BigDecimal p ? p : BigDecimal.ZERO;
        return promotions.price(((Number) row.get("product_id")).longValue(), base);
    }

    public int purchasableStock(Map<String,Object> row, boolean lock) {
        if (row == null) return 0;
        int stock = ((Number) row.get("stock_quantity")).intValue();
        int reserved = data.exchangeReservedStock(((Number) row.get("id")).longValue(), lock);
        return Math.max(0, stock - reserved);
    }

    public void requirePurchasable(Map<String,Object> row, int quantity, boolean lock) {
        requireAvailable(row, quantity);
        if (purchasableStock(row, lock) < quantity)
            throw conflict("INSUFFICIENT_STOCK", "Không đủ tồn khả dụng cho SKU " + row.get("sku")
                    + ". Một phần hàng đang được giữ cho yêu cầu đổi hàng.");
    }

    private CheckoutQuote.CouponPolicy coupon(String code, Long userId, BigDecimal subtotal, boolean lock) {
        if (code == null || code.isBlank()) return null;
        var row = data.one("SELECT * FROM coupons WHERE code=?" + (lock ? " FOR UPDATE" : ""),
                code.trim().toUpperCase(Locale.ROOT));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (row == null || !truth(row.get("active"))
                || (row.get("starts_at") != null && date(row.get("starts_at")).isAfter(now))
                || (row.get("ends_at") != null && !date(row.get("ends_at")).isAfter(now))
                || subtotal.compareTo((BigDecimal)row.get("minimum_subtotal")) < 0)
            throw conflict("COUPON_UNAVAILABLE", "Mã giảm giá hết hạn hoặc đơn chưa đủ điều kiện.");
        Number maximum = (Number)row.get("max_redemptions");
        if (maximum != null && ((Number)row.get("redemption_count")).intValue() >= maximum.intValue())
            throw conflict("COUPON_LIMIT", "Mã giảm giá đã hết lượt.");
        Number perCustomer = (Number)row.get("max_per_customer");
        if (userId != null && perCustomer != null) {
            var count = data.one("SELECT COUNT(*) used FROM coupon_redemptions WHERE coupon_id=? AND user_id=? AND status='USED'",
                    row.get("id"), userId);
            if (((Number)count.get("used")).intValue() >= perCustomer.intValue())
                throw conflict("COUPON_LIMIT", "Bạn đã dùng hết lượt của mã này.");
        }
        return new CheckoutQuote.CouponPolicy(((Number)row.get("id")).longValue(),
                (String)row.get("code"), (String)row.get("discount_type"),
                (BigDecimal)row.get("discount_value"), (BigDecimal)row.get("max_discount_amount"),
                (BigDecimal)row.get("minimum_subtotal"));
    }

    public String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Không mã hóa được dữ liệu đơn.", e); }
    }
    public List<String> decodeStringList(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) return List.of();
        try {
            List<String> values = json.readValue(rawJson, new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {});
            return values == null ? List.of() : values;
        } catch (Exception e) {
            return List.of();
        }
    }
    public static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    public static boolean truth(Object value) {
        return Boolean.TRUE.equals(value) || value instanceof Number n && n.intValue() == 1;
    }
    public static LocalDateTime date(Object value) {
        return value instanceof java.sql.Timestamp t ? LocalDateTime.ofInstant(t.toInstant(),ZoneOffset.UTC) : (LocalDateTime)value;
    }
    public static OrderConflictException conflict(String code, String message) {
        return new OrderConflictException(code, message);
    }
}
