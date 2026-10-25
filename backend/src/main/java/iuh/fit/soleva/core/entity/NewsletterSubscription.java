package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name = "newsletter_subscriptions")
public class NewsletterSubscription {
    @Column(nullable=false) public String email;
    @Column(nullable=false) public String consentSource="WEBSITE";
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 254) public String normalizedEmail;
    @Column(nullable = false, length = 20) public String status = "PENDING";
    @Column(name="confirm_token_hash",unique=true,length=64,columnDefinition="char(64)") public String confirmationHash;
    @Column(name="unsubscribe_token_hash",unique=true,length=64,columnDefinition="char(64)") public String unsubscribeHash;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(name="confirm_expires_at") public Instant confirmationExpiresAt;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(nullable = false) public Instant consentAt;
    @Version public long version;
}
