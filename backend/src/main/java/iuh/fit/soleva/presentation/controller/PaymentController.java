package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(@Valid @RequestBody CreatePaymentRequest request) {
        PaymentResponse response = paymentService.createPayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<PaymentResponse> getPaymentByOrderId(@PathVariable Long orderId) {
        return ResponseEntity.ok(paymentService.getPaymentByOrderId(orderId));
    }

    @GetMapping("/reference/{reference}")
    public ResponseEntity<PaymentResponse> getPaymentByReference(@PathVariable String reference) {
        return ResponseEntity.ok(paymentService.getPaymentByReference(reference));
    }

    @PostMapping("/{paymentId}/confirm")
    public ResponseEntity<PaymentResponse> confirmPayment(
            @PathVariable Long paymentId,
            @Valid @RequestBody ConfirmPaymentRequest request
    ) {
        return ResponseEntity.ok(paymentService.confirmPayment(paymentId, request));
    }

    @GetMapping("/{paymentId}/qr-info")
    public ResponseEntity<QrPaymentInfoResponse> getQrInfo(@PathVariable Long paymentId) {
        return ResponseEntity.ok(paymentService.generateQrPaymentInfo(paymentId));
    }

    @PostMapping("/refund")
    public ResponseEntity<RefundResponse> requestRefund(
            @Valid @RequestBody CreateRefundRequest request,
            @RequestHeader(value = "X-Operator-Id", required = false) Long operatorId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.requestRefund(request, operatorId));
    }

    @PostMapping("/refund/{refundId}/confirm")
    public ResponseEntity<RefundResponse> confirmRefund(
            @PathVariable Long refundId,
            @RequestParam(required = false) String reference,
            @RequestHeader(value = "X-Operator-Id", required = false) Long operatorId
    ) {
        return ResponseEntity.ok(paymentService.confirmRefund(refundId, operatorId, reference));
    }
}
