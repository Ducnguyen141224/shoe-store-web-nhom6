package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Người dùng theo thiết kế ERD dbdiagram.io:
 * users (id, role_id, full_name, email, normalized_email, phone, password_hash, address, date_of_birth,
 *        status, customer_group, security_version, version, created_at, updated_at)
 */
@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_users_normalized_email", columnNames = {"normalized_email"})
        },
        indexes = {
                @Index(name = "idx_users_role", columnList = "role_id"),
                @Index(name = "idx_users_status", columnList = "status"),
                @Index(name = "idx_users_phone", columnList = "phone")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "role_id", nullable = false)
    private Long roleId;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "email", nullable = false, length = 191)
    private String email;

    @Column(name = "normalized_email", nullable = false, length = 191)
    private String normalizedEmail;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "customer_group", nullable = false, length = 20)
    private String customerGroup;

    @Column(name = "security_version", nullable = false)
    @Builder.Default
    private Long securityVersion = 0L;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
