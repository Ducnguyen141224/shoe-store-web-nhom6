package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.entity.OrderItem;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.User;
import iuh.fit.soleva.core.repository.OrderItemRepository;
import iuh.fit.soleva.core.repository.OrderRepository;
import iuh.fit.soleva.core.repository.PaymentRepository;
import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.presentation.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExportServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ExportService exportService;

    @Test
    @DisplayName("T07: Khử triệt để lỗi CSV Formula Injection (CWE-1236)")
    void shouldSanitizeDangerousFormulaCharacters() {
        assertThat(ExportService.sanitizeForCsv("=1+1")).isEqualTo("'=1+1");
        assertThat(ExportService.sanitizeForCsv("+cmd|' /C calc'!A0")).isEqualTo("'+cmd|' /C calc'!A0");
        assertThat(ExportService.sanitizeForCsv("-50000")).isEqualTo("'-50000");
        assertThat(ExportService.sanitizeForCsv("@SUM(A1:A10)")).isEqualTo("'@SUM(A1:A10)");
        assertThat(ExportService.sanitizeForCsv("\tmalicious")).isEqualTo("'\tmalicious");
        assertThat(ExportService.sanitizeForCsv("\rmalicious")).isEqualTo("'\rmalicious");

        // Chuỗi thông thường không bị đổi
        assertThat(ExportService.sanitizeForCsv("Nguyễn Văn A")).isEqualTo("Nguyễn Văn A");
        assertThat(ExportService.sanitizeForCsv("ORD-20261021-001")).isEqualTo("ORD-20261021-001");
        assertThat(ExportService.sanitizeForCsv(null)).isEqualTo("");
    }

    @Test
    @DisplayName("T07: Xuất CSV đơn hàng có UTF-8 BOM, tiêu đề tiếng Việt và áp dụng khử injection")
    void shouldExportOrdersCsvWithUtf8BomAndSanitization() throws IOException {
        // Given
        Order order = Order.builder()
                .id(1L)
                .orderCode("=HYPERLINK(\"http://evil.com\")")
                .recipientName("+84912345678")
                .recipientPhone("0912345678")
                .shippingAddress("12 Nguyen Van Bao, Go Vap")
                .subtotal(new BigDecimal("1000000"))
                .discountAmount(BigDecimal.ZERO)
                .shippingFee(new BigDecimal("30000"))
                .totalAmount(new BigDecimal("1030000"))
                .paymentMethod("COD")
                .status("COMPLETED")
                .orderedAt(LocalDateTime.of(2026, 10, 21, 10, 0))
                .build();

        when(orderRepository.findAll()).thenReturn(List.of(order));

        // When
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        exportService.exportOrdersCsv(out, null);
        byte[] bytes = out.toByteArray();

        // Then
        // Kiểm tra UTF-8 BOM 3 byte: 0xEF, 0xBB, 0xBF
        assertThat(bytes.length).isGreaterThan(3);
        assertThat(bytes[0]).isEqualTo((byte) 0xEF);
        assertThat(bytes[1]).isEqualTo((byte) 0xBB);
        assertThat(bytes[2]).isEqualTo((byte) 0xBF);

        String csvContent = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        assertThat(csvContent).contains("Mã đơn hàng", "Ngày đặt", "Khách hàng", "Tổng tiền (VND)");
        // Đã được prepend dấu '
        assertThat(csvContent).contains("'=HYPERLINK");
        assertThat(csvContent).contains("'+84912345678");
        assertThat(csvContent).contains("1030000");
    }

    @Test
    @DisplayName("T07: Xuất CSV đơn hàng lọc chính xác theo trạng thái status")
    void shouldFilterOrdersByStatusWhenProvided() throws IOException {
        when(orderRepository.findByStatus("CONFIRMED")).thenReturn(List.of());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        exportService.exportOrdersCsv(out, "CONFIRMED");

        verify(orderRepository).findByStatus("CONFIRMED");
    }

    @Test
    @DisplayName("T07: Xuất CSV khách hàng có UTF-8 BOM và header tiếng Việt")
    void shouldExportCustomersCsvWithBom() throws IOException {
        User user = User.builder()
                .id(1L)
                .fullName("Trần Thị B")
                .email("tranthib@example.com")
                .phone("0988777666")
                .address("Hồ Chí Minh")
                .customerGroup("VIP")
                .status("ACTIVE")
                .createdAt(LocalDateTime.of(2026, 1, 15, 8, 30))
                .build();

        when(userRepository.findAll()).thenReturn(List.of(user));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        exportService.exportCustomersCsv(out);
        byte[] bytes = out.toByteArray();

        assertThat(bytes[0]).isEqualTo((byte) 0xEF);
        assertThat(bytes[1]).isEqualTo((byte) 0xBB);
        assertThat(bytes[2]).isEqualTo((byte) 0xBF);

        String csv = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        assertThat(csv).contains("Họ và tên", "Email", "Số điện thoại", "Nhóm khách");
        assertThat(csv).contains("Trần Thị B");
        assertThat(csv).contains("tranthib@example.com");
    }

    @Test
    @DisplayName("T07: Sinh file PDF phiếu đơn hàng chuẩn bằng Apache PDFBox")
    void shouldGenerateValidOrderPdfInvoice() throws IOException {
        Long orderId = 100L;
        Order order = Order.builder()
                .id(orderId)
                .orderCode("SOL-20261021-001")
                .recipientName("Nguyen Vu Thanh")
                .recipientPhone("0909123456")
                .shippingAddress("12 Nguyen Van Bao, P4, Go Vap, TP.HCM")
                .subtotal(new BigDecimal("1500000"))
                .discountAmount(new BigDecimal("100000"))
                .shippingFee(new BigDecimal("30000"))
                .totalAmount(new BigDecimal("1430000"))
                .paymentMethod("COD")
                .status("CONFIRMED")
                .orderedAt(LocalDateTime.of(2026, 10, 21, 9, 15))
                .build();

        OrderItem item = OrderItem.builder()
                .id(1L)
                .orderId(orderId)
                .variantId(10L)
                .productCodeSnapshot("PROD-001")
                .skuSnapshot("SOL-RUN-BLK-42")
                .productNameSnapshot("Giay The Thao Soleva Runner")
                .colorNameSnapshot("Den")
                .sizeLabelSnapshot("42")
                .unitPrice(new BigDecimal("750000"))
                .quantity(2)
                .lineTotal(new BigDecimal("1500000"))
                .build();

        Payment payment = Payment.builder()
                .id(1L)
                .orderId(orderId)
                .method(iuh.fit.soleva.core.entity.PaymentMethod.COD)
                .status(iuh.fit.soleva.core.entity.PaymentStatus.PENDING)
                .amount(new BigDecimal("1430000"))
                .build();

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrderId(orderId)).thenReturn(List.of(item));
        when(paymentRepository.findByOrderId(orderId)).thenReturn(Optional.of(payment));

        // When
        byte[] pdfBytes = exportService.generateOrderPdf(orderId);

        // Then
        assertThat(pdfBytes).isNotNull().isNotEmpty();
        // File PDF bắt đầu bằng ma thuật ký tự "%PDF"
        String pdfHeader = new String(pdfBytes, 0, 4, StandardCharsets.ISO_8859_1);
        assertThat(pdfHeader).isEqualTo("%PDF");
    }

    @Test
    @DisplayName("T07: Ném ResourceNotFoundException khi tạo PDF cho đơn hàng không tồn tại")
    void shouldThrowWhenGeneratingPdfForMissingOrder() {
        when(orderRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> exportService.generateOrderPdf(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Không tìm thấy đơn hàng: 999");
    }
}
