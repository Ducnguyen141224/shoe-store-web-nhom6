package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "users")
public class UserAccount {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Nationalized @Column(nullable = false, length = 120)
    public String fullName;
    @Column(nullable = false, unique = true, length = 254)
    public String normalizedEmail;
    @Column(nullable = false, length = 100)
    public String passwordHash;
    @Column(nullable = false, length = 20)
    public String role = "CUSTOMER";
    @Column(nullable = false)
    public boolean active = true;
    @Version public long version;
}
