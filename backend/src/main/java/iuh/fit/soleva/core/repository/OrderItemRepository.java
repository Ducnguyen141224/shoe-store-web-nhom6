package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    java.util.List<OrderItem> findByOrderId(Long orderId);
    @org.springframework.data.jpa.repository.Query("select i.productCodeSnapshot,i.productNameSnapshot,sum(i.quantity),sum(i.lineTotal) from OrderItem i join i.order o where o.status=iuh.fit.soleva.core.entity.OrderStatus.COMPLETED group by i.productCodeSnapshot,i.productNameSnapshot order by sum(i.quantity) desc")
    java.util.List<Object[]> findTopSellingProducts(org.springframework.data.domain.Pageable pageable);

    List<OrderItem> findAllByOrder_IdOrderByIdAsc(Long orderId);
}
