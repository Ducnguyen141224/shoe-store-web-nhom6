package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.entity.OrderItem;
import iuh.fit.soleva.core.entity.Payment;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.OrderItemRepository;
import iuh.fit.soleva.core.repository.OrderRepository;
import iuh.fit.soleva.core.repository.PaymentRepository;
import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.presentation.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExportService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Khử lỗi CSV Formula Injection (CWE-1236 / OWASP CSV Injection):
     * Nếu giá trị bắt đầu bằng =, +, -, @, tab hoặc CR, chèn thêm ký tự ' (nháy đơn)
     * để Microsoft Excel và Google Sheets xử lý an toàn như chuỗi thuần, không thực thi code.
     */
    public static String sanitizeForCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.isEmpty()) {
            return value;
        }
        char rawFirst = value.charAt(0);
        if (rawFirst == '=' || rawFirst == '+' || rawFirst == '-' || rawFirst == '@' || rawFirst == '\t' || rawFirst == '\r') {
            return "'" + value;
        }
        String trimmed = value.trim();
        if (!trimmed.isEmpty()) {
            char trimmedFirst = trimmed.charAt(0);
            if (trimmedFirst == '=' || trimmedFirst == '+' || trimmedFirst == '-' || trimmedFirst == '@') {
                return "'" + value;
            }
        }
        return value;
    }

    /**
     * Xuất danh sách đơn hàng sang CSV kèm UTF-8 BOM để Excel hiển thị tiếng Việt chính xác.
     */
    @Transactional(readOnly = true)
    public void exportOrdersCsv(OutputStream out, String status) throws IOException {
        log.info("Xuất danh sách đơn hàng sang CSV với bộ lọc status [{}]", status);

        // Ghi UTF-8 BOM
        out.write(0xEF);
        out.write(0xBB);
        out.write(0xBF);

        List<Order> orders = (status != null && !status.isBlank())
                ? orderRepository.findByStatus(status)
                : orderRepository.findAll();

        OutputStreamWriter writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader("Mã đơn hàng", "Ngày đặt", "Khách hàng", "Số điện thoại", "Địa chỉ giao hàng",
                           "Tạm tính (VND)", "Giảm giá (VND)", "Phí ship (VND)", "Tổng tiền (VND)",
                           "Phương thức thanh toán", "Trạng thái đơn")
                .build();

        try (CSVPrinter printer = new CSVPrinter(writer, format)) {
            for (Order o : orders) {
                printer.printRecord(
                        sanitizeForCsv(o.getOrderCode()),
                        sanitizeForCsv(o.getOrderedAt() != null ? o.getOrderedAt().format(DATE_FMT) : ""),
                        sanitizeForCsv(o.getRecipientName()),
                        sanitizeForCsv(o.getRecipientPhone()),
                        sanitizeForCsv(o.getShippingAddress()),
                        o.getSubtotal() != null ? o.getSubtotal().toPlainString() : "0",
                        o.getDiscountAmount() != null ? o.getDiscountAmount().toPlainString() : "0",
                        o.getShippingFee() != null ? o.getShippingFee().toPlainString() : "0",
                        o.getTotalAmount() != null ? o.getTotalAmount().toPlainString() : "0",
                        sanitizeForCsv(o.getPaymentMethod().name()),
                        sanitizeForCsv(o.getStatus().name())
                );
            }
            printer.flush();
        }
    }

    /**
     * Xuất danh sách khách hàng sang CSV.
     */
    @Transactional(readOnly = true)
    public void exportCustomersCsv(OutputStream out) throws IOException {
        log.info("Xuất danh sách khách hàng sang CSV");

        out.write(0xEF);
        out.write(0xBB);
        out.write(0xBF);

        List<UserAccount> users = userRepository.findAll();
        OutputStreamWriter writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader("ID", "Họ và tên", "Email", "Số điện thoại", "Địa chỉ",
                           "Nhóm khách", "Trạng thái", "Ngày tạo")
                .build();

        try (CSVPrinter printer = new CSVPrinter(writer, format)) {
            for (UserAccount u : users) {
                printer.printRecord(
                        u.getId(),
                        sanitizeForCsv(u.getFullName()),
                        sanitizeForCsv(u.getEmail()),
                        sanitizeForCsv(u.getPhone()),
                        sanitizeForCsv(u.getAddress()),
                        sanitizeForCsv(u.getCustomerGroup()),
                        sanitizeForCsv(u.getStatus()),
                        u.getCreatedAt() != null ? u.getCreatedAt().format(DATE_FMT) : ""
                );
            }
            printer.flush();
        }
    }

    /**
     * Sinh phiếu đơn hàng PDF chuẩn bằng Apache PDFBox (T07).
     * Bao gồm thông tin hóa đơn, thông tin nhận hàng, bảng chi tiết snapshot và tổng thanh toán.
     */
    @Transactional(readOnly = true)
    public byte[] generateOrderPdf(Long orderId) throws IOException {
        log.info("Sinh phiếu đơn hàng PDF cho đơn ID [{}]", orderId);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));
        List<OrderItem> items = orderItemRepository.findByOrderId(orderId);
        Payment payment = paymentRepository.findByOrderId(orderId).orElse(null);

        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator('.');
        DecimalFormat currencyFmt = new DecimalFormat("#,###", symbols);

        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font fontOblique = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                float y = 780;

                // 1. Tiêu đề thương hiệu
                cs.beginText();
                cs.setFont(fontBold, 20);
                cs.newLineAtOffset(50, y);
                cs.showText("SOLEVA STORE");
                cs.endText();

                cs.beginText();
                cs.setFont(fontRegular, 10);
                cs.newLineAtOffset(50, y - 16);
                cs.showText("Website thuong mai dien tu giay dep SOLEVA | Hotline: 1900 6868");
                cs.endText();

                // Dòng phân cách
                cs.moveTo(50, y - 26);
                cs.lineTo(545, y - 26);
                cs.stroke();

                // 2. Tên phiếu
                y -= 54;
                cs.beginText();
                cs.setFont(fontBold, 15);
                cs.newLineAtOffset(210, y);
                cs.showText("PHIEU DON HANG");
                cs.endText();

                // 3. Thông tin đơn và khách hàng
                y -= 30;
                cs.beginText();
                cs.setFont(fontBold, 10);
                cs.newLineAtOffset(50, y);
                cs.showText("Ma don hang: ");
                cs.setFont(fontRegular, 10);
                cs.showText(stripAccents(order.getOrderCode()));
                cs.endText();

                cs.beginText();
                cs.setFont(fontBold, 10);
                cs.newLineAtOffset(320, y);
                cs.showText("Ngay dat: ");
                cs.setFont(fontRegular, 10);
                cs.showText(order.getOrderedAt() != null ? order.getOrderedAt().format(DATE_FMT) : "");
                cs.endText();

                y -= 18;
                cs.beginText();
                cs.setFont(fontBold, 10);
                cs.newLineAtOffset(50, y);
                cs.showText("Khach hang: ");
                cs.setFont(fontRegular, 10);
                cs.showText(stripAccents(order.getRecipientName()));
                cs.endText();

                cs.beginText();
                cs.setFont(fontBold, 10);
                cs.newLineAtOffset(320, y);
                cs.showText("Dien thoai: ");
                cs.setFont(fontRegular, 10);
                cs.showText(stripAccents(order.getRecipientPhone()));
                cs.endText();

                y -= 18;
                cs.beginText();
                cs.setFont(fontBold, 10);
                cs.newLineAtOffset(50, y);
                cs.showText("Dia chi giao: ");
                cs.setFont(fontRegular, 10);
                String addr = stripAccents(order.getShippingAddress());
                if (addr.length() > 65) addr = addr.substring(0, 62) + "...";
                cs.showText(addr);
                cs.endText();

                y -= 18;
                cs.beginText();
                cs.setFont(fontBold, 10);
                cs.newLineAtOffset(50, y);
                cs.showText("Phuong thuc thanh toan: ");
                cs.setFont(fontRegular, 10);
                cs.showText(stripAccents(order.getPaymentMethod().name()));
                cs.endText();

                cs.beginText();
                cs.setFont(fontBold, 10);
                cs.newLineAtOffset(320, y);
                cs.showText("Trang thai: ");
                cs.setFont(fontRegular, 10);
                cs.showText(stripAccents(order.getStatus().name()));
                cs.endText();

                // 4. Bảng chi tiết sản phẩm
                y -= 30;
                // Header bảng
                cs.moveTo(50, y + 14);
                cs.lineTo(545, y + 14);
                cs.stroke();

                cs.beginText();
                cs.setFont(fontBold, 9);
                cs.newLineAtOffset(55, y);
                cs.showText("STT");
                cs.newLineAtOffset(30, 0);
                cs.showText("Ten san pham / SKU");
                cs.newLineAtOffset(220, 0);
                cs.showText("Phan loai");
                cs.newLineAtOffset(65, 0);
                cs.showText("SL");
                cs.newLineAtOffset(30, 0);
                cs.showText("Don gia (VND)");
                cs.newLineAtOffset(75, 0);
                cs.showText("Thanh tien (VND)");
                cs.endText();

                cs.moveTo(50, y - 6);
                cs.lineTo(545, y - 6);
                cs.stroke();

                // Dòng chi tiết
                int index = 1;
                for (OrderItem item : items) {
                    y -= 20;
                    if (y < 120) break; // Giữ an toàn trên 1 trang

                    cs.beginText();
                    cs.setFont(fontRegular, 9);
                    cs.newLineAtOffset(55, y);
                    cs.showText(String.valueOf(index++));

                    cs.newLineAtOffset(30, 0);
                    String name = stripAccents(item.getProductNameSnapshot());
                    if (name.length() > 30) name = name.substring(0, 28) + "...";
                    cs.showText(name);

                    cs.newLineAtOffset(220, 0);
                    String variantInfo = stripAccents(item.getColorNameSnapshot() + " / Size " + item.getSizeLabelSnapshot());
                    if (variantInfo.length() > 14) variantInfo = variantInfo.substring(0, 12) + "..";
                    cs.showText(variantInfo);

                    cs.newLineAtOffset(65, 0);
                    cs.showText(String.valueOf(item.getQuantity()));

                    cs.newLineAtOffset(30, 0);
                    cs.showText(currencyFmt.format(item.getUnitPrice()));

                    cs.newLineAtOffset(75, 0);
                    cs.showText(currencyFmt.format(item.getLineTotal()));
                    cs.endText();
                }

                // Dòng kẻ chân bảng
                y -= 10;
                cs.moveTo(50, y);
                cs.lineTo(545, y);
                cs.stroke();

                // 5. Phần tổng tiền
                y -= 22;
                cs.beginText();
                cs.setFont(fontRegular, 10);
                cs.newLineAtOffset(350, y);
                cs.showText("Tam tinh: ");
                cs.newLineAtOffset(110, 0);
                cs.showText(currencyFmt.format(order.getSubtotal()) + " VND");
                cs.endText();

                if (order.getDiscountAmount() != null && order.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                    y -= 16;
                    cs.beginText();
                    cs.setFont(fontRegular, 10);
                    cs.newLineAtOffset(350, y);
                    cs.showText("Giam gia: ");
                    cs.newLineAtOffset(110, 0);
                    cs.showText("-" + currencyFmt.format(order.getDiscountAmount()) + " VND");
                    cs.endText();
                }

                y -= 16;
                cs.beginText();
                cs.setFont(fontRegular, 10);
                cs.newLineAtOffset(350, y);
                cs.showText("Phi van chuyen: ");
                cs.newLineAtOffset(110, 0);
                cs.showText(currencyFmt.format(order.getShippingFee()) + " VND");
                cs.endText();

                y -= 20;
                cs.beginText();
                cs.setFont(fontBold, 11);
                cs.newLineAtOffset(350, y);
                cs.showText("TONG CONG: ");
                cs.newLineAtOffset(110, 0);
                cs.showText(currencyFmt.format(order.getTotalAmount()) + " VND");
                cs.endText();

                // 6. Footer
                cs.beginText();
                cs.setFont(fontOblique, 9);
                cs.newLineAtOffset(170, 50);
                cs.showText("Cam on quy khach da tin tuong va lua chon mua sam tai SOLEVA!");
                cs.endText();
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.save(baos);
            return baos.toByteArray();
        }
    }

    /**
     * Bỏ dấu tiếng Việt để xuất văn bản rõ nét trên Standard 14 Fonts PDF
     */
    private static String stripAccents(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD);
        n = n.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n.replace('đ', 'd').replace('Đ', 'D');
    }
}
