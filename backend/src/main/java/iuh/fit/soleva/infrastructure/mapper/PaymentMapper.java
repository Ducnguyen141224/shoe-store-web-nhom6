package iuh.fit.soleva.infrastructure.mapper;

import iuh.fit.soleva.core.dto.PaymentResponse;
import iuh.fit.soleva.core.dto.RefundResponse;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.Refund;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public PaymentResponse toPaymentResponse(Payment payment) {
        if (payment == null) {
            return null;
        }
        return PaymentResponse.builder()
                .id(payment.getId())
                .orderId(payment.getOrderId())
                .orderCode(payment.getOrderCode())
                .amount(payment.getAmount())
                .paymentMethod(payment.getPaymentMethod())
                .paymentStatus(payment.getPaymentStatus())
                .transactionReference(payment.getTransactionReference())
                .paidAt(payment.getPaidAt())
                .note(payment.getNote())
                .confirmedBy(payment.getConfirmedBy())
                .createdAt(payment.getCreatedAt())
                .updatedAt(payment.getUpdatedAt())
                .build();
    }

    public RefundResponse toRefundResponse(Refund refund) {
        if (refund == null) {
            return null;
        }
        return RefundResponse.builder()
                .id(refund.getId())
                .paymentId(refund.getPaymentId())
                .orderId(refund.getOrderId())
                .orderCode(refund.getOrderCode())
                .amount(refund.getAmount())
                .reason(refund.getReason())
                .proofImageUrl(refund.getProofImageUrl())
                .status(refund.getStatus())
                .processedBy(refund.getProcessedBy())
                .createdAt(refund.getCreatedAt())
                .completedAt(refund.getCompletedAt())
                .build();
    }
}
