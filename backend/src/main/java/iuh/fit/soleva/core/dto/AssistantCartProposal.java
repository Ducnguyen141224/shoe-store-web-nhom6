package iuh.fit.soleva.core.dto;

import java.math.BigDecimal;

/** Prepared by server from live catalog, never from model-supplied prices or variant IDs. */
public record AssistantCartProposal(Long productId, Long variantId, String name, String color,
                                   String size, int quantity, BigDecimal unitPrice) { }
