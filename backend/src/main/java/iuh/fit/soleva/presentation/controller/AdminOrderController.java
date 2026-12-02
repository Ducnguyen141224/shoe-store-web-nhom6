package iuh.fit.soleva.presentation.controller;
import iuh.fit.soleva.core.dto.OrderMutationRequest;
import iuh.fit.soleva.core.service.OrderWorkflowService;
import iuh.fit.soleva.infrastructure.security.UserIdPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {
    private final OrderWorkflowService workflow;
    @GetMapping
    public OrderWorkflowService.OrderPage list(@AuthenticationPrincipal UserIdPrincipal principal,
            @RequestParam(defaultValue="") String q, @RequestParam(defaultValue="") String status,
            @RequestParam(defaultValue="") String date, @RequestParam(defaultValue="") String claim,
            @RequestParam(required=false) Long customerId,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return workflow.list(principal.getUserId(),true,q,status,date,claim,customerId,page,size);
    }
    @GetMapping("/{id}")
    public OrderWorkflowService.OrderView detail(@PathVariable long id, @AuthenticationPrincipal UserIdPrincipal principal) {
        return workflow.detail(id,principal.getUserId(),true);
    }
    @PatchMapping("/{id}/items/{itemId}")
    public OrderWorkflowService.OrderView edit(@PathVariable long id, @PathVariable long itemId,
            @AuthenticationPrincipal UserIdPrincipal principal, @Valid @RequestBody OrderMutationRequest.Quantity request) {
        return workflow.edit(id,itemId,request.quantity(),request.version(),principal.getUserId());
    }
    @PostMapping("/{id}/transitions")
    public OrderWorkflowService.OrderView transition(@PathVariable long id,
            @AuthenticationPrincipal UserIdPrincipal principal, @Valid @RequestBody OrderMutationRequest.Transition request) {
        return workflow.transition(id,request.status(),request.reason(),request.shippingCarrier(),request.trackingCode(),request.version(),principal.getUserId());
    }
    @PatchMapping("/{id}/tracking")
    public OrderWorkflowService.OrderView updateTracking(@PathVariable long id,
            @AuthenticationPrincipal UserIdPrincipal principal, @Valid @RequestBody OrderMutationRequest.Tracking request) {
        return workflow.updateTracking(id,request.shippingCarrier(),request.trackingCode(),request.version(),principal.getUserId());
    }
    @PostMapping("/{id}/shipment")
    public OrderWorkflowService.OrderView createShipment(@PathVariable long id,
            @AuthenticationPrincipal UserIdPrincipal principal, @Valid @RequestBody OrderMutationRequest.CreateShipment request) {
        return workflow.createShipment(id,request.shippingCarrier(),request.trackingCode(),request.version(),principal.getUserId());
    }
    @PostMapping("/{id}/cancel")
    public OrderWorkflowService.OrderView cancel(@PathVariable long id, @AuthenticationPrincipal UserIdPrincipal principal,
            @Valid @RequestBody OrderMutationRequest.Cancel request) {
        boolean returned = !Boolean.FALSE.equals(request.returnedStockReceived());
        return workflow.cancel(id,principal.getUserId(),true,request.reason(),request.version(),returned);
    }
}
