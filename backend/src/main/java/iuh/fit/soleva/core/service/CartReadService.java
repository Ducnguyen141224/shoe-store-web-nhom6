package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.model.CheckoutCart;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service @RequiredArgsConstructor
public class CartReadService {
    private final CheckoutDataRepository data;
    private final CheckoutPricingService pricing;
    public record Line(String variantId,String productId,String slug,String name,String sku,String color,String size,
        String storageKey,String mediaKind,Integer spriteIndex,int quantity,int stock,BigDecimal unitPrice,BigDecimal lineTotal,String availability) {}
    public record View(long version,List<Line> lines,int totalQuantity,String couponCode,BigDecimal subtotal,
        BigDecimal discountAmount,BigDecimal shippingFee,BigDecimal totalAmount,boolean checkoutAllowed,String problem) {}
    @Transactional(readOnly=true)
    public View view(CheckoutCart cart,Long user) {
        var lines=new ArrayList<Line>(); BigDecimal subtotal=BigDecimal.ZERO;
        for(var item:cart.lines) {
            var row=data.variant(item.variantId(),false);
            if(row==null) {
                lines.add(new Line(""+item.variantId(),null,null,"Mặt hàng không còn khả dụng",null,null,null,null,null,null,
                    item.quantity(),0,BigDecimal.ZERO,BigDecimal.ZERO,"UNAVAILABLE")); continue;
            }
            String availability="AVAILABLE";
            try { pricing.requireAvailable(row,item.quantity()); } catch(OrderConflictException e) { availability=e.getMessage(); }
            BigDecimal price=row.get("price") instanceof BigDecimal p?p:BigDecimal.ZERO, total=price.multiply(BigDecimal.valueOf(item.quantity())); subtotal=subtotal.add(total);
            lines.add(new Line(""+item.variantId(),row.get("product_id").toString(),(String)row.get("slug"),(String)row.get("name"),
                (String)row.get("sku"),(String)row.get("color_name"),(String)row.get("size_label"),(String)row.get("storage_key"),
                (String)row.get("media_kind"),row.get("sprite_index")==null?null:((Number)row.get("sprite_index")).intValue(),
                item.quantity(),((Number)row.get("stock_quantity")).intValue(),price,total,availability));
        }
        BigDecimal discount=BigDecimal.ZERO,shipping=BigDecimal.ZERO; String problem=null; boolean ready=false;
        if(!lines.isEmpty()) {
            try { var quote=pricing.calculate(cart,user,false); subtotal=quote.subtotal(); discount=quote.discountAmount(); shipping=quote.shippingFee(); ready=true; }
            catch(OrderConflictException e) { problem=e.getMessage(); }
        }
        return new View(cart.version,List.copyOf(lines),lines.stream().mapToInt(Line::quantity).sum(),cart.couponCode,subtotal,discount,shipping,
            subtotal.subtract(discount).add(shipping),ready,problem);
    }
}
