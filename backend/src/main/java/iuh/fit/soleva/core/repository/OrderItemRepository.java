package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.OrderItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrderId(Long orderId);

    /**
     * Top sản phẩm bán chạy nhất tính theo tổng số lượng bán được trong các đơn hàng COMPLETED
     */
    @Query("SELECT oi.productCodeSnapshot, oi.productNameSnapshot, SUM(oi.quantity), SUM(oi.lineTotal) " +
           "FROM OrderItem oi JOIN Order o ON oi.orderId = o.id " +
           "WHERE o.status = 'COMPLETED' " +
           "GROUP BY oi.productCodeSnapshot, oi.productNameSnapshot " +
           "ORDER BY SUM(oi.quantity) DESC")
    List<Object[]> findTopSellingProducts(Pageable pageable);
}
