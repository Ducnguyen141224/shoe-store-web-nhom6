package iuh.fit.soleva.core.repository;
import iuh.fit.soleva.core.entity.WishlistItem;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface WishlistRepository extends JpaRepository<WishlistItem, Long> {
    @EntityGraph(attributePaths = "product") List<WishlistItem> findByUserIdOrderById(long userId);
    boolean existsByUserIdAndProductId(long userId, long productId);
    void deleteByUserIdAndProductId(long userId, long productId);
}
