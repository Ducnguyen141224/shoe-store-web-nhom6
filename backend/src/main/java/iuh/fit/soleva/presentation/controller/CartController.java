package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/cart")
public class CartController {
    private final CartService carts;
    private final CartSessionService sessions;
    public CartController(CartService carts,CartSessionService sessions) { this.carts=carts; this.sessions=sessions; }
    private Long id(AccountPrincipal user) { return user==null ? null : user.id(); }
    @GetMapping public CartResponse get(HttpSession session,@AuthenticationPrincipal AccountPrincipal user) { return carts.get(sessions.cart(session),id(user)); }
    @PutMapping("/items/{variantId}")
    public CartResponse put(HttpSession session,@AuthenticationPrincipal AccountPrincipal user,@PathVariable @Positive long variantId,
            @Valid @RequestBody QuantityRequest request) { return carts.put(sessions.cart(session),variantId,request,id(user)); }
    @DeleteMapping("/items/{variantId}")
    public CartResponse remove(HttpSession session,@AuthenticationPrincipal AccountPrincipal user,@PathVariable @Positive long variantId,
            @RequestParam @Min(0) long expectedCartVersion) { return carts.remove(sessions.cart(session),variantId,expectedCartVersion,id(user)); }
    @DeleteMapping public CartResponse clear(HttpSession session,@AuthenticationPrincipal AccountPrincipal user,
            @RequestParam @Min(0) long expectedCartVersion) { return carts.clear(sessions.cart(session),expectedCartVersion,id(user)); }
    @PutMapping("/coupon")
    public CartResponse coupon(HttpSession session,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody CouponSelection request) {
        return carts.coupon(sessions.cart(session),request,id(user));
    }
    @DeleteMapping("/coupon")
    public CartResponse removeCoupon(HttpSession session,@AuthenticationPrincipal AccountPrincipal user,@RequestParam @Min(0) long expectedCartVersion) {
        return carts.removeCoupon(sessions.cart(session),expectedCartVersion,id(user));
    }
}
