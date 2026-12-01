package iuh.fit.soleva.presentation.controller;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.service.BankHookSyncService;
import iuh.fit.soleva.core.service.PaymentService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1/payments")
public class PaymentController {
    private final PaymentService service;
    private final BankHookSyncService bankHookSync;

    public PaymentController(PaymentService service) {
        this(service, null);
    }

    @Autowired
    public PaymentController(PaymentService service, BankHookSyncService bankHookSync) {
        this.service = service;
        this.bankHookSync = bankHookSync;
    }

    @PostMapping("/sync-bankhook")
    public BankHookDtos.SyncSummary syncBankHook() {
        return bankHookSync == null ? new BankHookDtos.SyncSummary(0, 0, 0, 0, 0, 0) : bankHookSync.syncNow();
    }
    @GetMapping("/methods") public java.util.Map<String,Boolean> methods() { return java.util.Map.of("cod",true,"bankQr",service.qrConfigured()); }
    @PostMapping public PaymentResponse create(@Valid @RequestBody CreatePaymentRequest r) { return service.createPayment(r); }
    @GetMapping("/order/{id}") public PaymentResponse byOrder(@PathVariable Long id,@AuthenticationPrincipal AccountPrincipal user) {
        var result=service.getPaymentByOrderId(id); service.requireOwner(result.getId(),user.id(),java.util.List.of("ADMIN","STAFF").contains(user.roleCode())); return result;
    }
    @GetMapping("/{id}/qr-info") public QrPaymentInfoResponse qr(@PathVariable Long id,@AuthenticationPrincipal AccountPrincipal user) {
        service.requireOwner(id,user.id(),java.util.List.of("ADMIN","STAFF").contains(user.roleCode())); return service.generateQrPaymentInfo(id);
    }
    @GetMapping("/{id}/refunds") public List<RefundResponse> refunds(@PathVariable Long id,@AuthenticationPrincipal AccountPrincipal user) {
        service.requireOwner(id,user.id(),java.util.List.of("ADMIN","STAFF").contains(user.roleCode())); return service.refunds(id,!"STAFF".equals(user.roleCode()));
    }
    @PostMapping("/{id}/confirm") public PaymentResponse confirm(@PathVariable Long id,@Valid @RequestBody ConfirmPaymentRequest r,@AuthenticationPrincipal AccountPrincipal user) {
        r.setConfirmedBy(user.id()); return service.confirmPayment(id,r);
    }
    @PostMapping("/{id}/late-receipt") public PaymentResponse late(@PathVariable Long id,@Valid @RequestBody ConfirmPaymentRequest r,@AuthenticationPrincipal AccountPrincipal user) {
        r.setConfirmedBy(user.id()); return service.recordLateReceipt(id,r);
    }
    @PostMapping("/{id}/reject-claim") public PaymentResponse rejectClaim(@PathVariable Long id,@Valid @RequestBody PaymentClaimDtos.Reject r,@AuthenticationPrincipal AccountPrincipal user) {
        return service.rejectPaymentClaim(id,user.id(),r);
    }
    @PostMapping("/refund") public RefundResponse refund(@Valid @RequestBody CreateRefundRequest r,@AuthenticationPrincipal AccountPrincipal user) {
        return service.requestRefund(r,user.id());
    }
    @PatchMapping("/refund/{id}/bank-account") public RefundResponse updateRefundBank(@PathVariable long id,@Valid @RequestBody RefundBankAccountDtos.Input request,@AuthenticationPrincipal AccountPrincipal user) {
        return service.adminUpdateRefundBankAccount(id,user.id(),request);
    }
    @PostMapping("/refund/{id}/confirm") public RefundResponse confirmRefund(@PathVariable Long id,@RequestParam String reference,@RequestParam long version,@AuthenticationPrincipal AccountPrincipal user) {
        return service.confirmRefund(id,user.id(),reference,version);
    }
}
