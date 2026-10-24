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
    @Column(nullable = false, length = 16)
    private String system;
    private int sortOrder;
    @Column(nullable = false)
    private boolean active = true;
}
