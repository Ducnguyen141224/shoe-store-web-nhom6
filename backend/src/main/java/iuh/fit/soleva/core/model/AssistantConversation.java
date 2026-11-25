package iuh.fit.soleva.core.model;

import iuh.fit.soleva.core.dto.*;
import java.util.*;

/** Server-owned history; neither model tool arguments nor client history may overwrite it. */
public record AssistantConversation(List<Entry> messages, List<AssistantProduct> latestProducts,
                                    AssistantOrderSelection orderSelection, String pendingDraftId) {
    public record Entry(String id, String role, String content, List<AssistantProduct> products,
                        AssistantCartProposal cartProposal, AssistantOrderSelection orderSelection, AssistantComparison comparison,
                        AssistantOutfit outfit) {
        public Entry(String id, String role, String content, List<AssistantProduct> products,
                     AssistantCartProposal cartProposal, AssistantOrderSelection orderSelection, AssistantComparison comparison) {
            this(id, role, content, products, cartProposal, orderSelection, comparison, null);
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
        var entries = new ArrayList<>(messages);
        entries.add(new Entry(UUID.randomUUID().toString(), "user", question, List.of(), null, null));
        entries.add(new Entry(UUID.randomUUID().toString(), "assistant", answer.reply(), answer.products(),
                answer.cartProposal(), answer.orderSelection(), answer.comparison(), answer.outfit()));
        return new AssistantConversation(List.copyOf(entries.subList(Math.max(0, entries.size()-20), entries.size())),
                List.copyOf(results), selection, draftId);
    }

    public AssistantConversation withDraft(String id) {
        return new AssistantConversation(messages, latestProducts, orderSelection, id);
    }
}
