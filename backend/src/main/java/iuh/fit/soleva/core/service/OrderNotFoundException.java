package iuh.fit.soleva.core.service;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException() {
        super("Không tìm thấy đơn hàng.");
    }
}