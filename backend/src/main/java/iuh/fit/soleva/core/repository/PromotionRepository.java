package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.Promotion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PromotionRepository extends JpaRepository<Promotion, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Promotion p where p.id = :id")
    Optional<Promotion> findForUpdate(long id);

    @Query("select p from Promotion p join p.productIds productId where productId = :productId and p.active = true and p.startsAt <= :now and p.endsAt > :now")
    List<Promotion> applicable(long productId, Instant now);

    @EntityGraph(attributePaths = "productIds")
    @Query("select distinct p from Promotion p where p.active = true and p.startsAt <= :now and p.endsAt > :now")
    List<Promotion> findRunning(Instant now);
}
