package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name = "content_pages") @Getter @Setter @NoArgsConstructor
public class ContentPage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Version private long version;
    @Column(nullable = false, unique = true, length = 80) private String slug;
    @Column(nullable = false, length = 200) private String title;
    @Column(nullable = false, columnDefinition = "MEDIUMTEXT") private String body;
    @Column(nullable = false) private boolean published;
}
