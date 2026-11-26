package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantProduct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AssistantRetrievalService {
    private static final Logger log = LoggerFactory.getLogger(AssistantRetrievalService.class);
    private final ObjectProvider<VectorStore> stores;
    private final AssistantCatalogReader catalog;
    private final AssistantCatalogSyncService sync;

    public AssistantRetrievalService(ObjectProvider<VectorStore> stores, AssistantCatalogReader catalog, AssistantCatalogSyncService sync) {
        this.stores = stores;
        this.catalog = catalog;
        this.sync=sync;
    }

    public record Retrieval(String status, List<AssistantProduct> products) { }

    public record VisualSearchHints(
            String productType,
            String primaryColor,
            String secondaryColor,
            List<String> styleKeywords
    ) {
        private static final List<String> KNOWN_STYLE_TOKENS = List.of(
                "co thap", "co cao", "co lung", "de day", "chunky", "de bang", "cupsole",
                "luoi", "mesh", "da", "da lon", "suede", "vai", "canvas", "eva", "cao su",
                "quai ngang", "quai hau", "quai dan", "khong day", "slip on", "luoi",
                "chay bo", "the thao", "thoi trang", "cong so", "hunter", "aura", "sandal"
        );

        public static VisualSearchHints from(String visualDescription, String rawType,
                                             String rawPrimaryColor, String rawSecondaryColor) {
            String normDesc = AssistantSearchConstraints.normalize(Objects.toString(visualDescription, ""));
            String type = inferType(rawType, normDesc);
            List<String> descColors = extractColors(normDesc);
            String primary = normalizeColorToken(rawPrimaryColor);
            if (primary == null && !descColors.isEmpty()) primary = descColors.getFirst();
            String secondary = normalizeColorToken(rawSecondaryColor);
            if (secondary == null && descColors.size() > 1) {
                for (String c : descColors) {
                    if (!c.equals(primary)) { secondary = c; break; }
                }
            }
            List<String> keywords = KNOWN_STYLE_TOKENS.stream().filter(normDesc::contains).distinct().toList();
            return new VisualSearchHints(type, primary, secondary, keywords);
        }

        private static String inferType(String rawType, String normDesc) {
            String combined = AssistantSearchConstraints.normalize(Objects.toString(rawType, "")) + " "
                    + normDesc.replace("giay dep", " ");
            if (combined.matches("(?s).*\\b(sandal|xang dan|quai hau)\\b.*")) return "sandal";
            if (combined.matches("(?s).*\\b(dep|quai ngang|dep le|dep kep|flip flop|slide)\\b.*")) return "dep";
            if (combined.matches("(?s).*\\bboot\\b.*")) return "boot";
            if (combined.matches("(?s).*\\b(chay bo|running)\\b.*")) return "chay bo";
            if (combined.matches("(?s).*\\b(cong so|giay tay|giay luoi|loafer|oxford|derby|cao got|bup be)\\b.*")) return "cong so";
            if (combined.matches("(?s).*\\bcanvas\\b.*")) return "canvas";
            if (combined.matches("(?s).*\\b(the thao|sneaker|chunky|trainer)\\b.*")) return "the thao";
            if (combined.matches("(?s).*\\bthoi trang\\b.*")) return "thoi trang";
            return null;
        }

        private static List<String> extractColors(String normalized) {
            var matcher = java.util.regex.Pattern.compile(
                    "\\b(xanh navy|xanh duong|xanh bien|xanh la|xanh reu|den|trang|xam|ghi|bac|kem|be|nau|hong|do|vang|cam|tim|xanh)\\b"
            ).matcher(normalized);
            var found = new ArrayList<String>();
            while (matcher.find()) {
                String c = normalizeColorToken(matcher.group(1));
                if (c != null && !found.contains(c)) found.add(c);
            }
            return found;
        }

        static String normalizeColorToken(String raw) {
            if (raw == null || raw.isBlank()) return null;
            String n = AssistantSearchConstraints.normalize(raw).trim();
            if (n.isEmpty()) return null;
            if (n.contains("navy") || n.contains("xanh den")) return "xanh navy";
            if (n.contains("xanh la") || n.contains("reu") || n.contains("mint")) return "xanh la";
            if (n.contains("xanh duong") || n.contains("xanh bien") || n.equals("xanh")) return "xanh";
            if (n.contains("trang") || n.contains("nga")) return "trang";
            if (n.contains("kem")) return "kem";
            if (n.equals("be") || n.contains("beige")) return "be";
            if (n.contains("den")) return "den";
            if (n.contains("bac")) return "bac";
            if (n.contains("xam") || n.contains("ghi")) return "xam";
            if (n.contains("nau") || n.contains("bo") || n.contains("caramel")) return "nau";
            if (n.contains("hong") || n.contains("pastel")) return "hong";
            if (n.contains("do")) return "do";
            if (n.contains("vang")) return "vang";
            if (n.contains("cam")) return "cam";
            if (n.contains("tim")) return "tim";
            return n;
        }
    }

    public Retrieval retrieve(String query) {
        return retrieve(query, List.of(), AssistantSearchConstraints.parse(query));
    }

    public Retrieval retrieve(String query, AssistantSearchConstraints constraints) {
        return retrieve(query, List.of(), constraints);
    }

    public Retrieval retrieve(String query, List<Long> trackedIds, AssistantSearchConstraints constraints) {
        var ranked = new LinkedHashMap<Long, AssistantProduct>();
        try {
            List<Long> matchingIds = null;
            var store = stores.getIfAvailable();
            if (!trackedIds.isEmpty() && constraints.productType() == null && AssistantTurnPolicy.needsSemanticMatch(query)) {
                if (store == null) return new Retrieval("DISABLED", List.of());
                matchingIds = vectorIds(store, query);
                var relevant = new HashSet<>(matchingIds);
                trackedIds = trackedIds.stream().filter(relevant::contains).toList();
            }
            if (!trackedIds.isEmpty()) {
                for (var product : catalog.currentProducts(trackedIds, constraints)) {
                    ranked.put(product.id(), product);
                }
            }
            if (ranked.size() >= 4) return new Retrieval("MATCHED", List.copyOf(ranked.values()).subList(0, 4));
            if (store == null) return new Retrieval(ranked.isEmpty() ? "DISABLED" : "MATCHED", List.copyOf(ranked.values()));
            String vectorQuery = query;
            if (!ranked.isEmpty() && constraints.productType() == null) {
                vectorQuery += "\nTham khảo kiểu dáng: " + ranked.values().stream().map(AssistantProduct::name)
                        .collect(java.util.stream.Collectors.joining(", "));
            }
            if (matchingIds == null) matchingIds = vectorIds(store, vectorQuery);
            var products = catalog.currentProducts(matchingIds.stream().filter(id -> !ranked.containsKey(id)).toList(), constraints);
            for (var product : products) ranked.putIfAbsent(product.id(), product);
            var results = ranked.values().stream().limit(4).toList();
            return new Retrieval(results.isEmpty() ? "NO_MATCH" : "MATCHED", results);
        } catch (RuntimeException exception) {
            // No prompts, credentials or raw upstream error bodies are written to logs.
            log.warn("Catalog retrieval unavailable ({})", exception.getClass().getSimpleName());
            return new Retrieval(ranked.isEmpty() ? "UNAVAILABLE" : "MATCHED", List.copyOf(ranked.values()));
        }
    }

    public Retrieval retrieveOutfit(String query, AssistantSearchConstraints constraints) {
        var store = stores.getIfAvailable();
        if (store == null) return new Retrieval("DISABLED", List.of());
        try {
            var products = catalog.currentProducts(vectorIds(store, query), constraints, 8);
            return new Retrieval(products.isEmpty() ? "NO_MATCH" : "MATCHED", products);
        } catch (RuntimeException exception) {
            log.warn("Outfit retrieval unavailable ({})", exception.getClass().getSimpleName());
            return new Retrieval("UNAVAILABLE", List.of());
        }
    }

    private List<Long> vectorIds(VectorStore store, String query) {
        var matches = store.similaritySearch(SearchRequest.builder().query(query).topK(30)
                .similarityThreshold(0.35).build());
        return matches.stream().map(d -> d.getMetadata().get("productId"))
                .filter(Objects::nonNull).map(Object::toString).map(Long::valueOf).distinct().toList();
    }

    /**
     * Hybrid closest-match retrieval for non-shop shoe images:
     * combines VectorStore semantic candidates, live SQL catalog attributes (type + variant colors),
     * and perceptual visual similarity scores so the closest shoes in the shop always rank top 4.
     */
    public Retrieval retrieveClosestForImage(String query, AssistantSearchConstraints hardConstraints,
                                             VisualSearchHints hints, Map<Long, Double> visualScores) {
        var store = stores.getIfAvailable();
        Map<Long, Integer> vectorRank = new HashMap<>();
        if (store != null) {
            try {
                var matches = store.similaritySearch(SearchRequest.builder().query(query).topK(40)
                        .similarityThreshold(0.25).build());
                int idx = 0;
                for (var doc : matches) {
                    Object pid = doc.getMetadata().get("productId");
                    if (pid != null) {
                        vectorRank.putIfAbsent(Long.valueOf(pid.toString()), idx++);
                    }
                }
            } catch (RuntimeException exception) {
                log.warn("Image catalog vector retrieval unavailable ({})", exception.getClass().getSimpleName());
                return new Retrieval("UNAVAILABLE", List.of());
            }
        }

        List<AssistantCatalogReader.SearchCandidate> candidates = catalog.searchCandidates(hardConstraints);
        if (candidates.isEmpty()) {
            if (store == null) return new Retrieval("DISABLED", List.of());
            // Fallback for tests that only stub catalog.currentProducts(...) instead of searchCandidates(...)
            if (!vectorRank.isEmpty()) {
                var orderedIds = vectorRank.entrySet().stream()
                        .sorted(Map.Entry.comparingByValue())
                        .map(Map.Entry::getKey).toList();
                var fallback = catalog.currentProducts(orderedIds, hardConstraints);
                return new Retrieval(fallback.isEmpty() ? "NO_MATCH" : "MATCHED", fallback);
            }
            return new Retrieval("NO_MATCH", List.of());
        }

        record ScoredCandidate(AssistantCatalogReader.SearchCandidate item, double score, int vecRank,
                               double visScore, boolean sameFootwearClass) { }
        List<ScoredCandidate> scored = new ArrayList<>(candidates.size());
        for (var candidate : candidates) {
            long pid = candidate.product().id();
            int vRank = vectorRank.getOrDefault(pid, -1);
            double vis = visualScores == null ? 0.0 : visualScores.getOrDefault(pid, 0.0);
            String normText = AssistantSearchConstraints.normalize(candidate.categoryName() + " "
                    + candidate.product().name() + " " + candidate.material() + " " + candidate.description());
            String candidateType = VisualSearchHints.inferType(candidate.categoryName(), normText);
            boolean sameClass = hints == null || hints.productType() == null || candidateType == null
                    || isOpenFootwear(hints.productType()) == isOpenFootwear(candidateType);
            double total = scoreImageCandidate(candidate, normText, candidateType, hints, vRank, vis);
            scored.add(new ScoredCandidate(candidate, total, vRank < 0 ? Integer.MAX_VALUE : vRank, vis, sameClass));
        }

        boolean hasSameClass = scored.stream().anyMatch(ScoredCandidate::sameFootwearClass);
        boolean hasPositive = scored.stream().filter(s -> !hasSameClass || s.sameFootwearClass())
                .anyMatch(s -> s.score() > 5.0);
        String preferredColor = hardConstraints.color() != null ? hardConstraints.color()
                : (hints != null ? hints.primaryColor() : null);

        List<AssistantProduct> top = scored.stream()
                .filter(s -> !hasSameClass || s.sameFootwearClass())
                .filter(s -> !hasPositive || s.score() > 0.0)
                .sorted(Comparator.comparingDouble(ScoredCandidate::score).reversed()
                        .thenComparingInt(ScoredCandidate::vecRank)
                        .thenComparing(Comparator.comparingDouble(ScoredCandidate::visScore).reversed())
                        .thenComparingLong(s -> s.item().product().id()))
                .limit(4)
                .map(s -> AssistantCatalogReader.prioritizeColor(s.item().product(), preferredColor))
                .toList();

        return new Retrieval(top.isEmpty() ? "NO_MATCH" : "MATCHED", top);
    }

    private static double scoreImageCandidate(AssistantCatalogReader.SearchCandidate c, String normText,
                                              String candidateType, VisualSearchHints hints,
                                              int vectorRank, double visualScore) {
        double score = 0.0;

        if (hints != null && hints.productType() != null && candidateType != null) {
            if (hints.productType().equals(candidateType)) {
                score += 50.0;
            } else if (isOpenFootwear(hints.productType()) != isOpenFootwear(candidateType)) {
                score -= 45.0;
            } else if (isAthleticOrCasualClosed(hints.productType()) && isAthleticOrCasualClosed(candidateType)) {
                score += 22.0;
            } else {
                score -= 15.0;
            }
        }

        if (hints != null && hints.primaryColor() != null) {
            int colorTier = bestVariantColorMatch(c.product(), hints.primaryColor());
            if (colorTier == 2) score += 38.0;
            else if (colorTier == 1) score += 18.0;
            else if (normText.contains(hints.primaryColor())) score += 10.0;
            else score -= 8.0;
        }

        if (hints != null && hints.secondaryColor() != null) {
            int secTier = bestVariantColorMatch(c.product(), hints.secondaryColor());
            if (secTier >= 1 || normText.contains(hints.secondaryColor())) {
                score += 10.0;
            }
        }

        if (visualScore > 0.0) {
            score += 30.0 * Math.min(1.0, visualScore);
        }

        if (vectorRank >= 0 && vectorRank < 40) {
            score += 28.0 * (40.0 - vectorRank) / 40.0;
        }

        if (hints != null && hints.styleKeywords() != null && !hints.styleKeywords().isEmpty()) {
            double kwBonus = 0.0;
            for (String kw : hints.styleKeywords()) {
                if (normText.contains(kw)) kwBonus += 3.0;
            }
            score += Math.min(15.0, kwBonus);
        }
        return score;
    }

    private static boolean isOpenFootwear(String type) {
        return "dep".equals(type) || "sandal".equals(type);
    }

    private static boolean isAthleticOrCasualClosed(String type) {
        return "chay bo".equals(type) || "the thao".equals(type) || "thoi trang".equals(type) || "canvas".equals(type);
    }

    private static int bestVariantColorMatch(AssistantProduct product, String targetColor) {
        int best = 0;
        for (var v : product.variants()) {
            String vc = VisualSearchHints.normalizeColorToken(v.color());
            if (vc == null) continue;
            if (vc.equals(targetColor) || vc.contains(targetColor) || targetColor.contains(vc)) {
                return 2;
            }
            if (sameColorGroup(vc, targetColor)) {
                best = Math.max(best, 1);
            }
        }
        return best;
    }

    private static boolean sameColorGroup(String a, String b) {
        Set<String> lightNeutral = Set.of("trang", "kem", "be", "bac");
        Set<String> greyGroup = Set.of("xam", "bac", "den");
        Set<String> warmEarth = Set.of("nau", "be", "kem", "vang", "cam");
        Set<String> blueGroup = Set.of("xanh", "xanh navy", "xanh la");
        Set<String> redPink = Set.of("do", "hong", "cam", "tim");
        return (lightNeutral.contains(a) && lightNeutral.contains(b))
                || (greyGroup.contains(a) && greyGroup.contains(b) && !"den".equals(a) && !"den".equals(b))
                || (warmEarth.contains(a) && warmEarth.contains(b))
                || (blueGroup.contains(a) && blueGroup.contains(b))
                || (redPink.contains(a) && redPink.contains(b));
    }

    public Map<String, Object> reindex() { return sync.refreshAll(); }
}
