package iuh.fit.soleva.core.model;

import java.io.Serializable;
import java.util.List;
import java.util.UUID;

public class CheckoutCart implements Serializable {
    public record Line(@com.fasterxml.jackson.annotation.JsonFormat(shape=com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
                       long variantId, int quantity) implements Serializable {}
    public final String identity;
    public CheckoutCart() { this(UUID.randomUUID().toString()); }
    public CheckoutCart(String identity) { this.identity = java.util.Objects.requireNonNull(identity); }
    public long version;
    public List<Line> lines = List.of();
    public String couponCode;
    public CheckoutQuote quote;
}
