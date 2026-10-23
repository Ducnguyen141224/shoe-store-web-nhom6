package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.StoreMapper;
import iuh.fit.soleva.infrastructure.security.TokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.LockModeType;

@Service @Transactional(readOnly=true)
public class OrderService {
    public record Placement(OrderResponse order,boolean created) { }
    @PersistenceContext private EntityManager entityManager;
    private final UserAccountRepository users;
    private final StoreOrderRepository orders;
    private final ProductVariantRepository variants;
    private final ProductRepository products;
    private final CouponRepository coupons;
    private final CouponRedemptionRepository redemptions;
    private final CouponService couponService;
    private final PricingService pricing;
    private final QuoteService quotes;
    private final TokenService tokens;
    private final OutboxService outbox;
    private final Clock clock;
    private final InventoryMovementRepository movements;
    public OrderService(UserAccountRepository users,StoreOrderRepository orders,ProductVariantRepository variants,
            ProductRepository products,CouponRepository coupons,CouponRedemptionRepository redemptions,CouponService couponService,
            PricingService pricing,QuoteService quotes,TokenService tokens,OutboxService outbox,Clock clock,InventoryMovementRepository movements) {
        this.users=users; this.orders=orders; this.variants=variants; this.products=products; this.coupons=coupons;
        this.redemptions=redemptions; this.couponService=couponService; this.pricing=pricing; this.quotes=quotes;
        this.tokens=tokens; this.outbox=outbox; this.clock=clock; this.movements=movements;
    }
    @Transactional
    public Placement place(SessionCart cart,long userId,String key,OrderRequest request) {
        if(key==null || !key.matches("[A-Za-z0-9_-]{8,80}")) throw new BusinessException(400,"IDEMPOTENCY_KEY_REQUIRED","Gửi Idempotency-Key từ 8 đến 80 ký tự chữ, số, gạch ngang hoặc gạch dưới");
        // Serializes concurrent order/wishlist writes for one user across sessions.
        UserAccount user=users.lockById(userId).orElseThrow();
        String requestHash=tokens.fingerprint(request);
        Optional<StoreOrder> existing=orders.findByUserIdAndIdempotencyKey(userId,key);
        if(existing.isPresent()) {
            if(!existing.get().requestFingerprint.equals(requestHash)) throw new BusinessException(409,"IDEMPOTENCY_CONFLICT","Key đã được dùng với nội dung khác");
            return new Placement(StoreMapper.order(existing.get()),false);
        }
        if(!user.active) throw new BusinessException(403,"ACCOUNT_LOCKED","Tài khoản đã bị khóa");
        // Lock variants in a stable order, then products, then the selected coupon.
        // Shared by stock edits and checkout; re-read all authoritative values under lock.
        Map<Long,ProductVariant> locked=new TreeMap<>();
        for(SessionCartItem line:cart.getItems().stream().sorted(Comparator.comparingLong(SessionCartItem::variantId)).toList()) {
            ProductVariant v=variants.lockById(line.variantId()).orElseThrow(() -> new BusinessException(409,"VARIANT_UNAVAILABLE","Biến thể đã bị xóa"));
            locked.put(v.id,v);
        }
        for(long productId:locked.values().stream().map(v -> v.product.getId()).distinct().sorted().toList()) {
            Product product=products.lockById(productId).orElseThrow();
            entityManager.refresh(product,LockModeType.PESSIMISTIC_WRITE);
        }
        Coupon coupon=null;
        if(cart.getCouponCode()!=null) coupon=coupons.lockByCode(cart.getCouponCode())
                .orElseThrow(() -> new BusinessException(422,"COUPON_NOT_FOUND","Mã không còn tồn tại"));
        CartResponse current=pricing.price(cart,userId);
        quotes.verify(request.quoteToken(),cart,current,userId);
        if(!current.checkoutAllowed()) throw new BusinessException(409,"CART_NOT_READY","Giỏ hàng không còn đủ điều kiện đặt hàng");
        if(coupon!=null) couponService.discount(coupon,new BigDecimal(current.totals().subtotal()),userId);

        StoreOrder order=new StoreOrder(); order.user=user; order.orderCode="SLV-"+UUID.randomUUID();
        order.idempotencyKey=key; order.requestFingerprint=requestHash;
        order.cartFingerprint=quotes.fingerprint(cart,current,userId);
        order.recipient=request.recipient().trim(); order.phone=request.phone().trim(); order.address=request.address().trim();
        order.subtotal=new BigDecimal(current.totals().subtotal()); order.discountAmount=new BigDecimal(current.totals().discountAmount());
        order.shippingFee=new BigDecimal(current.totals().shippingFee()); order.totalAmount=new BigDecimal(current.totals().totalAmount());
        order.couponCode=cart.getCouponCode(); order.orderedAt=clock.instant();
        for(SessionCartItem line:cart.getItems()) {
            ProductVariant v=locked.get(line.variantId());
            if(!v.active || !v.product.isActive() || v.stockQuantity<line.quantity()) throw new BusinessException(409,"INSUFFICIENT_STOCK","Tồn kho không đủ");
            StoreOrderItem item=new StoreOrderItem(); item.order=order; item.variant=v; item.sku=v.sku;
            item.productName=v.product.getName(); item.color=v.color; item.sizeLabel=v.size; item.imageUrl=v.product.getImageUrl();
            item.quantity=line.quantity(); item.unitPrice=v.product.getPrice(); item.lineTotal=v.product.getPrice().multiply(BigDecimal.valueOf(line.quantity()));
            order.items.add(item); v.stockQuantity-=line.quantity();
        }
        orders.saveAndFlush(order);
        for(StoreOrderItem item:order.items) {
            InventoryMovement movement=new InventoryMovement(); movement.variant=item.variant; movement.order=order;
            movement.delta=-item.quantity; movement.reason="ORDER_PLACED";
            movement.operationKey="ORDER-"+order.id+"-VARIANT-"+item.variant.getId(); movement.occurredAt=clock.instant();
            movements.save(movement);
        }
        if(coupon!=null) {
            coupon.usedCount++;
            CouponRedemption redemption=new CouponRedemption(); redemption.coupon=coupon; redemption.order=order; redemption.user=user;
            redemptions.save(redemption);
        }
        outbox.enqueue(user.normalizedEmail,"Xác nhận đơn "+order.orderCode,"Đơn hàng "+order.orderCode+" đã được tạo. Tổng tiền: "+order.totalAmount.toPlainString()+" VND. Thanh toán COD khi nhận hàng.");
        return new Placement(StoreMapper.order(order),true);
    }
    public List<OrderResponse> list(long userId) { return orders.findByUserIdOrderByIdDesc(userId).stream().map(StoreMapper::order).toList(); }
    public OrderResponse get(long userId,long id) {
        return StoreMapper.order(orders.findByIdAndUserId(id,userId).orElseThrow(() -> new BusinessException(404,"ORDER_NOT_FOUND","Không tìm thấy đơn hàng")));
    }
}
