package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.entity.PaymentStatus;
import iuh.fit.soleva.core.entity.Refund;
import iuh.fit.soleva.core.entity.RefundStatus;
import iuh.fit.soleva.core.repository.PaymentRepository;
import iuh.fit.soleva.core.repository.RefundRepository;
import iuh.fit.soleva.infrastructure.mapper.PaymentMapper;
import iuh.fit.soleva.presentation.exception.InvalidPaymentStateException;
import iuh.fit.soleva.presentation.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final PaymentMapper paymentMapper;

    @Value("${soleva.payment.vietqr.bank-bin:970422}")
    private String bankBin = "970422";

    @Value("${soleva.payment.vietqr.bank-name:MBBank}")
    private String bankName = "MBBank";

    @Value("${soleva.payment.vietqr.account-number:0388686868}")
    private String accountNumber = "0388686868";

    @Value("${soleva.payment.vietqr.account-holder:CONG TY CO PHAN SOLEVA}")
    private String accountHolder = "CONG TY CO PHAN SOLEVA";

    /**
     * Khởi tạo giao dịch thanh toán khi khách đặt hàng thành công (T03).
     * Tách biệt payment.method và payment.status khỏi orders.status.
     */
    @Transactional
    public PaymentResponse createPayment(CreatePaymentRequest request) {
        // Kiểm tra idempotency: nếu đơn hàng đã có bản ghi payment thì trả về bản ghi hiện tại
        Payment existing = paymentRepository.findByOrderId(request.getOrderId()).orElse(null);
        if (existing != null) {
            log.info("Đơn hàng [{}] đã có bản ghi thanh toán [ID: {}]. Trả về bản ghi hiện tại.",
                    request.getOrderId(), existing.getId());
            return paymentMapper.toPaymentResponse(existing);
        }

        String orderDisplay = request.getOrderCode() != null ? request.getOrderCode() : "ORD-" + request.getOrderId();
        String initialRef = request.getReference();
        if (initialRef == null || initialRef.isBlank()) {
            if (request.getMethod() == PaymentMethod.COD) {
                initialRef = "COD-" + orderDisplay;
            } else {
                initialRef = "QR-" + orderDisplay;
            }
        }

        Payment payment = Payment.builder()
                .orderId(request.getOrderId())
                .amount(request.getAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "VND")
                .method(request.getMethod())
                .status(PaymentStatus.PENDING) // COD chưa thu tiền, QR chưa đối soát
                .reference(initialRef)
                .dueAt(request.getDueAt() != null ? request.getDueAt() : LocalDateTime.now().plusHours(24))
                .build();

        Payment saved = paymentRepository.save(payment);
        log.info("Khởi tạo thanh toán thành công: Đơn [{}], Số tiền [{}], Phương thức [{}]",
                request.getOrderId(), request.getAmount(), request.getMethod());
        return paymentMapper.toPaymentResponse(saved);
    }

    /**
     * Xác nhận thu tiền (T03 - COD hoặc T04 - VietQR).
     * Chỉ nhân viên vận chuyển (COD) hoặc Admin xác nhận đối soát. Khách bấm đã chuyển không tự PAID.
     */
    @Transactional
    public PaymentResponse confirmPayment(Long paymentId, ConfirmPaymentRequest request) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán với ID: " + paymentId));

        if (payment.getStatus() == PaymentStatus.COMPLETED) {
            log.warn("Giao dịch thanh toán [{}] đã ở trạng thái COMPLETED trước đó.", paymentId);
            return paymentMapper.toPaymentResponse(payment);
        }

        if (payment.getStatus() == PaymentStatus.CANCELLED || payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new InvalidPaymentStateException("Không thể xác nhận thanh toán cho giao dịch đã hủy hoặc đã hoàn tiền.");
        }

        payment.setStatus(PaymentStatus.COMPLETED);
        payment.setConfirmedAt(LocalDateTime.now());
        if (request.getReference() != null && !request.getReference().isBlank()) {
            payment.setReference(request.getReference());
        }
        if (request.getConfirmedBy() != null) {
            payment.setConfirmedBy(request.getConfirmedBy());
        }

        Payment saved = paymentRepository.save(payment);
        log.info("Xác nhận thanh toán thành công cho đơn [{}], người duyệt ID: [{}]",
                payment.getOrderId(), payment.getConfirmedBy());
        return paymentMapper.toPaymentResponse(saved);
    }

    @Transactional
    public PaymentResponse markPaymentFailed(Long paymentId, String reason) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán: " + paymentId));

        payment.setStatus(PaymentStatus.FAILED);
        return paymentMapper.toPaymentResponse(paymentRepository.save(payment));
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByOrderId(Long orderId) {
        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Chưa có thông tin thanh toán cho đơn hàng: " + orderId));
        return paymentMapper.toPaymentResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByReference(String reference) {
        Payment payment = paymentRepository.findByReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Chưa có thông tin thanh toán cho mã tham chiếu: " + reference));
        return paymentMapper.toPaymentResponse(payment);
    }

    /**
     * Sinh thông tin mã QR chuyển khoản VietQR chuẩn (T04).
     */
    @Transactional(readOnly = true)
    public QrPaymentInfoResponse generateQrPaymentInfo(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán: " + paymentId));

        String orderDisplay = payment.getReference() != null ? payment.getReference() : "ORD-" + payment.getOrderId();
        String transferContent = "SOLEVA " + orderDisplay;
        long amountLong = payment.getAmount().longValue();

        String encodedContent = URLEncoder.encode(transferContent, StandardCharsets.UTF_8);
        String encodedHolder = URLEncoder.encode(accountHolder, StandardCharsets.UTF_8);
        String qrImageUrl = String.format(
                "https://img.vietqr.io/image/%s-%s-compact2.png?amount=%d&addInfo=%s&accountName=%s",
                bankBin, accountNumber, amountLong, encodedContent, encodedHolder
        );

        return QrPaymentInfoResponse.builder()
                .paymentId(payment.getId())
                .orderId(payment.getOrderId())
                .orderCode(orderDisplay)
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .bankName(bankName)
                .bankBin(bankBin)
                .accountNumber(accountNumber)
                .accountHolder(accountHolder)
                .transferContent(transferContent)
                .qrImageUrl(qrImageUrl)
                .note("Vui lòng giữ nguyên nội dung chuyển khoản để hệ thống đối soát chính xác.")
                .build();
    }

    /**
     * Yêu cầu hoàn tiền khi đơn hàng đã thanh toán bị hủy (T05).
     */
    @Transactional
    public RefundResponse requestRefund(CreateRefundRequest request, Long actorId) {
        Payment payment = paymentRepository.findById(request.getPaymentId())
                .orElseGet(() -> {
                    if (request.getOrderId() != null) {
                        return paymentRepository.findByOrderId(request.getOrderId())
                                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thanh toán của đơn hàng: " + request.getOrderId()));
                    }
                    throw new ResourceNotFoundException("Không tìm thấy thanh toán với ID: " + request.getPaymentId());
                });

        if (payment.getStatus() != PaymentStatus.COMPLETED) {
            throw new InvalidPaymentStateException("Chỉ đơn hàng đã thanh toán thành công mới được yêu cầu hoàn tiền.");
        }

        payment.setStatus(PaymentStatus.REFUND_PENDING);
        paymentRepository.save(payment);

        String opKey = request.getOperationKey();
        if (opKey == null || opKey.isBlank()) {
            opKey = "REFUND-P" + payment.getId() + "-" + System.currentTimeMillis();
        }

        Refund refund = Refund.builder()
                .paymentId(payment.getId())
                .operationKey(opKey)
                .amount(request.getAmount())
                .reason(request.getReason())
                .reference(request.getReference())
                .status(RefundStatus.PENDING)
                .confirmedBy(actorId != null ? actorId : request.getConfirmedBy())
                .build();

        Refund saved = refundRepository.save(refund);
        log.info("Tạo yêu cầu hoàn tiền đơn [{}], số tiền: [{}]", payment.getOrderId(), request.getAmount());
        return paymentMapper.toRefundResponse(saved);
    }

    /**
     * Xác nhận đã chuyển khoản hoàn tiền thành công (T05).
     */
    @Transactional
    public RefundResponse confirmRefund(Long refundId, Long confirmedBy, String reference) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi hoàn tiền: " + refundId));

        refund.setStatus(RefundStatus.COMPLETED);
        refund.setConfirmedAt(LocalDateTime.now());
        if (confirmedBy != null) {
            refund.setConfirmedBy(confirmedBy);
        }
        if (reference != null && !reference.isBlank()) {
            refund.setReference(reference);
        }
        Refund savedRefund = refundRepository.save(refund);

        Payment payment = paymentRepository.findById(refund.getPaymentId()).orElse(null);
        if (payment != null) {
            payment.setStatus(PaymentStatus.REFUNDED);
            paymentRepository.save(payment);
        }

        log.info("Hoàn tiền thành công cho payment [{}], hoàn tất bởi actor ID [{}]", refund.getPaymentId(), confirmedBy);
        return paymentMapper.toRefundResponse(savedRefund);
    }
}
