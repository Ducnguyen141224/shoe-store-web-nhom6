package iuh.fit.soleva.presentation.controller;
import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.model.CheckoutCart;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.UserIdPrincipal;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;
/** Line and coupon operations share the account/Guest cart used by checkout. */
@RestController @RequestMapping("/api/v1/cart") @RequiredArgsConstructor
public class CartController {
 private final OrderSessionController sessions;
 private final CheckoutPricingService pricing;
 private final AccountCartService carts;

 private record CouponUpdate(OrderSessionController.CartResponse response, OrderConflictException rejection) {}

 private OrderSessionController.CartResponse update(CheckoutCart cart,long version,List<OrderSessionController.Line> lines,String coupon) {
   return sessions.replaceCart(new OrderSessionController.CartRequest(version,lines,coupon),cart);
 }
 private List<OrderSessionController.Line> lines(CheckoutCart c) { return c.lines.stream().map(l->new OrderSessionController.Line(l.variantId(),l.quantity())).toList(); }
    @PutMapping("/items/{id}")
    public OrderSessionController.CartResponse put(
            HttpSession session,
            @PathVariable long id,
            @Valid @RequestBody QuantityRequest request,
            @AuthenticationPrincipal UserIdPrincipal user) {
        return carts.access(session, user == null ? null : user.getUserId(), c -> {
            var lines = new ArrayList<>(lines(c));
            var updatedLine = new OrderSessionController.Line(id, request.quantity());
            for (int index = 0; index < lines.size(); index++) {
                if (lines.get(index).variantId() == id) {
                    lines.set(index, updatedLine);
                    return update(c, request.expectedCartVersion(), lines, c.couponCode);
                }
            }

            if (lines.size() >= 100)
                throw CheckoutPricingService.conflict("CART_LIMIT", "Giỏ tối đa 100 biến thể.");

            lines.add(updatedLine);
            return update(c, request.expectedCartVersion(), lines, c.couponCode);
        });
    }
 @DeleteMapping("/items/{id}") public OrderSessionController.CartResponse remove(HttpSession session,@PathVariable long id,@RequestParam long expectedCartVersion,@AuthenticationPrincipal UserIdPrincipal user) {
   return carts.access(session,user==null?null:user.getUserId(),c -> update(c,expectedCartVersion,lines(c).stream().filter(l->l.variantId()!=id).toList(),c.couponCode));
 }
 @DeleteMapping public OrderSessionController.CartResponse clear(HttpSession session,@RequestParam long expectedCartVersion,@AuthenticationPrincipal UserIdPrincipal user) {
   return carts.access(session,user==null?null:user.getUserId(),c -> update(c,expectedCartVersion,List.of(),null));
 }
 @PutMapping("/coupon") public OrderSessionController.CartResponse coupon(HttpSession session, @Valid @RequestBody CouponSelection request,
         @AuthenticationPrincipal UserIdPrincipal user, @RequestParam(required = false) String cartId,
         @RequestParam(required = false) List<Long> variantIds) {
   Long userId = user == null ? null : user.getUserId();
   var result = carts.access(session, userId, cart -> {
     var candidate = new CheckoutCart();
     candidate.lines = CheckoutPricingService.select(cart, cartId, variantIds).lines;
     candidate.couponCode = request.code();
     try {
       pricing.calculate(candidate, userId, false);
     } catch (OrderConflictException error) {
       if (!error.getCode().startsWith("COUPON_")) throw error;
       if (cart.couponCode != null)
         update(cart, request.expectedCartVersion(), lines(cart), null);
       return new CouponUpdate(null, error);
     }
     return new CouponUpdate(update(cart, request.expectedCartVersion(), lines(cart), request.code()), null);
   });
   // Report the rejected code after the removal has been saved.
   if (result.rejection() != null) throw result.rejection();
   return result.response();
 }
 @DeleteMapping("/coupon") public OrderSessionController.CartResponse removeCoupon(HttpSession session,@RequestParam long expectedCartVersion,@AuthenticationPrincipal UserIdPrincipal user) {
   return carts.access(session,user==null?null:user.getUserId(),c -> update(c,expectedCartVersion,lines(c),null));
 }
}
