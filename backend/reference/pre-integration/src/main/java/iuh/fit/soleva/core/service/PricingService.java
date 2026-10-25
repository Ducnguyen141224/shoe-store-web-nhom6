package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.*;
import iuh.fit.soleva.core.repository.ProductVariantRepository;
import iuh.fit.soleva.infrastructure.mapper.StoreMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service @Transactional(readOnly=true)
public class PricingService {
    private final ProductVariantRepository variants;
    private final CouponService coupons;
    private final BigDecimal shippingFee;
    private final BigDecimal freeShippingThreshold;
    public PricingService(ProductVariantRepository variants,CouponService coupons,
            @Value("${soleva.shipping-fee}") BigDecimal shippingFee,
            @Value("${soleva.free-shipping-threshold}") BigDecimal freeShippingThreshold) {
        this.variants=variants; this.coupons=coupons; this.shippingFee=shippingFee; this.freeShippingThreshold=freeShippingThreshold;
    }
    public CartResponse price(SessionCart cart,Long userId) {
        synchronized(cart) {
            List<CartLine> lines=new ArrayList<>();
            BigDecimal subtotal=BigDecimal.ZERO;
            for(SessionCartItem item:cart.getItems()) {
                ProductVariant v=variants.findById(item.variantId()).orElse(null);
                if(v==null) {
                    lines.add(new CartLine(Long.toString(item.variantId()),null,"Biến thể không còn tồn tại",null,null,null,null,
                            item.quantity(),0,"0","0","DELETED"));
                    continue;
                }
                BigDecimal lineTotal=v.product.getPrice().multiply(BigDecimal.valueOf(item.quantity()));
                subtotal=subtotal.add(lineTotal);
                String state=!v.active || !v.product.isActive() ? "INACTIVE" : v.stockQuantity<item.quantity() ? "INSUFFICIENT_STOCK" : "AVAILABLE";
                lines.add(new CartLine(v.id.toString(),v.product.getId().toString(),v.product.getName(),v.sku,v.color,v.size,v.product.getImageUrl(),
                        item.quantity(),v.stockQuantity,StoreMapper.money(v.product.getPrice()),StoreMapper.money(lineTotal),state));
            }
            String couponError=null;
            BigDecimal discount=BigDecimal.ZERO;
            if(cart.getCouponCode()!=null) {
                try { discount=coupons.discount(coupons.find(cart.getCouponCode()),subtotal,userId); }
                catch(BusinessException ex) { couponError=ex.getCode(); }
            }
            BigDecimal ship=lines.isEmpty() || subtotal.compareTo(freeShippingThreshold)>=0 ? BigDecimal.ZERO : shippingFee;
            return new CartResponse(cart.getVersion(),List.copyOf(lines),cart.getTotalQuantity(),cart.getCouponCode(),couponError,
                    new MoneyTotals(StoreMapper.money(subtotal),StoreMapper.money(discount),StoreMapper.money(ship),StoreMapper.money(subtotal.subtract(discount).add(ship)),"VND"),
                    !lines.isEmpty() && couponError==null && lines.stream().allMatch(l -> "AVAILABLE".equals(l.availability())));
        }
    }
}
