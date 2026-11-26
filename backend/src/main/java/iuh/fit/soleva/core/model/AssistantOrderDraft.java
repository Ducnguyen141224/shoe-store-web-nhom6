package iuh.fit.soleva.core.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import iuh.fit.soleva.core.dto.*;

/** Immutable checkout snapshot. Delivery data is never included in the model prompt. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AssistantOrderDraft(String cartIdentity, CheckoutQuote quote, CheckoutRequest checkout,
                                  AssistantOrderRequest delivery, AssistantOrderSelection selection) {
    public CheckoutCart cart() {
        var cart=new CheckoutCart(cartIdentity);
        cart.version=quote.cartVersion();
        cart.lines=quote.lines().stream().map(line -> new CheckoutCart.Line(line.variantId(),line.quantity())).toList();
        cart.couponCode=delivery.couponCode();
        cart.quote=quote;
        return cart;
    }
}
