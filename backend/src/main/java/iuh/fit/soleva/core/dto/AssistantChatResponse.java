package iuh.fit.soleva.core.dto;

import java.util.List;

public record AssistantChatResponse(String reply, List<AssistantProduct> products, String retrievalStatus,
                                    AssistantCartProposal cartProposal, String understandingStatus,
                                    AssistantOrderSelection orderSelection, String activeOrderSelectionId, long revision,
                                    AssistantComparison comparison, AssistantOutfit outfit) {
    public AssistantChatResponse(String reply, List<AssistantProduct> products, String retrievalStatus,
                                 AssistantCartProposal cartProposal, String understandingStatus,
                                 AssistantOrderSelection orderSelection, String activeOrderSelectionId, long revision, AssistantComparison comparison) {
        this(reply, products, retrievalStatus, cartProposal, understandingStatus, orderSelection, activeOrderSelectionId, revision, comparison, null);
    }
    public AssistantChatResponse(String reply, List<AssistantProduct> products, String retrievalStatus,
                                 AssistantCartProposal cartProposal, String understandingStatus,
                                 AssistantOrderSelection orderSelection, String activeOrderSelectionId, long revision) {
        this(reply, products, retrievalStatus, cartProposal, understandingStatus, orderSelection, activeOrderSelectionId, revision, null);
    }
    public AssistantChatResponse(String reply, List<AssistantProduct> products, String retrievalStatus,
                                 AssistantCartProposal cartProposal, String understandingStatus) {
        this(reply, products, retrievalStatus, cartProposal, understandingStatus, null, null, 0);
    }
    public AssistantChatResponse(String reply, List<AssistantProduct> products, String retrievalStatus) {
        this(reply, products, retrievalStatus, null, "NO_HISTORY");
    }
    public AssistantChatResponse(String reply) {
        this(reply, List.of(), "DISABLED");
    }
}
