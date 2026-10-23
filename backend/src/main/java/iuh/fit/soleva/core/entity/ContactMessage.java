package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "contact_messages")
public class ContactMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Nationalized @Column(nullable = false, length = 120) public String fullName;
    @Column(nullable = false, length = 254) public String email;
    @Nationalized @Column(nullable = false, length = 160) public String subject;
    @Nationalized @Column(nullable = false, length = 4000) public String message;
    @Column(nullable = false, length = 20) public String status = "NEW";
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(nullable = false) public Instant createdAt;
}
