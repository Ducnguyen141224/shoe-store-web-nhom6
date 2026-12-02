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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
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
        exportOrdersCsv(out,status,null,null);
    }
    @Transactional(readOnly=true)
    public void exportOrdersCsv(OutputStream out,String status,String query,String date) throws IOException {
        exportOrdersCsv(out, status, query, date, null);
    }
    @Transactional(readOnly=true)
    public void exportOrdersCsv(OutputStream out,String status,String query,String date,Long customerId) throws IOException {
        log.info("Xuất danh sách đơn hàng sang CSV với bộ lọc status [{}], customerId [{}]", status, customerId);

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
                if (customerId != null && !customerId.equals(o.getUserId())) continue;
                String search=query==null?"":query.trim().toLowerCase(Locale.ROOT);
                if(!search.isEmpty()
                    && !java.util.Objects.toString(o.getOrderCode(), "").toLowerCase(Locale.ROOT).contains(search)
                    && !java.util.Objects.toString(o.getRecipientName(), "").toLowerCase(Locale.ROOT).contains(search)
                    && !java.util.Objects.toString(o.getRecipientEmail(), "").toLowerCase(Locale.ROOT).contains(search)
                    && !java.util.Objects.toString(o.getRecipientPhone(), "").toLowerCase(Locale.ROOT).contains(search)) continue;
                if(date!=null && !date.isBlank() && (o.getOrderedAt()==null || !o.getOrderedAt().atZone(java.time.ZoneOffset.UTC)
                    .withZoneSameInstant(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate().toString().equals(date))) continue;
                printer.printRecord(
                        sanitizeForCsv(o.getOrderCode()),
                        sanitizeForCsv(o.getOrderedAt() != null ? vietnamTime(o.getOrderedAt()) : ""),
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
        exportCustomersCsv(out,null,null);
    }
    @Transactional(readOnly=true)
    public void exportCustomersCsv(OutputStream out,String query,String status) throws IOException {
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
                if(u.getRole()==null || !"CUSTOMER".equals(u.getRole().getCode())) continue;
                if(status!=null && !status.isBlank() && !status.equals(u.getStatus())) continue;
                String search=query==null?"":query.trim().toLowerCase(Locale.ROOT);
                if(!search.isEmpty() && !(u.getFullName()+" "+u.getEmail()+" "+java.util.Objects.toString(u.getPhone(),"")).toLowerCase(Locale.ROOT).contains(search)) continue;
                printer.printRecord(
                        u.getId(),
                        sanitizeForCsv(u.getFullName()),
                        sanitizeForCsv(u.getEmail()),
                        sanitizeForCsv(u.getPhone()),
                        sanitizeForCsv(u.getAddress()),
                        sanitizeForCsv(u.getCustomerGroup()),
                        sanitizeForCsv(u.getStatus()),
                        u.getCreatedAt() != null ? vietnamTime(u.getCreatedAt()) : ""
                );
            }
            printer.flush();
        }
    }
    private static String vietnamTime(java.time.LocalDateTime value) {
        return value.atZone(java.time.ZoneOffset.UTC).withZoneSameInstant(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).format(DATE_FMT);
    }

    @Transactional(readOnly = true)
    public byte[] generateOrderPdf(Long orderId) throws IOException {
        var order=orderRepository.findById(orderId)
            .orElseThrow(()->new ResourceNotFoundException("Không tìm thấy đơn hàng: "+orderId));
        return iuh.fit.soleva.infrastructure.pdf.OrderPdfWriter.render(order,
            orderItemRepository.findByOrderId(orderId),paymentRepository.findByOrderId(orderId).orElse(null));
    }
}
