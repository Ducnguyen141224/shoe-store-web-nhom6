package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static iuh.fit.soleva.core.service.CheckoutPricingService.*;

@Service
@RequiredArgsConstructor
public class OrderWorkflowService {
    private final OrderRepository orders;
    private final OrderItemRepository items;
    private final CheckoutDataRepository data;
    private final CheckoutPricingService pricing;
    private final OrderMapper mapper;
    private final TransactionTemplate tx;
    private final ObjectMapper json;

    @Value("${soleva.payment.vietqr.expire-minutes:15}")
    private long qrExpireMinutes = 15;

    private long qrExpireMinutes() {
        return qrExpireMinutes > 0 ? qrExpireMinutes : 15;
    }

    public record OrderView(OrderDetailResponse order, Map<String,Object> payment,
                            List<Map<String,Object>> history, List<String> allowedActions) {}
    public record OrderPage(List<OrderView> content, long totalElements, int page, int size) {}

    public OrderView detail(long id, long userId, boolean admin) {
        return tx.execute(status -> view(owned(id, userId, admin, false), admin));
    }

    private Order owned(long id, long userId, boolean admin, boolean lock) {
        var order = (lock ? orders.findLockedById(id) : orders.findById(id))
                .orElseThrow(OrderNotFoundException::new);
        if (!admin && !Objects.equals(order.getUserId(), userId)) throw new OrderNotFoundException();
        return order;
    }

    public OrderView create(long userId, CheckoutCart cart, CheckoutRequest request, String key) {
        if (key == null || !key.matches("[A-Za-z0-9_-]{8,100}"))
            throw conflict("INVALID_KEY", "Idempotency-Key phải dài 8–100 ký tự chữ, số, _ hoặc -.");
        String requestHash = hash(pricing.encode(request));
        return retryCreate(() -> tx.execute(status -> {
            lockUser(userId);
            // The user row already serializes this user's submissions. Locking a missing
            // request key would acquire a gap lock and deadlock unrelated buyers.
            var previous = data.one("SELECT * FROM order_requests WHERE user_id=? AND idempotency_key=?", userId, key);
            if (previous != null) {
                if (!requestHash.equals(previous.get("request_fingerprint")))
                    throw conflict("IDEMPOTENCY_CONFLICT", "Key đã được dùng cho nội dung đặt hàng khác.");
                return view(owned(((Number)previous.get("order_id")).longValue(), userId, false, false), false);
            }
            CheckoutQuote quoted = cart.quote;
            if (quoted == null || !quoted.token().equals(request.quoteToken())
                    || !Objects.equals(quoted.userId(), userId) || quoted.cartVersion() != request.cartVersion()
                    || cart.version != request.cartVersion() || !quoted.expiresAt().isAfter(Instant.now()))
                throw conflict("QUOTE_CHANGED", "Báo giá hết hạn hoặc giỏ đã đổi. Hãy lấy báo giá mới.");
            String cartKey = "cart-" + hash(cart.identity + ":" + cart.version);
            if (data.one("SELECT id FROM order_requests WHERE user_id=? AND idempotency_key=?", userId, cartKey) != null)
                throw conflict("CART_ALREADY_ORDERED", "Phiên bản giỏ này đã được đặt.");
            var selectedIds = quoted.lines().stream().map(CheckoutQuote.Line::variantId).toList();
            CheckoutQuote current = pricing.calculate(CheckoutPricingService.select(cart, null, selectedIds), userId, true);
            if (!quoted.fingerprint().equals(current.fingerprint()))
                throw conflict("QUOTE_CHANGED", "Giá hoặc chính sách đã đổi. Hãy xác nhận báo giá mới.");
            Order order = new Order();
            order.setOrderCode(generateOrderCode());
            order.setUserId(userId);
            order.setRecipientName(request.recipientName().trim());
            order.setRecipientEmail(request.recipientEmail().trim());
            order.setRecipientPhone(request.recipientPhone().trim());
            order.setShippingAddress(request.shippingAddress().trim());
            order.setCustomerNote(request.customerNote());
            order.setPaymentMethod(request.paymentMethod());
            order.setSubtotal(current.subtotal());
            order.setDiscountAmount(current.discountAmount());
            order.setShippingFee(current.shippingFee());
            order.setTotalAmount(current.totalAmount());
            order.setFreeShippingThresholdSnapshot(current.shippingThreshold());
            order.setBaseShippingFeeSnapshot(current.baseShippingFee());
            if (current.coupon() != null) {
                order.setCouponId(current.coupon().id());
                order.setCouponCodeSnapshot(current.coupon().code());
                order.setCouponPolicySnapshot(pricing.encode(current.coupon()));
            }
            orders.saveAndFlush(order);
            for (var line : current.lines()) {
                OrderItem item = new OrderItem();
                item.setOrder(order);
                item.setVariantId(line.variantId());
                item.setProductCodeSnapshot(line.productCode());
                item.setSkuSnapshot(line.sku());
                item.setProductNameSnapshot(line.name());
                item.setColorNameSnapshot(line.color());
                item.setSizeLabelSnapshot(line.size());
                item.setImageStorageKeySnapshot(line.imageStorageKey());
                item.setImageMediaKindSnapshot(line.imageMediaKind());
                item.setImageSpriteIndexSnapshot(line.imageSpriteIndex());
                item.setQuantity(line.quantity());
                item.setUnitPrice(line.unitPrice());
                item.setLineTotal(line.unitPrice().multiply(BigDecimal.valueOf(line.quantity())));
                items.save(item);
                changeStock(line.variantId(), -line.quantity(), order.getId(), "ORDER_PLACED",
                        "place-" + order.getId() + "-" + line.variantId(), userId);
            }
            if (order.getCouponId() != null) {
                data.update("UPDATE coupons SET redemption_count=redemption_count+1,version=version+1 WHERE id=?", order.getCouponId());
                data.update("INSERT INTO coupon_redemptions(coupon_id,user_id,order_id,discount_amount) VALUES(?,?,?,?)",
                        order.getCouponId(), userId, order.getId(), order.getDiscountAmount());
            }
            data.update("""
                INSERT INTO payments(order_id,method,amount,reference,due_at)
                VALUES(?,?,?,?,?)
                """, order.getId(), order.getPaymentMethod().name(), order.getTotalAmount(),
                    order.getOrderCode() + "R0",
                    order.getPaymentMethod() == PaymentMethod.BANK_QR ? LocalDateTime.now(ZoneOffset.UTC).plusMinutes(qrExpireMinutes()) : null);
            history(order, null, order.getStatus(), userId, "Đặt hàng");
            outbox(order, "ORDER_CREATED", "created-" + order.getId());
            for (String requestKey : List.of(key, cartKey))
                data.update("INSERT INTO order_requests(user_id,idempotency_key,request_fingerprint,order_id,expires_at) VALUES(?,?,?,?,?)",
                        userId, requestKey, requestHash, order.getId(), LocalDateTime.now(ZoneOffset.UTC).plusDays(7));
            items.flush();
            return view(order, false);
        }));
    }

    // MariaDB có thể trả ER_CHECKREAD (1020) khi locking read chờ một dòng vừa đổi.
    // Retry toàn transaction sau rollback để đọc lại tồn; cùng key vẫn bảo đảm một đơn.
    private <T> T retryCreate(java.util.function.Supplier<T> work) {
        for(int attempt=0;;attempt++) {
            try { return work.get(); }
            catch(org.springframework.dao.DataAccessException error) {
                boolean retry=error instanceof org.springframework.dao.TransientDataAccessException;
                for(Throwable cause=error;cause!=null;cause=cause.getCause())
                    if(cause instanceof java.sql.SQLException sql && sql.getErrorCode()==1020) retry=true;
                if(!retry) throw error;
                if(attempt>=2) throw conflict("CONCURRENT_UPDATE","Tồn kho đang thay đổi. Vui lòng lấy lại báo giá.");
            }
        }
    }

    public OrderPage list(long userId, boolean admin, String q, String filter, String date, int page, int size) {
        if (page < 0 || size < 1 || size > 50 || page > 100000)
            throw conflict("INVALID_PAGE", "Trang không hợp lệ; kích thước trang tối đa 50.");
        return tx.execute(s -> {
            StringBuilder where = new StringBuilder(" WHERE 1=1");
            List<Object> args = new ArrayList<>();
            if (!admin) { where.append(" AND user_id=?"); args.add(userId); }
            if (q != null && !q.isBlank()) {
                where.append(" AND (order_code LIKE ? OR recipient_name LIKE ?)");
                args.add("%" + q.trim() + "%"); args.add("%" + q.trim() + "%");
            }
            if (filter != null && !filter.isBlank()) {
                try { OrderStatus.valueOf(filter); } catch (IllegalArgumentException e) { throw conflict("INVALID_STATUS", "Trạng thái không hợp lệ."); }
                where.append(" AND status=?"); args.add(filter);
            }
            if (date != null && !date.isBlank()) {
                LocalDate day;
                try { day = LocalDate.parse(date); } catch (Exception e) { throw conflict("INVALID_DATE", "Ngày không hợp lệ."); }
                where.append(" AND ordered_at>=? AND ordered_at<?");
                args.add(day.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime());
                args.add(day.plusDays(1).atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime());
            }
            long total = ((Number)data.one("SELECT COUNT(*) n FROM orders" + where, args.toArray()).get("n")).longValue();
            args.add(size); args.add((long)page * size);
            var rows = data.query("SELECT id FROM orders" + where + " ORDER BY ordered_at DESC,id DESC LIMIT ? OFFSET ?", args.toArray());
            return new OrderPage(rows.stream().map(row -> view(owned(((Number)row.get("id")).longValue(), userId, admin, false), admin)).toList(), total, page, size);
        });
    }

    public OrderView edit(long id, long itemId, int quantity, long version, long actor) {
        return orderTransaction(id, actor, s -> {
            Order order = owned(id, actor, true, true);
            checkVersion(order, version);
            var payment = payment(order, true);
            if (!List.of(OrderStatus.PENDING_CONFIRMATION, OrderStatus.CONFIRMED).contains(order.getStatus())
                    || !"UNPAID".equals(payment.get("status")))
                throw conflict("ORDER_NOT_EDITABLE", "Chỉ sửa đơn chưa giao và chưa thanh toán.");
            var lines = items.findAllByOrder_IdOrderByIdAsc(id);
            OrderItem target = lines.stream().filter(i -> i.getId() == itemId).findFirst().orElseThrow(OrderNotFoundException::new);
            if (quantity < 1 || quantity > 999) throw conflict("INVALID_QUANTITY", "Số lượng phải từ 1 đến 999.");
            lockVariants(lines);
            int delta = quantity - target.getQuantity();
            if (delta > 0) pricing.requireAvailable(data.variant(target.getVariantId(), true), delta);
            if (delta != 0) changeStock(target.getVariantId(), -delta, id, "ORDER_ITEM_EDIT",
                    "edit-" + id + "-" + itemId + "-" + version, actor);
            target.setQuantity(quantity);
            target.setLineTotal(target.getUnitPrice().multiply(BigDecimal.valueOf(quantity)));
            BigDecimal subtotal = lines.stream().map(OrderItem::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            CheckoutQuote.CouponPolicy coupon = readPolicy(order);
            order.setSubtotal(subtotal);
            order.setDiscountAmount(OrderPricing.discount(subtotal, coupon));
            order.setShippingFee(OrderPricing.shipping(subtotal, order.getFreeShippingThresholdSnapshot(), order.getBaseShippingFeeSnapshot()));
            order.setTotalAmount(subtotal.subtract(order.getDiscountAmount()).add(order.getShippingFee()));
            items.saveAndFlush(target);
            if (order.getCouponId() != null)
                data.update("UPDATE coupon_redemptions SET discount_amount=? WHERE order_id=?", order.getDiscountAmount(), id);
            int revision = ((Number)payment.get("payment_revision")).intValue() + 1;
            data.update("""
                UPDATE payments SET amount=?, payment_revision=?, reference=?, due_at=?,version=version+1 WHERE order_id=?
                """, order.getTotalAmount(), revision, order.getOrderCode() + "R" + revision,
                    order.getPaymentMethod() == PaymentMethod.BANK_QR ? LocalDateTime.now(ZoneOffset.UTC).plusMinutes(qrExpireMinutes()) : null, id);
            touch(order);
            history(order, order.getStatus(), order.getStatus(), actor, "Sửa số lượng SKU " + target.getSkuSnapshot() + " thành " + quantity);
            outbox(order, "ORDER_UPDATED", "edit-" + id + "-" + order.getVersion());
            return view(order, true);
        });
    }

    public OrderView transition(long id, OrderStatus next, String reason, long version, long actor) {
        return orderTransaction(id, actor, s -> {
            Order order = owned(id, actor, true, true);
            checkVersion(order, version);
            var payment = payment(order, true);
            if (next == OrderStatus.CANCELLED) return cancelInside(order, payment, reason, actor, true, true);
            if(data.one("SELECT id FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL' AND status='REQUESTED' FOR UPDATE",id)!=null)
                throw conflict("CANCELLATION_PENDING","Đơn có yêu cầu hủy chờ duyệt. Hãy xử lý tại Hủy / Đổi / Trả trước.");
            OrderStatus before = order.getStatus();
            boolean valid = before == OrderStatus.PENDING_CONFIRMATION && next == OrderStatus.CONFIRMED
                    || before == OrderStatus.CONFIRMED && next == OrderStatus.SHIPPING
                    || before == OrderStatus.SHIPPING && next == OrderStatus.COMPLETED;
            if (!valid) throw conflict("INVALID_TRANSITION", "Không được chuyển trạng thái theo bước này.");
            if (order.getPaymentMethod() == PaymentMethod.BANK_QR && !"PAID".equals(payment.get("status")))
                throw conflict("PAYMENT_REQUIRED", "Đơn QR cần xác nhận thanh toán trước khi xử lý tiếp.");
            if (next == OrderStatus.COMPLETED && !"PAID".equals(payment.get("status")))
                throw conflict("PAYMENT_REQUIRED", "Cần xác nhận đã thu COD trước khi hoàn thành đơn.");
            order.setStatus(next);
            touch(order);
            history(order, before, next, actor, reason);
            outbox(order, "ORDER_UPDATED", "transition-" + id + "-" + order.getVersion(), reason, (String) payment.get("status"));
            return view(order, true);
        });
    }

    public OrderView cancel(long id, long userId, boolean admin, String reason, long version) {
        return cancel(id, userId, admin, reason, version, true);
    }

    public OrderView cancel(long id, long userId, boolean admin, String reason, long version, boolean returnedStockReceived) {
        return orderTransaction(id, userId, s -> {
            Order order = owned(id, userId, admin, true);
            if (order.getStatus() == OrderStatus.CANCELLED) return view(order, admin);
            checkVersion(order, version);
            return cancelInside(order, payment(order, true), reason, userId, admin, returnedStockReceived);
        });
    }

    private OrderView cancelInside(Order order, Map<String,Object> payment, String reason, Long actor, boolean admin, boolean returnedStockReceived) {
        if (reason == null || reason.isBlank() || reason.length() > 1000)
            throw conflict("REASON_REQUIRED", "Cần lý do hủy tối đa 1000 ký tự.");
        if (order.getStatus() != OrderStatus.PENDING_CONFIRMATION
                && !(admin && (order.getStatus() == OrderStatus.CONFIRMED || order.getStatus() == OrderStatus.SHIPPING)))
            throw conflict("ORDER_NOT_CANCELLABLE", "Đơn không còn được phép hủy.");
        if (order.getStatus() == OrderStatus.SHIPPING && !returnedStockReceived)
            throw conflict("GOODS_NOT_RECEIVED", "Cần xác nhận đã nhận lại hàng hoàn về kho trước khi hủy đơn đang giao.");
        OrderStatus before = order.getStatus();
        var lines = items.findAllByOrder_IdOrderByIdAsc(order.getId());
        lockVariants(lines);
        if (order.getStockRestoredAt() == null) {
            for (var item : lines) changeStock(item.getVariantId(), item.getQuantity(), order.getId(),
                    "ORDER_CANCELLED", "cancel-" + order.getId() + "-" + item.getVariantId(), actor);
            order.setStockRestoredAt(LocalDateTime.now(ZoneOffset.UTC));
        }
        if (order.getCouponId() != null) {
            data.one("SELECT id FROM coupons WHERE id=? FOR UPDATE", order.getCouponId());
            int reversed = data.update("UPDATE coupon_redemptions SET status='REVERSED',reversed_at=UTC_TIMESTAMP(6) WHERE order_id=? AND status='USED'", order.getId());
            if (reversed == 1) data.update("UPDATE coupons SET redemption_count=GREATEST(0,redemption_count-1),version=version+1 WHERE id=?", order.getCouponId());
        }
        String nextPaymentStatus = (String) payment.get("status");
        if ("PAID".equals(payment.get("status"))) {
            data.update("INSERT INTO refunds(payment_id,operation_key,amount,reason) VALUES(?,?,?,?)",
                    payment.get("id"), "cancel-" + order.getId(), payment.get("amount"), reason);
            data.update("UPDATE payments SET status='REFUND_PENDING',version=version+1 WHERE id=?", payment.get("id"));
            nextPaymentStatus = "REFUND_PENDING";
        } else if ("UNPAID".equals(payment.get("status"))) {
            data.update("UPDATE payments SET status='CANCELLED',version=version+1 WHERE id=?", payment.get("id"));
            nextPaymentStatus = "CANCELLED";
        }
        order.setStatus(OrderStatus.CANCELLED);
        touch(order);
        history(order, before, order.getStatus(), actor, reason);
        outbox(order, "ORDER_CANCELLED", "cancel-" + order.getId(), reason, nextPaymentStatus);
        return view(order, admin);
    }

    public List<Map<String,Object>> reorderPreview(long id, long userId) {
        return tx.execute(s -> {
            owned(id, userId, false, false);
            return items.findAllByOrder_IdOrderByIdAsc(id).stream().map(item -> {
                Map<String,Object> result = new LinkedHashMap<>();
                result.put("variantId", item.getVariantId().toString());
                result.put("quantity", item.getQuantity());
                result.put("name", item.getProductNameSnapshot());
                var row = data.variant(item.getVariantId(), false);
                try {
                    pricing.requireAvailable(row, item.getQuantity());
                    result.put("available", true);
                    result.put("unitPrice", pricing.unitPrice(row).toPlainString());
                } catch (OrderConflictException e) {
                    result.put("available", false);
                    result.put("reason", e.getMessage());
                }
                return result;
            }).toList();
        });
    }

    private void lockUser(long userId) {
        var user = data.one("SELECT status FROM users WHERE id=? FOR UPDATE", userId);
        if (user == null || !"ACTIVE".equals(user.get("status")))
            throw conflict("ACCOUNT_LOCKED", "Tài khoản không hoạt động.");
    }

    private <T> T orderTransaction(long id, Long actor,
            java.util.function.Function<org.springframework.transaction.TransactionStatus,T> work) {
        // Read the immutable owner before opening the transaction, then lock all user
        // rows in ID order before order/variants/coupon. This also prevents FK lock
        // inversions with checkout (user -> variants -> outbox/history).
        var owner = data.one("SELECT user_id FROM orders WHERE id=?",id);
        if (owner == null) throw new OrderNotFoundException();
        long ownerId = ((Number)owner.get("user_id")).longValue();
        return tx.execute(status -> {
            java.util.stream.Stream.of(ownerId,actor).filter(Objects::nonNull).distinct().sorted()
                    .forEach(user -> data.one("SELECT id FROM users WHERE id=? FOR UPDATE",user));
            return work.apply(status);
        });
    }
    private void lockVariants(List<OrderItem> lines) {
        lines.stream().map(OrderItem::getVariantId).distinct().sorted().forEach(id ->
                data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE", id));
    }
    private void changeStock(long variant, int delta, long order, String reason, String key, Long actor) {
        int changed = data.update("UPDATE product_variants SET stock_quantity=stock_quantity+?,version=version+1 WHERE id=? AND stock_quantity+?>=0", delta, variant, delta);
        if (changed != 1) throw conflict("INSUFFICIENT_STOCK", "Không đủ tồn kho.");
        data.update("INSERT INTO inventory_movements(variant_id,order_id,delta_quantity,reason,operation_key,actor_id) VALUES(?,?,?,?,?,?)",
                variant, order, delta, reason, key, actor);
    }
    private Map<String,Object> payment(Order order, boolean lock) {
        var result = data.one("SELECT * FROM payments WHERE order_id=?" + (lock ? " FOR UPDATE" : ""), order.getId());
        if (result == null) throw conflict("PAYMENT_MISSING", "Đơn chưa có bản ghi thanh toán; cần kiểm tra dữ liệu.");
        return result;
    }
    private void checkVersion(Order order, long version) {
        if (order.getVersion() != version) throw conflict("STALE_ORDER", "Đơn đã thay đổi. Hãy tải lại.");
    }
    private void touch(Order order) {
        order.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        orders.saveAndFlush(order);
    }
    private CheckoutQuote.CouponPolicy readPolicy(Order order) {
        if (order.getCouponPolicySnapshot() == null) return null;
        try { return json.readValue(order.getCouponPolicySnapshot(), CheckoutQuote.CouponPolicy.class); }
        catch (Exception e) { throw conflict("INVALID_SNAPSHOT", "Snapshot voucher không hợp lệ."); }
    }
    private void history(Order order, OrderStatus before, OrderStatus after, Long actor, String reason) {
        var user = actor == null ? null : data.one("SELECT full_name FROM users WHERE id=?",actor);
        data.update("INSERT INTO order_status_history(order_id,from_status,to_status,actor_id,actor_name_snapshot,reason) VALUES(?,?,?,?,?,?)",
                order.getId(), before == null ? null : before.name(), after.name(), actor,
                user == null ? "Hệ thống" : user.get("full_name"), reason);
        data.update("INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary) VALUES(?,?,?,?,?)",
                actor,"ORDER_" + after.name(),"ORDER",order.getId().toString(),
                pricing.encode(Map.of("reason",reason == null ? "" : reason,
                        "from",before == null ? "" : before.name(),"to",after.name(),"version",order.getVersion())));
    }
    private void outbox(Order order, String template, String key) {
        outbox(order, template, key, null, null);
    }
    private void outbox(Order order, String template, String key, String reason, String paymentStatus) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", order.getId().toString());
        payload.put("orderCode", order.getOrderCode());
        payload.put("fullName", order.getRecipientName() == null ? "" : order.getRecipientName());
        payload.put("totalAmount", order.getTotalAmount().toPlainString());
        payload.put("status", order.getStatus().name());
        if (reason != null && !reason.isBlank()) payload.put("reason", reason);
        if (paymentStatus != null && !paymentStatus.isBlank()) payload.put("paymentStatus", paymentStatus);
        data.update("INSERT INTO email_outbox(event_key,user_id,template_code,recipient_email,payload) VALUES(?,?,?,?,?)",
                key, order.getUserId(), template, order.getRecipientEmail(), pricing.encode(payload));
    }
    private OrderView view(Order order, boolean admin) {
        var payment = data.one("SELECT status,method,amount,reference,due_at FROM payments WHERE order_id=?", order.getId());
        if (payment != null && payment.get("amount") != null) payment.put("amount", payment.get("amount").toString());
        var actions = new ArrayList<String>();
        String paid = payment == null ? "MISSING" : (String)payment.get("status");
        if (admin && List.of(OrderStatus.PENDING_CONFIRMATION,OrderStatus.CONFIRMED,OrderStatus.SHIPPING).contains(order.getStatus()))
            actions.add("CANCEL");
        if (!admin && List.of(OrderStatus.PENDING_CONFIRMATION,OrderStatus.CONFIRMED).contains(order.getStatus())) actions.add("REQUEST_CANCEL");
        if (admin) {
            if (List.of(OrderStatus.PENDING_CONFIRMATION,OrderStatus.CONFIRMED).contains(order.getStatus()) && "UNPAID".equals(paid)) actions.add("EDIT_ITEMS");
            if (order.getStatus() == OrderStatus.PENDING_CONFIRMATION && (order.getPaymentMethod() == PaymentMethod.COD || "PAID".equals(paid))) actions.add("CONFIRMED");
            if (order.getStatus() == OrderStatus.CONFIRMED && (order.getPaymentMethod() == PaymentMethod.COD || "PAID".equals(paid))) actions.add("SHIPPING");
            if (order.getStatus() == OrderStatus.SHIPPING && "PAID".equals(paid)) actions.add("COMPLETED");
        } else actions.add("REORDER");
        return new OrderView(mapper.toDetailResponse(order, items.findAllByOrder_IdOrderByIdAsc(order.getId())),
                payment, data.query("SELECT from_status,to_status,reason,occurred_at FROM order_status_history WHERE order_id=? ORDER BY occurred_at,id", order.getId()), actions);
    }

    private static final char[] ORDER_CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final java.security.SecureRandom ORDER_CODE_RANDOM = new java.security.SecureRandom();

    private String generateOrderCode() {
        StringBuilder code = new StringBuilder(12);
        code.append("SLV");
        for (int i = 0; i < 9; i++) {
            code.append(ORDER_CODE_ALPHABET[ORDER_CODE_RANDOM.nextInt(ORDER_CODE_ALPHABET.length)]);
        }
        return code.toString();
    }

    @Scheduled(fixedDelayString = "${soleva.orders.expiry-delay-ms:3000}")
    public void expireQrOrders() {
        var due = data.query("""
            SELECT o.id FROM orders o JOIN payments p ON p.order_id=o.id
            WHERE p.method='BANK_QR' AND p.status='UNPAID' AND p.due_at<UTC_TIMESTAMP(6)
              AND o.status IN ('PENDING_CONFIRMATION','CONFIRMED') LIMIT 100
            """);
        for (var row : due) {
            orderTransaction(((Number)row.get("id")).longValue(), null, s -> {
                Order order = orders.findLockedById(((Number)row.get("id")).longValue()).orElseThrow();
                var pay = payment(order, true);
                if ("UNPAID".equals(pay.get("status")) && pay.get("due_at") != null
                        && date(pay.get("due_at")).isBefore(LocalDateTime.now(ZoneOffset.UTC))
                        && List.of(OrderStatus.PENDING_CONFIRMATION, OrderStatus.CONFIRMED).contains(order.getStatus()))
                    cancelInside(order, pay, "Thanh toán không thành công: hết hạn chuyển khoản QR", null, true, true);
                return null;
            });
        }
    }
}
