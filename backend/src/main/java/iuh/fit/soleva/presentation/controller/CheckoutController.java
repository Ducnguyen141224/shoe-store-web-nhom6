package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.model.CheckoutCart;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.UserIdPrincipal;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;
import static iuh.fit.soleva.core.service.CheckoutPricingService.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CheckoutController {
    private final OrderWorkflowService workflow;
    private final CheckoutPricingService pricing;
    private final AccountCartService carts;
    private final AfterSalesService afterSales;
    private final PaymentService payments;
    private record ReorderTicket(long orderId, long userId, long cartVersion, String fingerprint,
                                 String token, Instant expiresAt) implements java.io.Serializable {}
    @PostMapping("/orders")
    public OrderWorkflowService.OrderView create(@AuthenticationPrincipal UserIdPrincipal principal,
            @Valid @RequestBody CheckoutRequest request, @RequestHeader("Idempotency-Key") String key,
            HttpSession session) {
        return carts.access(session,principal.getUserId(),c -> {
            var result = workflow.create(principal.getUserId(), c, request, key);
            // Order creation and removing the purchased lines commit atomically.
            if (c.version == request.cartVersion()) {
                var purchased = new HashSet<Long>();
                for (var item : result.order().getItems()) purchased.add(Long.parseLong(item.getVariantId()));
                c.lines = c.lines.stream().filter(line -> !purchased.contains(line.variantId())).toList();
                c.couponCode = null;
                c.quote = null;
                c.version++;
            }
            return result;
        });
    }
    @GetMapping("/me/orders")
    public OrderWorkflowService.OrderPage list(@AuthenticationPrincipal UserIdPrincipal principal,
            @RequestParam(defaultValue="") String q, @RequestParam(defaultValue="") String status,
            @RequestParam(defaultValue="") String date,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return workflow.list(principal.getUserId(),false,q,status,date,page,size);
    }
    @PostMapping("/me/orders/{id}/cancel")
    public AfterSalesDtos.View cancel(@PathVariable long id, @AuthenticationPrincipal UserIdPrincipal principal,
                                                 @Valid @RequestBody OrderMutationRequest.Cancel request) {
        return afterSales.requestCancellation(id,principal.getUserId(),request.reason(),request.version());
    }
    @PostMapping("/me/orders/{id}/refresh-qr")
    public PaymentResponse refreshQr(@PathVariable long id, @AuthenticationPrincipal UserIdPrincipal principal) {
        return payments.refreshQrSession(id, principal.getUserId());
    }
    @PostMapping("/me/orders/{id}/payment-claim")
    public PaymentResponse paymentClaim(@PathVariable long id, @AuthenticationPrincipal UserIdPrincipal principal,
                                        @Valid @RequestBody PaymentClaimDtos.Submit request) {
        return payments.submitPaymentClaim(id, principal.getUserId(), request);
    }
    @PostMapping("/me/orders/{id}/switch-to-cod")
    public OrderWorkflowService.OrderView switchToCod(@PathVariable long id, @AuthenticationPrincipal UserIdPrincipal principal,
                                                      @Valid @RequestBody PaymentClaimDtos.SwitchCod request) {
        return workflow.switchQrOrderToCod(id, principal.getUserId(), request.version());
    }
    @PatchMapping("/me/orders/{id}/shipping-info")
    public OrderWorkflowService.OrderView updateShippingInfo(@PathVariable long id, @AuthenticationPrincipal UserIdPrincipal principal,
                                                             @Valid @RequestBody OrderMutationRequest.ShippingInfo request) {
        return workflow.updateCustomerShippingInfo(id, principal.getUserId(), request);
    }
    @PostMapping("/me/orders/{id}/reorder-preview")
    public Map<String,Object> preview(@PathVariable long id, @AuthenticationPrincipal UserIdPrincipal principal, HttpSession session) {
        return carts.access(session,principal.getUserId(),c -> {
            long uid = principal.getUserId();
            var lines = workflow.reorderPreview(id,uid);
            var ticket = new ReorderTicket(id,uid,c.version,hash(pricing.encode(lines)),
                    UUID.randomUUID().toString(),Instant.now().plusSeconds(300));
            session.setAttribute("soleva.reorder",ticket);
            return Map.of("lines",lines,"previewToken",ticket.token(),"cartVersion",ticket.cartVersion());
        });
    }
    @PostMapping("/me/orders/{id}/reorder")
    public OrderSessionController.CartResponse reorder(@PathVariable long id,
            @AuthenticationPrincipal UserIdPrincipal principal, @Valid @RequestBody OrderMutationRequest.Reorder request,
            HttpSession session) {
        return carts.access(session,principal.getUserId(),c -> {
            long uid = principal.getUserId();
            var ticket = (ReorderTicket)session.getAttribute("soleva.reorder");
            if (ticket == null || ticket.orderId()!=id || ticket.userId()!=uid
                    || !ticket.token().equals(request.previewToken()) || !ticket.expiresAt().isAfter(Instant.now())
                    || ticket.cartVersion()!=c.version || request.cartVersion()!=c.version)
                throw conflict("REORDER_CHANGED","Hãy xem lại báo giá mua lại.");
            var lines = workflow.reorderPreview(id,uid);
            if (!ticket.fingerprint().equals(hash(pricing.encode(lines))))
                throw conflict("REORDER_CHANGED","Giá hoặc tồn đã đổi. Hãy xem lại.");
            var merged = new TreeMap<Long,Integer>();
            c.lines.forEach(line -> merged.put(line.variantId(),line.quantity()));
            for (var line : lines) {
                if (!Boolean.TRUE.equals(line.get("available")))
                    throw conflict("REORDER_UNAVAILABLE","Có mặt hàng không khả dụng. Chưa thêm vào giỏ.");
                merged.merge(Long.parseLong((String)line.get("variantId")), (Integer)line.get("quantity"), Integer::sum);
            }
            if (merged.size()>100) throw conflict("CART_LIMIT","Giỏ tối đa 100 biến thể.");
            var candidate = new CheckoutCart();
            candidate.lines = merged.entrySet().stream().map(e -> new CheckoutCart.Line(e.getKey(),e.getValue())).toList();
            candidate.couponCode = c.couponCode;
            pricing.calculate(candidate,uid,false);
            c.lines = candidate.lines; c.version++; c.quote=null;
            session.removeAttribute("soleva.reorder");
            return new OrderSessionController.CartResponse(c.version,c.lines,c.couponCode);
        });
    }
}
