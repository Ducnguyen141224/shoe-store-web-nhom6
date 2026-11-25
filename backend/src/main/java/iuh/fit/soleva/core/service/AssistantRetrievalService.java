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

    public Map<String, Object> reindex() { return sync.refreshAll(); }
}
