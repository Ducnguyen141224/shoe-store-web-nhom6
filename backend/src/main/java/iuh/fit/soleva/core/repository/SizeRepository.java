package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.ShoeSize;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface SizeRepository extends JpaRepository<ShoeSize, Long> {
    Optional<ShoeSize> findByCodeIgnoreCase(String code);
}
