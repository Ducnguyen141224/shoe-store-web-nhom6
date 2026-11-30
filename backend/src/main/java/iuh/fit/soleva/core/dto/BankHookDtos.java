package iuh.fit.soleva.core.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

public final class BankHookDtos {
    private BankHookDtos() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BankTransactionSignal(
            Long id,
            String gateway,
            @JsonAlias("transaction_date") String transactionDate,
            @JsonAlias("account_number") String accountNumber,
            @JsonAlias("order_code") String code,
            String content,
            @JsonAlias("transfer_type") String transferType,
            @JsonAlias("raw_text") String description,
            @JsonAlias("transfer_amount") BigDecimal transferAmount,
            @JsonAlias("reference_code") String referenceCode,
            BigDecimal accumulated
    ) {
    }

    public record ReconcileResult(
            String status,
            String message,
            Long paymentId,
            Long orderId,
            String orderCode,
            String reference
    ) {
    }

    public record SyncSummary(
            int fetched,
            int paid,
            int lateReceipts,
            int duplicates,
            int unmatched,
            int rejected
    ) {
    }
}
