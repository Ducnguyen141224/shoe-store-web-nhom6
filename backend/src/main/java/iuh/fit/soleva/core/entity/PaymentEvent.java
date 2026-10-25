package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Sự kiện thanh toán (Webhook / Đối soát giao dịch) theo thiết kế ERD dbdiagram.io:
 * payment_events (id, payment_id, source, external_event_key, event_type, amount, reference, payload, processing_status, received_at, processed_at)
 */
@Entity
@Table(
        name = "payment_events",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_payment_events_source_key", columnNames = {"source", "external_event_key"})
        },
        indexes = {
                @Index(name = "idx_payment_events_payment", columnList = "payment_id"),
                @Index(name = "idx_payment_events_status", columnList = "processing_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** FK → payments.id */
    @Column(name = "payment_id", nullable = false)
    private Long paymentId;

    /** Nguồn sự kiện (MBBANK_VIETQR, MOMO, VNPAY, MANUAL_RECONCILIATION, etc.) */
    @Column(name = "source", nullable = false, length = 60)
    private String source;

    /** Mã định danh sự kiện từ đối tác, chống xử lý lặp webhook */
    @Column(name = "external_event_key", nullable = false, length = 140)
    private String externalEventKey;

    /** Loại sự kiện (PAYMENT_RECEIVED, PAYMENT_FAILED, REFUND_COMPLETED, etc.) */
    @Column(name = "event_type", nullable = false, length = 60)
    private String eventType;

    @Column(name = "amount", precision = 19, scale = 4)
    private BigDecimal amount;

    /** Mã tham chiếu giao dịch */
    @Column(name = "reference", length = 140)
    private String reference;

    /** Nội dung payload gốc dạng JSON */
    @Column(name = "payload", columnDefinition = "MEDIUMTEXT")
    private String payload;

    /** Trạng thái xử lý (PENDING, PROCESSED, IGNORED, FAILED) */
    @Column(name = "processing_status", nullable = false, length = 30)
    @Builder.Default
    private String processingStatus = "PENDING";

    @CreationTimestamp
    @Column(name = "received_at", nullable = false, updatable = false)
    private LocalDateTime receivedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;
}
