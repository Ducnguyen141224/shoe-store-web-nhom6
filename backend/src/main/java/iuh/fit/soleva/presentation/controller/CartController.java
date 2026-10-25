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
import static iuh.fit.soleva.presentation.controller.OrderSessionController.cart;
/** Per-line and coupon operations share the checkout session cart and its version. */
@RestController @RequestMapping("/api/v1/cart") @RequiredArgsConstructor
public class CartController {
 private final OrderSessionController sessions;
 private final CheckoutPricingService pricing;
 private OrderSessionController.CartResponse update(HttpSession session,long version,List<OrderSessionController.Line> lines,String coupon) {
   return sessions.replace(new OrderSessionController.CartRequest(version,lines,coupon),session);
 }
 private List<OrderSessionController.Line> lines(CheckoutCart c) { return c.lines.stream().map(l->new OrderSessionController.Line(l.variantId(),l.quantity())).toList(); }
 @PutMapping("/items/{id}") public OrderSessionController.CartResponse put(HttpSession session,@PathVariable long id,@Valid @RequestBody QuantityRequest request) {
   synchronized(session) { var c=cart(session); var lines=new ArrayList<>(lines(c)); lines.removeIf(l->l.variantId()==id); lines.add(new OrderSessionController.Line(id,request.quantity()));
     if(lines.size()>100) throw CheckoutPricingService.conflict("CART_LIMIT","Giỏ tối đa 100 biến thể.");
     return update(session,request.expectedCartVersion(),lines,c.couponCode); }
 }
 @DeleteMapping("/items/{id}") public OrderSessionController.CartResponse remove(HttpSession session,@PathVariable long id,@RequestParam long expectedCartVersion) {
   synchronized(session) { var c=cart(session); return update(session,expectedCartVersion,lines(c).stream().filter(l->l.variantId()!=id).toList(),c.couponCode); }
 }
 @DeleteMapping public OrderSessionController.CartResponse clear(HttpSession session,@RequestParam long expectedCartVersion) {
   synchronized(session) { return update(session,expectedCartVersion,List.of(),null); }
 }
 @PutMapping("/coupon") public OrderSessionController.CartResponse coupon(HttpSession session,@Valid @RequestBody CouponSelection request,@AuthenticationPrincipal UserIdPrincipal user) {
   synchronized(session) { var c=cart(session); var candidate=new CheckoutCart(); candidate.lines=c.lines; candidate.couponCode=request.code();
     pricing.calculate(candidate,user==null?null:user.getUserId(),false);
     return update(session,request.expectedCartVersion(),lines(c),request.code()); }
 }
 @DeleteMapping("/coupon") public OrderSessionController.CartResponse removeCoupon(HttpSession session,@RequestParam long expectedCartVersion) {
   synchronized(session) { var c=cart(session); return update(session,expectedCartVersion,lines(c),null); }
 }
}
