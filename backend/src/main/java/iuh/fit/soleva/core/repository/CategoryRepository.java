package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

// Spring Data JPA cung cấp sẵn các hàm đọc/ghi danh mục.
// Category là entity được quản lý; Long là kiểu của trường id.
public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByCodeIgnoreCase(String code);

    Optional<Category> findBySlugIgnoreCase(String slug);

    // keyword đã được service chuẩn hóa, ví dụ "%giày%".
    // active = null nghĩa là Admin muốn xem cả danh mục hiện và ẩn.
    @Query("""
        select c from Category c
        where (:active is null or c.active = :active)
          and (:keyword is null
            or lower(c.name) like :keyword escape '!'
            or lower(c.code) like :keyword escape '!')
        """)
    Page<Category> search(String keyword, Boolean active, Pageable pageable);
}
