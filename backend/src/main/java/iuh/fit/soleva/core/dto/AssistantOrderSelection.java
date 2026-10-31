package iuh.fit.soleva.core.dto;

/** An opaque server selection, not authorization to create an order. */
public record AssistantOrderSelection(String id, AssistantCartProposal product) { }
