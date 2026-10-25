package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "sizes")
@Getter @Setter @NoArgsConstructor
public class ShoeSize {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version
    private long version;
    @Column(nullable = false, unique = true, length = 32)
    private String code;
    @Column(nullable = false, length = 32)
    private String label;
    @Column(name="size_system",nullable = false, length = 20)
    private String system;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.DECIMAL)
    @Column(precision=6,scale=2)
    private int sortOrder;
    @Column(nullable = false)
    private boolean active = true;
}
