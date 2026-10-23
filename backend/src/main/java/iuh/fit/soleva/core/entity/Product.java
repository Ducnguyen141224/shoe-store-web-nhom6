package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import org.hibernate.annotations.Nationalized;

@Entity @Table(name = "products")
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, unique = true, length = 160) public String slug;
    @Nationalized @Column(nullable = false, length = 160) public String name;
    @Column(nullable = false, precision = 19, scale = 0) public BigDecimal price;
    @Column(length = 1000) public String imageUrl;
    @Column(nullable = false) public boolean active = true;
    @Version public long version;

    // Access associations through getters so Hibernate can initialize lazy proxies.
    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public String getImageUrl() { return imageUrl; }
    public boolean isActive() { return active; }
    public long getVersion() { return version; }
}
