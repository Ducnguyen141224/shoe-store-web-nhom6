package iuh.fit.soleva.core.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QrPaymentInfoResponse {

    private String orderCode;
    private BigDecimal amount;
    private String bankName;
    private String bankBin;
    private String accountNumber;
    private String accountHolder;
    private String transferContent;
    private String qrImageUrl;
    private String note;
}
