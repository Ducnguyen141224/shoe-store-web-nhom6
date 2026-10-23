package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "newsletter_subscriptions")
public class NewsletterSubscription {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 254) public String normalizedEmail;
    @Column(nullable = false, length = 20) public String status = "PENDING";
    @Column(unique = true, length = 64) public String confirmationHash;
    @Column(unique = true, length = 64) public String unsubscribeHash;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) public Instant confirmationExpiresAt;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(nullable = false) public Instant consentAt;
    @Version public long version;
}
