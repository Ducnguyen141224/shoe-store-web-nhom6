package iuh.fit.soleva.core.model;

import iuh.fit.soleva.core.dto.AssistantCartProposal;
import iuh.fit.soleva.core.dto.AssistantChatResponse;
import iuh.fit.soleva.core.dto.AssistantOrderSelection;
import iuh.fit.soleva.core.dto.AssistantProduct;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record AssistantConversation(
        List<Entry> messages,
        List<AssistantProduct> latestProducts,
        AssistantOrderSelection orderSelection,
        String pendingDraftId
) {
    private static final int MAX_MESSAGES = 20;

    public static AssistantConversation empty() {
        return new AssistantConversation(List.of(), List.of(), null, null);
    }

    public AssistantConversation append(String question, AssistantChatResponse answer,
                                        List<AssistantProduct> results, AssistantOrderSelection selection,
                                        String draftId) {
        List<Entry> updatedMessages = new ArrayList<>(messages);

        Entry userMessage = new Entry(
                UUID.randomUUID().toString(), "user", question,
                List.of(), null, null);

        Entry assistantMessage = new Entry(
                UUID.randomUUID().toString(), "assistant", answer.reply(),
                answer.products(), answer.cartProposal(), answer.orderSelection());

        updatedMessages.add(userMessage);
        updatedMessages.add(assistantMessage);

        while (updatedMessages.size() > MAX_MESSAGES) {
            updatedMessages.remove(0);
        }

        List<Entry> recentMessages = List.copyOf(updatedMessages);
        List<AssistantProduct> latestResults = List.copyOf(results);
        return new AssistantConversation(recentMessages, latestResults, selection, draftId);
    }

    public AssistantConversation withDraft(String draftId) {
        return new AssistantConversation(messages, latestProducts, orderSelection, draftId);
    }

    public record Entry(
            String id,
            String role,
            String content,
            List<AssistantProduct> products,
            AssistantCartProposal cartProposal,
            AssistantOrderSelection orderSelection
    ) {
    }
}
