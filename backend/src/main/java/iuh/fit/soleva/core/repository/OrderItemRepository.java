package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    java.util.List<OrderItem> findByOrderId(Long orderId);
    @org.springframework.data.jpa.repository.Query("select i.productCodeSnapshot,i.productNameSnapshot,sum(i.quantity),sum(i.lineTotal) from OrderItem i join i.order o where o.status=iuh.fit.soleva.core.entity.OrderStatus.COMPLETED group by i.productCodeSnapshot,i.productNameSnapshot order by sum(i.quantity) desc")
    java.util.List<Object[]> findTopSellingProducts(org.springframework.data.domain.Pageable pageable);

    List<OrderItem> findAllByOrder_IdOrderByIdAsc(Long orderId);
    @org.springframework.data.jpa.repository.Query("""
        select i.productCodeSnapshot,max(i.productNameSnapshot),sum(i.quantity),sum(i.lineTotal)
        from OrderItem i join i.order o
        where o.status=iuh.fit.soleva.core.entity.OrderStatus.COMPLETED
          and o.orderedAt>=:start and o.orderedAt<:end
        group by i.productCodeSnapshot
        order by sum(i.quantity) desc,sum(i.lineTotal) desc,i.productCodeSnapshot
        """)
    List<Object[]> findTopSellingProductsBetween(
            @org.springframework.data.repository.query.Param("start") java.time.LocalDateTime start,
            @org.springframework.data.repository.query.Param("end") java.time.LocalDateTime end,
            org.springframework.data.domain.Pageable pageable);
}
