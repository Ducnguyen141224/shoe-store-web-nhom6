package iuh.fit.soleva.core.entity;

public enum PaymentStatus {
    PENDING,            // Chưa thanh toán (COD chưa thu tiền, hoặc QR chưa khớp đối soát)
    COMPLETED,          // Đã thanh toán thành công (Shipper/Admin đã xác nhận thu tiền)
    FAILED,             // Thanh toán thất bại hoặc timeout
    CANCELLED,          // Giao dịch thanh toán bị hủy cùng đơn hàng
    REFUND_PENDING,     // Chờ hoàn tiền (đơn đã thanh toán bị hủy, đang chờ Admin đối soát chuyển trả)
    REFUNDED            // Đã hoàn tiền thành công kèm chứng từ đối soát
}
