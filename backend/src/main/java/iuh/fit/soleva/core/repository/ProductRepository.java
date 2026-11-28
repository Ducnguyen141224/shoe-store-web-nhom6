package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.entity.Product.LifecycleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.jpa.domain.Specification;

import java.util.Optional;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    boolean existsByCategoryId(Long categoryId);

    Optional<Product> findByCodeIgnoreCase(String code);

    Optional<Product> findBySlugIgnoreCase(String slug);

    @Query("""
        select p.id from Product p
        where p.lifecycleStatus = :status
          and p.category.active = true
          and (lower(p.name) = lower(:name) or lower(p.code) = lower(:name) or lower(p.slug) = lower(:name))
        """)
    List<Long> findVisibleComparisonIds(String name, LifecycleStatus status);

    @EntityGraph(attributePaths = "category")
    @Query("select p from Product p where p.lifecycleStatus = iuh.fit.soleva.core.entity.Product.LifecycleStatus.ACTIVE and p.category.active = true")
    List<Product> findAllVisible();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(Long id);

    @Override
    @EntityGraph(attributePaths = "category")
    Page<Product> findAll(Specification<Product> specification, Pageable pageable);
}
