package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.InventoryMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {

    /**
     * Kiểm tra khóa thao tác (operationKey) đã tồn tại chưa để bảo đảm tính idempotent,
     * ngăn chặn tuyệt đối việc trừ kho hoặc hoàn kho hai lần.
     */
    boolean existsByOperationKey(String operationKey);

    Optional<InventoryMovement> findByOperationKey(String operationKey);
    List<InventoryMovement> findByOperationKeyStartingWith(String prefix);

    List<InventoryMovement> findByVariantIdOrderByOccurredAtDesc(Long variantId);

    List<InventoryMovement> findByOrderId(Long orderId);
}
