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
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from PurchaseOrder o where o.id = :id")
    Optional<Order> findLockedById(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<Order> findByIdAndUserId(Long id, Long userId);
    Page<Order> findAllByUserId(Long userId, Pageable pageable);
}
