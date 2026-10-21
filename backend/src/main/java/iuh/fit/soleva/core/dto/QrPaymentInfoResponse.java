package iuh.fit.soleva.core.dto;

import lombok.*;

import java.math.BigDecimal;

/** Thông tin QR chuyển khoản VietQR sinh từ server cho khách xem và quét */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QrPaymentInfoResponse {

    private Long paymentId;
    private Long orderId;
    private String orderCode;
    private BigDecimal amount;
    @Builder.Default
    private String currency = "VND";
    private String bankName;
    private String bankBin;
    private String accountNumber;
    private String accountHolder;
    /** Nội dung chuyển khoản khuyến nghị: "SOLEVA <orderCode/orderId>" */
    private String transferContent;
    /** URL ảnh QR từ VietQR API */
    private String qrImageUrl;
    private String note;
}
