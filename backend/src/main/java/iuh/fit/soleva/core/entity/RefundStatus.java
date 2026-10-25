package iuh.fit.soleva.core.entity;

public enum RefundStatus {
    PENDING,    // Chờ xử lý hoàn tiền
    COMPLETED,  // Đã hoàn tiền thành công
    REJECTED    // Từ chối hoàn tiền (sai lệch đối soát hoặc không đủ điều kiện)
}
