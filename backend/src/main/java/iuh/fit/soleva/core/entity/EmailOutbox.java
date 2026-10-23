package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "email_outbox")
public class EmailOutbox {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 254) public String recipient;
    @Nationalized @Column(nullable = false, length = 160) public String subject;
    @Nationalized @Column(nullable = false, length = 4000) public String body;
    @Column(nullable = false, length = 20) public String status = "PENDING";
    @Column(nullable = false) public int attempts;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(nullable = false) public Instant nextAttemptAt;
}
