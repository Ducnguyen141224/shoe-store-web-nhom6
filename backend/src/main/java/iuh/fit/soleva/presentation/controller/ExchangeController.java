package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ExchangeDtos.*;
import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.service.ExchangeService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1") @RequiredArgsConstructor
public class ExchangeController {
    private final ExchangeService exchanges;
    @GetMapping("/me/exchanges/holdings")
    public java.util.List<Holding> holdings(@RequestParam long orderId,@AuthenticationPrincipal AccountPrincipal user) {
        return exchanges.holdings(orderId,user.id());
    }
    @GetMapping("/me/order-items/{id}/exchange-options")
    public Options options(@PathVariable long id,@RequestParam(required=false) Long sourceExchangeId,@AuthenticationPrincipal AccountPrincipal user) {
        return exchanges.options(id,user.id(),sourceExchangeId);
    }
    @GetMapping("/me/exchanges")
    public PageResponse<View> mine(@AuthenticationPrincipal AccountPrincipal user,@RequestParam(required=false) Long orderId,
            @RequestParam(defaultValue="") String status,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
        return exchanges.list(user.id(),false,orderId,status,page,size);
    }
    @PostMapping("/me/exchanges") @ResponseStatus(HttpStatus.CREATED)
    public View create(@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Create request) { return exchanges.create(user.id(),request); }
    @PostMapping("/me/exchanges/{id}/cancel")
    public View cancel(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Cancel request) { return exchanges.cancel(id,user.id(),request.version()); }
    @PostMapping("/me/exchanges/{id}/shipment")
    public View shipment(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Shipment request) { return exchanges.submitReturnShipment(id,user.id(),request); }
    @PostMapping("/me/exchanges/{id}/received")
    public View received(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Receipt request) {
        return exchanges.confirmReceipt(id,user.id(),request);
    }
    @GetMapping("/admin/exchanges")
    public PageResponse<View> list(@AuthenticationPrincipal AccountPrincipal user,@RequestParam(required=false) Long orderId,
            @RequestParam(defaultValue="") String status,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
        return exchanges.list(user.id(),true,orderId,status,page,size);
    }
    @PostMapping("/admin/exchanges/{id}/confirm-return")
    public View confirmReturn(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody ConfirmReturn request) {
        return exchanges.confirmReturnReceived(id,user.id(),request);
    }
    @PostMapping("/admin/exchanges/{id}/confirm-pickup")
    public View confirmPickup(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody OutboundManualAction request) {
        return exchanges.confirmOutboundPickup(id,user.id(),request);
    }
    @PostMapping("/admin/exchanges/{id}/confirm-delivered")
    public View confirmDelivered(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody OutboundManualAction request) {
        return exchanges.confirmOutboundDelivered(id,user.id(),request);
    }
    @PostMapping("/admin/exchanges/{id}/process")
    public View process(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,@Valid @RequestBody Decision request) { return exchanges.process(id,user.id(),request); }
}
