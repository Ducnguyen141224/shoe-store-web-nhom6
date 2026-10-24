package iuh.fit.soleva.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Mỗi đối tượng Category biểu diễn một danh mục trong bảng categories.
@Entity
@Table(name = "categories")
@Getter
@Setter
@NoArgsConstructor
public class Category {

    // Khóa chính, do database tự tăng khi thêm danh mục.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Mã nghiệp vụ, ví dụ: RUNNING. Không được trùng.
    @Column(nullable = false, unique = true, length = 64)
    private String code;

    // Tên hiển thị, ví dụ: Giày chạy bộ.
    @Column(nullable = false, length = 160)
    private String name;

    // Tên dùng trong đường dẫn, ví dụ: giay-chay-bo. Không được trùng.
    @Column(nullable = false, unique = true, length = 180)
    private String slug;

    @Column(length = 2000)
    private String description;

    // true: hiển thị; false: ẩn. Danh mục mới mặc định hiển thị.
    @Column(nullable = false)
    private boolean active = true;
}
