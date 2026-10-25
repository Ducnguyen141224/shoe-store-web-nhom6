package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.ContentPage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ContentPageRepository extends JpaRepository<ContentPage, Long> {
    Optional<ContentPage> findBySlug(String slug);
}
