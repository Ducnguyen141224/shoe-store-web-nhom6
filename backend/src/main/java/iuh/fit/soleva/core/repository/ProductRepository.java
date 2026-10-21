package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByCode(String code);

    Optional<Product> findBySlug(String slug);

    long countByLifecycleStatus(String lifecycleStatus);
}
