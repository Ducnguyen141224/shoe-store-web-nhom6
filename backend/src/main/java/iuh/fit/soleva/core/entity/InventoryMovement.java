package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Table(name="inventory_movements")
public class InventoryMovement {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="variant_id") public ProductVariant variant;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="order_id") public StoreOrder order;
    @Column(nullable=false) public int delta;
    @Column(nullable=false,length=40) public String reason;
    @Column(nullable=false,unique=true,length=100) public String operationKey;
    @JdbcTypeCode(SqlTypes.TIMESTAMP) @Column(nullable=false) public Instant occurredAt;
}
