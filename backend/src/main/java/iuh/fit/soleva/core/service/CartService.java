package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.ProductVariant;
import iuh.fit.soleva.core.model.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

@Service @Transactional(readOnly=true)
public class CartService {
    private final PricingService pricing;
    private final CatalogService catalog;
    private final CouponService coupons;
    public CartService(PricingService pricing,CatalogService catalog,CouponService coupons) {
        this.pricing=pricing; this.catalog=catalog; this.coupons=coupons;
    }
    public CartResponse get(SessionCart cart,Long userId) { return pricing.price(cart,userId); }
    public CartResponse put(SessionCart cart,long id,QuantityRequest request,Long userId) {
        synchronized(cart) {
            version(cart,request.expectedCartVersion());
            ProductVariant v=catalog.requireVariant(id);
            if(!v.active || !v.product.isActive()) throw new BusinessException(422,"VARIANT_UNAVAILABLE","Biến thể đã ngừng bán");
            if(request.quantity()>v.stockQuantity) throw new BusinessException(422,"INSUFFICIENT_STOCK","Số lượng vượt quá tồn kho hiện tại");
            if(cart.getLineCount()>=100 && cart.getItems().stream().noneMatch(i -> i.variantId()==id))
                throw new BusinessException(422,"CART_LIMIT","Giỏ tối đa 100 biến thể");
            cart.putQuantity(id,request.quantity(),request.expectedCartVersion());
            return get(cart,userId);
        }
    }
    public CartResponse remove(SessionCart cart,long id,long expected,Long userId) {
        synchronized(cart) { cart.removeItem(id,expected); return get(cart,userId); }
    }
    public CartResponse clear(SessionCart cart,long expected,Long userId) {
        synchronized(cart) { cart.clear(expected); return get(cart,userId); }
    }
    public CartResponse coupon(SessionCart cart,CouponSelection request,Long userId) {
        synchronized(cart) {
            version(cart,request.expectedCartVersion());
            CartResponse current=get(cart,userId);
            if(current.items().isEmpty()) throw new BusinessException(422,"CART_EMPTY","Giỏ hàng đang trống");
            coupons.discount(coupons.find(request.code()),new BigDecimal(current.totals().subtotal()),userId);
            cart.selectCoupon(request.code(),request.expectedCartVersion());
            return get(cart,userId);
        }
    }
    public CartResponse removeCoupon(SessionCart cart,long expected,Long userId) {
        synchronized(cart) { cart.removeCoupon(expected); return get(cart,userId); }
    }
    public static void version(SessionCart cart,long expected) {
        if(expected!=cart.getVersion()) throw new CartVersionConflictException(expected,cart.getVersion());
    }
}
