package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.OrderDetailResponse;
import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.entity.OrderItem;
import iuh.fit.soleva.core.repository.OrderItemRepository;
import iuh.fit.soleva.core.repository.OrderRepository;
import iuh.fit.soleva.infrastructure.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderMapper orderMapper;

    @Transactional(readOnly = true)
    public OrderDetailResponse getOrderDetail(Long orderId, Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException(
                    "Cần xác định người dùng trước khi xem đơn hàng."
            );
        }

        if (orderId == null || orderId <= 0) {
            throw new OrderNotFoundException();
        }

        Order order = orderRepository
                .findByIdAndUserId(orderId, userId)
                .orElseThrow(OrderNotFoundException::new);

        List<OrderItem> items = orderItemRepository
                .findAllByOrder_IdOrderByIdAsc(order.getId());

        return orderMapper.toDetailResponse(order, items);
    }
}