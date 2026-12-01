package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.model.*;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.UserIdPrincipal;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import static iuh.fit.soleva.core.service.CheckoutPricingService.conflict;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class OrderSessionController {
    private final CheckoutPricingService pricing;
    private final CheckoutDataRepository data;
    private final CartReadService cartRead;
    private final AccountCartService carts;
    public record Line(@Positive long variantId, @Min(1) @Max(999) int quantity) {}
    public record CartRequest(@PositiveOrZero long version, @NotNull @Size(max=100) List<@Valid Line> lines,
                              @Size(max=60) String couponCode) {}
    public record CartResponse(long version, List<CheckoutCart.Line> lines, String couponCode) {}

    public static CheckoutCart cart(HttpSession session) {
        var value = (CheckoutCart)session.getAttribute("soleva.checkout.cart");
        if (value == null) {
            value = new CheckoutCart();
            session.setAttribute("soleva.checkout.cart", value);
        }
        return value;
    }
    @GetMapping("/checkout/csrf")
    public Map<String,String> csrf(CsrfToken token) {
        return Map.of("token",token.getToken(),"headerName",token.getHeaderName());
    }
    @GetMapping("/checkout/me")
    public Map<String,Object> me(@AuthenticationPrincipal UserIdPrincipal principal,
                                org.springframework.security.core.Authentication auth) {
        if (principal == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED);
        return Map.of("id",principal.getUserId().toString(),"email",principal.getName(),
                "admin",auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }
    @GetMapping("/checkout/variants/{productId}")
    public List<Map<String,Object>> variants(@PathVariable long productId) {
        return data.variants(productId).stream().map(row -> {
            row.put("stock_quantity", pricing.purchasableStock(row, false));
            row.put("id",row.get("id").toString());
            row.put("price",pricing.unitPrice(row).toPlainString());
            return row;
        }).toList();
    }
    @GetMapping("/cart")
    public CartResponse getCart(HttpSession session, @AuthenticationPrincipal UserIdPrincipal user) {
        return carts.access(session, user == null ? null : user.getUserId(), c -> {
            return new CartResponse(c.version,c.lines,c.couponCode);
        });
    }
    @GetMapping("/cart/detail")
    public CartReadService.View cartDetail(HttpSession session, @AuthenticationPrincipal UserIdPrincipal user,
                                          @RequestParam(required = false) String cartId,
                                          @RequestParam(required = false) List<Long> variantIds) {
        Long userId = user == null ? null : user.getUserId();
        return carts.access(session, userId, cart -> cartRead.view(CheckoutPricingService.select(cart, cartId, variantIds), userId));
    }
    @PutMapping("/cart")
    public CartResponse replace(@Valid @RequestBody CartRequest request, HttpSession session,
                                @AuthenticationPrincipal UserIdPrincipal user) {
        return carts.access(session, user==null?null:user.getUserId(), c -> replaceCart(request,c));
    }
    public CartResponse replaceCart(CartRequest request, CheckoutCart c) {
            if (c.version != request.version()) throw conflict("STALE_CART","Giỏ đã thay đổi ở tab khác. Hãy tải lại.");
            if (request.lines().stream().map(Line::variantId).distinct().count() != request.lines().size())
                throw conflict("DUPLICATE_VARIANT","Mỗi biến thể chỉ được có một dòng.");
            for (var line : request.lines()) {
                var old=c.lines.stream().filter(l->l.variantId()==line.variantId()).findFirst();
                // A merged cart may exceed the per-line limit; let the customer fix its lines one at a time.
                if(line.quantity()<1 || line.quantity()>999 && (old.isEmpty() || line.quantity()!=old.get().quantity()))
                    throw conflict("INVALID_QUANTITY","Số lượng phải từ 1 đến 999.");
                if(old.isEmpty() || line.quantity()>old.get().quantity()) pricing.requirePurchasable(data.variant(line.variantId(),false),line.quantity(),false);
            }
            c.lines = request.lines().stream().map(line -> new CheckoutCart.Line(line.variantId(),line.quantity())).toList();
            c.couponCode = request.couponCode() == null || request.couponCode().isBlank() ? null : request.couponCode().trim().toUpperCase(Locale.ROOT);
            c.version++;
            c.quote = null;
            return new CartResponse(c.version,c.lines,c.couponCode);
    }
    @GetMapping("/checkout/quote")
    public CheckoutQuote quote(HttpSession session, @AuthenticationPrincipal UserIdPrincipal principal,
                               @RequestParam(required = false) String cartId,
                               @RequestParam(required = false) List<Long> variantIds) {
        return carts.access(session,principal.getUserId(),c -> {
            c.quote = pricing.calculate(CheckoutPricingService.select(c, cartId, variantIds),principal.getUserId(),false);
            return c.quote;
        });
    }
}
