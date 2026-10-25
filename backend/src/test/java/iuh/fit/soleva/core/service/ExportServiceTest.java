package iuh.fit.soleva.core.service;
import static iuh.fit.soleva.IntegratedFixtures.*;

import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.entity.OrderItem;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.UserAccount;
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
    @Test void unicodeAndAllItemsSurviveMultiplePages() throws Exception {
        var order=orderFixture(v->{v.setId(55L);v.setOrderCode("PDF-UNICODE");v.setRecipientName("Nguyễn Văn Đức");v.setShippingAddress("Đường Nguyễn Văn Bảo, Thành phố Hồ Chí Minh");});
        var items=new java.util.ArrayList<OrderItem>();
        for(int i=1;i<=75;i++) {
            final int index=i;
            items.add(itemFixture(v->{v.setProductNameSnapshot("Giày thể thao số "+index);v.setSkuSnapshot("SKU-"+index);v.setColorNameSnapshot("Đỏ");v.setSizeLabelSnapshot("42");v.setQuantity(1);v.setUnitPrice(new BigDecimal("100000"));v.setLineTotal(new BigDecimal("100000"));}));
        }
        when(orderRepository.findById(55L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrderId(55L)).thenReturn(items);
        byte[] bytes=exportService.generateOrderPdf(55L);
        try(var pdf=org.apache.pdfbox.Loader.loadPDF(bytes)) {
            assertThat(pdf.getNumberOfPages()).isGreaterThan(2);
            String text=new org.apache.pdfbox.text.PDFTextStripper().getText(pdf);
            assertThat(text).contains("Nguyễn Văn Đức","Đường Nguyễn Văn Bảo","Giày thể thao số 75","TỔNG CỘNG");
        }
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target/pdf-check"));
        java.nio.file.Files.write(java.nio.file.Path.of("target/pdf-check/unicode-order.pdf"),bytes);
    }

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
        Order order = orderFixture(v -> { v.setId(1L); v.setOrderCode("=HYPERLINK(\"http://evil.com\")"); v.setRecipientName("+84912345678"); v.setRecipientPhone("0912345678"); v.setShippingAddress("12 Nguyen Van Bao, Go Vap"); v.setSubtotal(new BigDecimal("1000000")); v.setDiscountAmount(BigDecimal.ZERO); v.setShippingFee(new BigDecimal("30000")); v.setTotalAmount(new BigDecimal("1030000")); v.setPaymentMethod(iuh.fit.soleva.core.entity.PaymentMethod.COD); v.setStatus(iuh.fit.soleva.core.entity.OrderStatus.COMPLETED); v.setOrderedAt(LocalDateTime.of(2026, 10, 21, 10, 0)); });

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
        UserAccount user = userFixture(v -> { v.setId(1L); v.setFullName("Trần Thị B"); v.setEmail("tranthib@example.com"); v.setPhone("0988777666"); v.setAddress("Hồ Chí Minh"); v.setCustomerGroup("VIP"); v.setStatus("ACTIVE"); v.setCreatedAt(LocalDateTime.of(2026, 1, 15, 8, 30)); });

        when(userRepository.findAll()).thenReturn(List.of(user));
        var customerRole=new iuh.fit.soleva.core.entity.Role(); customerRole.setCode("CUSTOMER"); user.setRole(customerRole);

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
        Order order = orderFixture(v -> { v.setId(orderId); v.setOrderCode("SOL-20261021-001"); v.setRecipientName("Nguyen Vu Thanh"); v.setRecipientPhone("0909123456"); v.setShippingAddress("12 Nguyen Van Bao, P4, Go Vap, TP.HCM"); v.setSubtotal(new BigDecimal("1500000")); v.setDiscountAmount(new BigDecimal("100000")); v.setShippingFee(new BigDecimal("30000")); v.setTotalAmount(new BigDecimal("1430000")); v.setPaymentMethod(iuh.fit.soleva.core.entity.PaymentMethod.COD); v.setStatus(iuh.fit.soleva.core.entity.OrderStatus.CONFIRMED); v.setOrderedAt(LocalDateTime.of(2026, 10, 21, 9, 15)); });

        OrderItem item = itemFixture(v -> { v.setId(1L); v.setOrder(order); v.setVariantId(10L); v.setProductCodeSnapshot("PROD-001"); v.setSkuSnapshot("SOL-RUN-BLK-42"); v.setProductNameSnapshot("Giay The Thao Soleva Runner"); v.setColorNameSnapshot("Den"); v.setSizeLabelSnapshot("42"); v.setUnitPrice(new BigDecimal("750000")); v.setQuantity(2); v.setLineTotal(new BigDecimal("1500000")); });

        Payment payment = Payment.builder()
                .id(1L)
                .orderId(orderId)
                .method(iuh.fit.soleva.core.entity.PaymentMethod.COD)
                .status(iuh.fit.soleva.core.entity.PaymentStatus.UNPAID)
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
