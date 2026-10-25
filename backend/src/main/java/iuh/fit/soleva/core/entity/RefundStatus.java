package iuh.fit.soleva.core.entity;

public enum RefundStatus {
    PENDING,    // Chờ xử lý hoàn tiền
    COMPLETED,  // Đã hoàn tiền thành công
    FAILED    // Hoàn tiền chưa thành công; khớp trạng thái của schema MariaDB.
}
