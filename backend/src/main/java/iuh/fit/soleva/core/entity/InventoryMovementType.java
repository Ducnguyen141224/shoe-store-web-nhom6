package iuh.fit.soleva.core.entity;

public enum InventoryMovementType {
    INITIAL_STOCK,          // Khởi tạo tồn ban đầu cho biến thể mới
    PURCHASE_DEDUCTION,     // Trừ kho khi khách đặt hàng thành công
    ORDER_CANCEL_RESTORE,   // Hoàn trả kho khi đơn hàng bị hủy
    MANUAL_ADJUSTMENT,      // Quản trị viên điều chỉnh tồn thủ công (kiểm kho, hư hại)
    RETURN_RESTORE          // Hoàn kho khi khách trả hàng hợp lệ
}
