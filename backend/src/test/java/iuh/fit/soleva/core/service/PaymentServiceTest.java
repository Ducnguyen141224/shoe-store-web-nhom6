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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private RefundRepository refundRepository;

    @Spy
    private PaymentMapper paymentMapper;

    @InjectMocks
    private PaymentService paymentService;

    private Payment sampleCodPayment;

    @BeforeEach
    void setUp() {
        sampleCodPayment = Payment.builder()
                .id(1L)
                .orderId(100L)
                .orderCode("ORD-20261021-001")
                .amount(new BigDecimal("1850000.00"))
                .paymentMethod(PaymentMethod.COD)
                .paymentStatus(PaymentStatus.PENDING)
                .transactionReference("COD-ORD-20261021-001")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("T03: Khởi tạo thanh toán COD với trạng thái ban đầu là PENDING (chưa thu tiền)")
    void createPayment_COD_StatusPending() {
        CreatePaymentRequest request = CreatePaymentRequest.builder()
                .orderId(100L)
                .orderCode("ORD-20261021-001")
                .amount(new BigDecimal("1850000.00"))
                .paymentMethod(PaymentMethod.COD)
                .note("Giao giờ hành chính")
                .build();

        when(paymentRepository.findByOrderId(100L)).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            p.setId(1L);
            return p;
        });

        PaymentResponse response = paymentService.createPayment(request);

        assertThat(response).isNotNull();
        assertThat(response.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(response.getPaymentMethod()).isEqualTo(PaymentMethod.COD);
        assertThat(response.getAmount()).isEqualByComparingTo("1850000.00");
    }

    @Test
    @DisplayName("T03: Xác nhận thu tiền COD thành công chuyển trạng thái sang COMPLETED")
    void confirmPayment_Success() {
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(sampleCodPayment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        ConfirmPaymentRequest request = ConfirmPaymentRequest.builder()
                .transactionReference("CASH-COLLECTED-100")
                .note("Shipper đã thu đủ tiền mặt")
                .confirmedBy("SHIPPER_01")
                .build();

        PaymentResponse response = paymentService.confirmPayment(1L, request);

        assertThat(response.getPaymentStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(response.getPaidAt()).isNotNull();
        assertThat(response.getConfirmedBy()).isEqualTo("SHIPPER_01");
    }

    @Test
    @DisplayName("T03: Không thể xác nhận thanh toán nếu giao dịch đã bị hủy")
    void confirmPayment_ThrowsException_WhenCancelled() {
        sampleCodPayment.setPaymentStatus(PaymentStatus.CANCELLED);
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(sampleCodPayment));

        ConfirmPaymentRequest request = ConfirmPaymentRequest.builder().build();

        assertThatThrownBy(() -> paymentService.confirmPayment(1L, request))
                .isInstanceOf(InvalidPaymentStateException.class)
                .hasMessageContaining("Không thể xác nhận thanh toán");
    }

    @Test
    @DisplayName("T04: Sinh thông tin chuyển khoản VietQR đầy đủ và chính xác")
    void generateQrPaymentInfo_Success() {
        sampleCodPayment.setPaymentMethod(PaymentMethod.VIETQR_BANK_TRANSFER);
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(sampleCodPayment));

        QrPaymentInfoResponse qrInfo = paymentService.generateQrPaymentInfo(1L);

        assertThat(qrInfo).isNotNull();
        assertThat(qrInfo.getOrderCode()).isEqualTo("ORD-20261021-001");
        assertThat(qrInfo.getTransferContent()).isEqualTo("SOLEVA ORD-20261021-001");
        assertThat(qrInfo.getQrImageUrl()).contains("vietqr.io");
    }

    @Test
    @DisplayName("T05: Yêu cầu hoàn tiền đơn hàng đã trả tiền khi bị hủy")
    void requestRefund_Success() {
        sampleCodPayment.setPaymentStatus(PaymentStatus.COMPLETED);
        when(paymentRepository.findByOrderId(100L)).thenReturn(Optional.of(sampleCodPayment));
        when(refundRepository.save(any(Refund.class))).thenAnswer(i -> {
            Refund r = i.getArgument(0);
            r.setId(99L);
            return r;
        });

        CreateRefundRequest request = CreateRefundRequest.builder()
                .orderId(100L)
                .amount(new BigDecimal("1850000.00"))
                .reason("Khách đổi ý trước khi hàng xuất kho")
                .build();

        RefundResponse response = paymentService.requestRefund(request, "admin_user");

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(RefundStatus.PENDING);
        assertThat(sampleCodPayment.getPaymentStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
    }
}
