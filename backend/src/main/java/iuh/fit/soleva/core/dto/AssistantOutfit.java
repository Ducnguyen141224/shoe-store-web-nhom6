package iuh.fit.soleva.core.dto;

import java.util.List;

/** Clothing observations and catalog-backed shoe styling suggestions, owned by one conversation. */
public record AssistantOutfit(Profile profile, AssistantComparison.Needs needs, List<Suggestion> suggestions,
                              List<String> questions, List<String> notices, String retrievalStatus) {
    public record Garment(String name, String color) { }
    public record Profile(String description, List<Garment> garments, String style) { }
    public record Suggestion(AssistantComparison.Product product, String color, String size,
                             String reason, List<String> evidence) { }
}
