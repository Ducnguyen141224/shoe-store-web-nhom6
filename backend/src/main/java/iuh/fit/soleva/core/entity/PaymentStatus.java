package iuh.fit.soleva.core.entity;

public enum PaymentStatus {
    UNPAID,            // Chưa thanh toán (COD chưa thu tiền, hoặc QR chưa khớp đối soát)
    PAID,          // Đã thanh toán thành công (Shipper/Admin đã xác nhận thu tiền)
    CANCELLED,          // Giao dịch thanh toán bị hủy cùng đơn hàng
    REFUND_PENDING,     // Chờ hoàn tiền (đơn đã thanh toán bị hủy, đang chờ Admin đối soát chuyển trả)
    PARTIALLY_REFUNDED, // Đã hoàn một phần, không còn khoản hoàn đang chờ
    REFUNDED            // Đã hoàn tiền thành công kèm chứng từ đối soát
}
