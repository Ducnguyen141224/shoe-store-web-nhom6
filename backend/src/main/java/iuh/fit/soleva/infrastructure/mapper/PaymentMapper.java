package iuh.fit.soleva.infrastructure.mapper;

import iuh.fit.soleva.core.dto.PaymentResponse;
import iuh.fit.soleva.core.dto.RefundResponse;
import iuh.fit.soleva.core.dto.RefundBankAccountDtos;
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
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .method(payment.getMethod())
                .status(payment.getStatus())
                .paymentRevision(payment.getPaymentRevision())
                .reference(payment.getReference())
                .dueAt(payment.getDueAt())
                .cancelAfterAt(payment.getCancelAfterAt())
                .claimStatus(payment.getClaimStatus())
                .claimReference(payment.getClaimReference())
                .claimNote(payment.getClaimNote())
                .claimStaffNote(payment.getClaimStaffNote())
                .claimedAt(payment.getClaimedAt())
                .confirmedBy(payment.getConfirmedBy())
                .confirmedAt(payment.getConfirmedAt())
                .createdAt(payment.getCreatedAt())
                .updatedAt(payment.getUpdatedAt())
                .version(payment.getVersion())
                .build();
    }

    public RefundResponse toRefundResponse(Refund refund) {
        if (refund == null) {
            return null;
        }
        return RefundResponse.builder()
                .id(refund.getId())
                .paymentId(refund.getPaymentId())
                .operationKey(refund.getOperationKey())
                .amount(refund.getAmount())
                .status(refund.getStatus())
                .reason(refund.getReason())
                .reference(refund.getReference())
                .bankAccount(refund.hasBankAccount() ? new RefundBankAccountDtos.View(refund.getBankName(),refund.getAccountNumber(),refund.getAccountHolder(),refund.getBankAccountUpdatedAt()) : null)
                .bankAccountProvided(refund.hasBankAccount())
                .version(refund.getVersion())
                .confirmedBy(refund.getConfirmedBy())
                .confirmedAt(refund.getConfirmedAt())
                .createdAt(refund.getCreatedAt())
                .build();
    }
}
