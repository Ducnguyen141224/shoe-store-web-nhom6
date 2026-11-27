import { apiRequest } from "@/services/http";

export type AssistantMessage = {
    role: "user" | "assistant";
    content: string;
};

export type AssistantChatRequest = {
    message: string;
    history: ReadonlyArray<AssistantMessage>;
    signal: AbortSignal;
    revision?: number;
    image?: File;
    outfitImageId?: string;
};

export const ASSISTANT_IMAGE_ACCEPT = "image/jpeg,image/png,image/webp";
export const ASSISTANT_IMAGE_MAX_BYTES = 8 * 1024 * 1024;

export function validateAssistantImage(file: File): string | null {
    const allowedTypes = ASSISTANT_IMAGE_ACCEPT.split(",");
    if (file.type) {
        if (!allowedTypes.includes(file.type)) return "Chỉ nhận ảnh JPEG, PNG hoặc WebP.";
    } else if (!/\.(jpe?g|jfif|png|webp)$/i.test(file.name)) {
        return "Chỉ nhận ảnh JPEG, PNG hoặc WebP.";
    }
    if (!file.size) return "Ảnh đang trống. Bạn chọn ảnh khác nhé.";
    if (file.size > ASSISTANT_IMAGE_MAX_BYTES) return "Mỗi ảnh tối đa 8 MB. Bạn chọn ảnh nhỏ hơn nhé.";
    return null;
}

export type AssistantProduct = {
    id: number; name: string; slug: string; price: string | number | null;
    variants: { color: string; size: string; quantity: number }[];
};

export type AssistantComparison = {
    products: (AssistantProduct & {
        category: string;
        material: string | null;
        description: string | null;
        gender: string;
        limitations: string[];
    })[];
    needs: {
        purpose: string | null;
        minPrice?: string | number | null;
        maxPrice: string | number | null;
        color: string | null;
        size: string | null;
        gender: string | null;
        unlimitedBudget: boolean;
    };
    questions: string[];
    notices: string[];
};

export type AssistantChatResponse = {
    reply: string;
    products: AssistantProduct[];
    retrievalStatus: "NOT_SEARCHED" | "DISABLED" | "UNAVAILABLE" | "NO_MATCH" | "MATCHED";
    cartProposal?: { productId: number; variantId: number; name: string; color: string; size: string; quantity: number; unitPrice: string | number } | null;
    understandingStatus?: "AVAILABLE" | "NO_HISTORY" | "UNAVAILABLE";
    orderSelection?: AssistantOrderSelection | null;
    activeOrderSelectionId?: string | null;
    revision: number;
    comparison?: AssistantComparison | null;
    outfit?: AssistantOutfit | null;
};

export type AssistantOutfit = {
    stylingPreference?: "ELEGANT" | "SPORTY" | "ANY" | null;
    profile: { description: string; garments: { name: string; color: string }[]; style: string };
    needs: AssistantComparison["needs"];
    suggestions: { product: AssistantComparison["products"][number]; color: string; size: string; reason: string; evidence: string[] }[];
    questions: string[];
    notices: string[];
    retrievalStatus: string;
};

export type AssistantOrderSelection = {
    id: string;
    product: NonNullable<AssistantChatResponse["cartProposal"]>;
};
export type AssistantStoredMessage = AssistantMessage & {
    id: string;
    products?: AssistantProduct[];
    cartProposal?: AssistantChatResponse["cartProposal"];
    orderSelection?: AssistantOrderSelection | null;
    comparison?: AssistantComparison | null;
    outfit?: AssistantOutfit | null;
    outfitImageId?: string | null;
};
export type AssistantConversation = {
    id: string;
    revision: number;
    messages: AssistantStoredMessage[];
    latestProducts: AssistantProduct[];
    orderSelection: AssistantOrderSelection | null;
    before: string | null;
    hasMore: boolean;
    historyReady: boolean;
};
export type AssistantConversationSummary = { id: string; title: string; createdAt: string; updatedAt: string; messageCount: number };
export type AssistantOrderDelivery = {
    selectionId: string; recipientName: string; recipientEmail: string; recipientPhone: string;
    shippingAddress: string; customerNote: string; couponCode: string;
};
export type AssistantOrderDraft = {
    id: string; selectionId: string; product: AssistantOrderSelection["product"];
    status: "PREPARED" | "EXPIRED" | "CONFIRMED";
    expiresAt: string; subtotal: string | number; discountAmount: string | number;
    shippingFee: string | number; totalAmount: string | number; delivery: AssistantOrderDelivery;
    orderId: string | null; orderCode: string | null; revision: number;
};

export const loadAssistantConversation = (signal?: AbortSignal) =>
    apiRequest<AssistantConversation>("/assistant/history/current", { signal });
export const resetAssistantConversation = () =>
    apiRequest<AssistantConversation>("/assistant/history/conversations", { method: "POST" });
export const listAssistantConversations = (signal?: AbortSignal) =>
    apiRequest<AssistantConversationSummary[]>("/assistant/history/conversations", { signal });
export const activateAssistantConversation = (id: string) =>
    apiRequest<AssistantConversation>(`/assistant/history/conversations/${encodeURIComponent(id)}/activate`, { method: "POST" });
export const deleteAssistantConversation = (id: string) =>
    apiRequest<AssistantConversation>(`/assistant/history/conversations/${encodeURIComponent(id)}`, { method: "DELETE" });
export const loadOlderAssistantMessages = (id: string, before: string) =>
    apiRequest<{ messages: AssistantStoredMessage[]; before: string | null; hasMore: boolean }>(`/assistant/history/conversations/${encodeURIComponent(id)}/messages?before=${encodeURIComponent(before)}`);

export const uploadAssistantOutfitImage = (file: File, signal?: AbortSignal) => {
    const body = new FormData(); body.append("file", file);
    return apiRequest<{ key: string; contentType: string; width: number; height: number }>("/assistant/outfit-images", { method: "POST", body, signal });
};
export const loadAssistantOrderDraft = async (signal?: AbortSignal): Promise<AssistantOrderDraft | null> => {
    // Accept the old backend's empty 200 as well as 204 and a JSON null response.
    const draft = await apiRequest<AssistantOrderDraft | null | undefined>("/assistant/orders/draft", { signal }, { allowEmptyResponse: true });
    return draft ?? null;
};
export const prepareAssistantOrder = (delivery: AssistantOrderDelivery) =>
    apiRequest<AssistantOrderDraft>("/assistant/orders/draft", { method: "POST", body: JSON.stringify(delivery) });
export const confirmAssistantOrder = (id: string) =>
    apiRequest<AssistantOrderDraft>(`/assistant/orders/${encodeURIComponent(id)}/confirm`, {
        method: "POST", body: JSON.stringify({ confirmed: true }),
    });

export async function sendAssistantMessage(
    request: AssistantChatRequest,
): Promise<AssistantChatResponse> {
    let body: BodyInit;
    if (request.image) {
        const error = validateAssistantImage(request.image);
        if (error) throw new Error(error);
        const form = new FormData();
        form.append("image", request.image);
        form.append("message", request.message);
        if (request.revision !== undefined) form.append("revision", String(request.revision));
        body = form;
    } else {
        body = JSON.stringify({ message: request.message, revision: request.revision, outfitImageId: request.outfitImageId });
    }
    const response = await apiRequest<AssistantChatResponse>(
        request.image ? "/assistant/search/image" : "/assistant/chat",
        {
            method: "POST",
            signal: request.signal,
            body,
        },
    );

    if (!response.reply?.trim()) {
        throw new Error("Trợ lý chưa trả về câu trả lời. Bạn thử lại nhé.");
    }

    return response;
}
