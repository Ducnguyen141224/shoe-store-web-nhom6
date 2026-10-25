package iuh.fit.soleva.core.repository;
import iuh.fit.soleva.core.entity.StoreOrder;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface StoreOrderRepository extends JpaRepository<StoreOrder, Long> {
    @EntityGraph(attributePaths = {"items", "items.variant", "user"})
    Optional<StoreOrder> findByUserIdAndIdempotencyKey(long userId, String key);
    @EntityGraph(attributePaths = {"items", "items.variant", "user"})
    Optional<StoreOrder> findByIdAndUserId(long id, long userId);
    @EntityGraph(attributePaths = {"items", "items.variant", "user"})
    List<StoreOrder> findByUserIdOrderByIdDesc(long userId);
}
