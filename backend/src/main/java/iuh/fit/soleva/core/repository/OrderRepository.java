/*
 * @ (#) OrderRepository.java       1.0     24/10/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */
package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/*
 * @description:
 * author: Nguyen Van Duc
 * @date: 24/10/2026
 * @version     1.0
 */
public interface OrderRepository extends JpaRepository<Order, Long> {
    @org.springframework.data.jpa.repository.Query("select o from PurchaseOrder o order by o.orderedAt desc")
    java.util.List<Order> findRecentOrders(Pageable pageable);
    @org.springframework.data.jpa.repository.Query("select o from PurchaseOrder o where o.orderedAt>=:start and o.orderedAt<=:end order by o.orderedAt desc")
    java.util.List<Order> findOrdersBetween(@org.springframework.data.repository.query.Param("start") java.time.LocalDateTime start,
        @org.springframework.data.repository.query.Param("end") java.time.LocalDateTime end);
    @org.springframework.data.jpa.repository.Query(value="select * from orders where status=:status",nativeQuery=true)
    java.util.List<Order> findByStatus(@org.springframework.data.repository.query.Param("status") String status);
    @org.springframework.data.jpa.repository.Query(value="select count(*) from orders where status=:status",nativeQuery=true)
    long countByStatus(@org.springframework.data.repository.query.Param("status") String status);
    @org.springframework.data.jpa.repository.Query(value="select count(*) from orders where status<>'CANCELLED'",nativeQuery=true)
    long countActiveOrders();
    @org.springframework.data.jpa.repository.Query(value="select coalesce(sum(total_amount),0) from orders where status='COMPLETED'",nativeQuery=true)
    java.math.BigDecimal sumCompletedOrdersRevenue();
    @org.springframework.data.jpa.repository.Query(value="select coalesce(sum(total_amount),0) from orders where status<>'CANCELLED'",nativeQuery=true)
    java.math.BigDecimal sumActiveOrdersTotal();
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from PurchaseOrder o where o.id = :id")
    Optional<Order> findLockedById(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<Order> findByIdAndUserId(Long id, Long userId);
    Page<Order> findAllByUserId(Long userId, Pageable pageable);
}
