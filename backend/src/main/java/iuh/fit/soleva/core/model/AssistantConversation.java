package iuh.fit.soleva.core.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import iuh.fit.soleva.core.dto.*;
import java.util.*;

/** Server-owned history; neither model tool arguments nor client history may overwrite it. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AssistantConversation(List<Entry> messages, List<AssistantProduct> latestProducts,
                                    AssistantOrderSelection orderSelection, String pendingDraftId) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entry(String id, String role, String content, List<AssistantProduct> products,
                        AssistantCartProposal cartProposal, AssistantOrderSelection orderSelection, AssistantComparison comparison,
                        AssistantOutfit outfit, String outfitImageId) {
        public Entry(String id, String role, String content, List<AssistantProduct> products,
                     AssistantCartProposal cartProposal, AssistantOrderSelection orderSelection, AssistantComparison comparison) {
            this(id, role, content, products, cartProposal, orderSelection, comparison, null, null);
        }
        public Entry(String id, String role, String content, List<AssistantProduct> products,
                     AssistantCartProposal cartProposal, AssistantOrderSelection orderSelection) {
            this(id, role, content, products, cartProposal, orderSelection, null);
        }
    }

    public static AssistantConversation empty() {
        return new AssistantConversation(List.of(), List.of(), null, null);
    }

    public AssistantConversation append(String question, AssistantChatResponse answer,
                                        List<AssistantProduct> results, AssistantOrderSelection selection,
                                        String draftId) {
        return append(question, answer, results, selection, draftId, null);
    }

    public AssistantConversation append(String question, AssistantChatResponse answer,
                                        List<AssistantProduct> results, AssistantOrderSelection selection,
                                        String draftId, String outfitImageId) {
        var entries = new ArrayList<>(messages);
        entries.add(new Entry(UUID.randomUUID().toString(), "user", question, List.of(), null, null, null, null, outfitImageId));
        entries.add(new Entry(UUID.randomUUID().toString(), "assistant", answer.reply(), answer.products(),
                answer.cartProposal(), answer.orderSelection(), answer.comparison(), answer.outfit(), null));
        return new AssistantConversation(List.copyOf(entries.subList(Math.max(0, entries.size()-20), entries.size())),
                List.copyOf(results), selection, draftId);
    }

    public AssistantConversation withDraft(String id) {
        return new AssistantConversation(messages, latestProducts, orderSelection, id);
    }
}
