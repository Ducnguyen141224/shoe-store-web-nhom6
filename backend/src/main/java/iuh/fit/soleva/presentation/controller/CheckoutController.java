package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.model.SessionCart;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1")
public class CheckoutController {
    private final CartSessionService sessions;
    private final QuoteService quotes;
    private final OrderService orders;
    public CheckoutController(CartSessionService sessions,QuoteService quotes,OrderService orders) { this.sessions=sessions; this.quotes=quotes; this.orders=orders; }
    @PostMapping("/checkout/quote")
    public QuoteResponse quote(HttpSession session,@AuthenticationPrincipal AccountPrincipal user) { return quotes.quote(sessions.cart(session),user.id()); }
    @PostMapping("/orders")
    public OrderResponse place(HttpSession session,@AuthenticationPrincipal AccountPrincipal user,
            @RequestHeader(value="Idempotency-Key",required=false) String key,@Valid @RequestBody OrderRequest request) {
        SessionCart cart=sessions.cart(session);
        synchronized(cart) {
            long version=cart.getVersion();
            // The transactional proxy commits before returning. Only then clear the cart.
            OrderService.Placement placed=orders.place(cart,user.id(),key,request);
            if(placed.created()) cart.clear(version);
            return placed.order();
        }
    }
    @GetMapping("/me/orders") public List<OrderResponse> list(@AuthenticationPrincipal AccountPrincipal user) { return orders.list(user.id()); }
    @GetMapping("/me/orders/{id}") public OrderResponse get(@AuthenticationPrincipal AccountPrincipal user,@PathVariable long id) { return orders.get(user.id(),id); }
}
