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
                .amount(new BigDecimal("1850000.0000"))
                .currency("VND")
                .method(PaymentMethod.COD)
                .status(PaymentStatus.PENDING)
                .reference("COD-ORD-20261021-001")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("T03: Khởi tạo thanh toán COD với trạng thái ban đầu là PENDING (chưa thu tiền)")
    void createPayment_COD_StatusPending() {
        CreatePaymentRequest request = CreatePaymentRequest.builder()
                .orderId(100L)
                .amount(new BigDecimal("1850000.0000"))
                .method(PaymentMethod.COD)
                .build();

        when(paymentRepository.findByOrderId(100L)).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> {
            Payment p = i.getArgument(0);
            p.setId(1L);
            return p;
        });

        PaymentResponse response = paymentService.createPayment(request);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(response.getMethod()).isEqualTo(PaymentMethod.COD);
        assertThat(response.getAmount()).isEqualByComparingTo("1850000.0000");
    }

    @Test
    @DisplayName("T03: Xác nhận thu tiền COD thành công chuyển trạng thái sang COMPLETED")
    void confirmPayment_Success() {
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(sampleCodPayment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));

        ConfirmPaymentRequest request = ConfirmPaymentRequest.builder()
                .reference("CASH-COLLECTED-100")
                .confirmedBy(1L)
                .build();

        PaymentResponse response = paymentService.confirmPayment(1L, request);

        assertThat(response.getStatus()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(sampleCodPayment.getConfirmedAt()).isNotNull();
        assertThat(sampleCodPayment.getConfirmedBy()).isEqualTo(1L);
        assertThat(sampleCodPayment.getReference()).isEqualTo("CASH-COLLECTED-100");
    }

    @Test
    @DisplayName("T03: Không thể xác nhận thanh toán khi giao dịch đã bị hủy")
    void confirmPayment_ThrowsInvalidState_WhenCancelled() {
        sampleCodPayment.setStatus(PaymentStatus.CANCELLED);
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(sampleCodPayment));

        ConfirmPaymentRequest request = ConfirmPaymentRequest.builder()
                .reference("REF-123")
                .build();

        assertThatThrownBy(() -> paymentService.confirmPayment(1L, request))
                .isInstanceOf(InvalidPaymentStateException.class)
                .hasMessageContaining("Không thể xác nhận thanh toán");
    }

    @Test
    @DisplayName("T04: Sinh thông tin mã QR VietQR chứa đúng cú pháp chuẩn ngân hàng")
    void generateQrPaymentInfo_Success() {
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(sampleCodPayment));

        QrPaymentInfoResponse qrInfo = paymentService.generateQrPaymentInfo(1L);

        assertThat(qrInfo).isNotNull();
        assertThat(qrInfo.getBankBin()).isEqualTo("970422");
        assertThat(qrInfo.getAccountNumber()).isEqualTo("0388686868");
        assertThat(qrInfo.getTransferContent()).contains("COD-ORD-20261021-001");
        assertThat(qrInfo.getQrImageUrl()).contains("https://img.vietqr.io/image/970422-0388686868");
    }

    @Test
    @DisplayName("T05: Yêu cầu hoàn tiền chuyển trạng thái payment sang REFUND_PENDING và tạo bản ghi Refund")
    void requestRefund_Success() {
        sampleCodPayment.setStatus(PaymentStatus.COMPLETED);
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(sampleCodPayment));
        when(refundRepository.save(any(Refund.class))).thenAnswer(i -> {
            Refund r = i.getArgument(0);
            r.setId(10L);
            return r;
        });

        CreateRefundRequest request = CreateRefundRequest.builder()
                .paymentId(1L)
                .operationKey("REFUND-OP-100")
                .amount(new BigDecimal("1850000.0000"))
                .reason("Khách đổi ý hủy đơn trước khi giao")
                .build();

        RefundResponse response = paymentService.requestRefund(request, 1L);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(RefundStatus.PENDING);
        assertThat(response.getAmount()).isEqualByComparingTo("1850000.0000");
        assertThat(sampleCodPayment.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        verify(paymentRepository, times(1)).save(sampleCodPayment);
        verify(refundRepository, times(1)).save(any(Refund.class));
    }
}
