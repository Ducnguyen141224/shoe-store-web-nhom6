package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.Color;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ColorRepository extends JpaRepository<Color, Long> {
    Optional<Color> findByCodeIgnoreCase(String code);
}
