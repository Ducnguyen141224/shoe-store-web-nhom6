package iuh.fit.soleva.core.model;

import java.io.Serializable;
import java.util.List;
import java.util.UUID;

public class CheckoutCart implements Serializable {
    public record Line(@com.fasterxml.jackson.annotation.JsonFormat(shape=com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
                       long variantId, int quantity) implements Serializable {}
    public final String identity = UUID.randomUUID().toString();
    public long version;
    public List<Line> lines = List.of();
    public String couponCode;
    public CheckoutQuote quote;
}
