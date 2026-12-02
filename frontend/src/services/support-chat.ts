import { apiRequest, apiResourceUrl } from "@/services/http";

export type SupportSenderRole = "CUSTOMER" | "ADMIN";

export type SupportProductAttachment = {
  id: number | null;
  name: string;
  slug: string | null;
  price: number | string | null;
  imageUrl: string | null;
};

export type SupportChatMessage = {
  id: number;
  conversationId: number;
  senderId: number;
  senderName: string;
  senderRole: SupportSenderRole;
  content: string;
  product: SupportProductAttachment | null;
  createdAt: string;
  readAt: string | null;
};

export type SupportConversationSummary = {
  id: number;
  customerId: number;
  customerName: string;
  customerEmail: string;
  customerPhone: string | null;
  lastMessagePreview: string | null;
  lastSenderRole: SupportSenderRole | null;
  lastMessageAt: string | null;
  unreadForAdmin: number;
  unreadForCustomer: number;
};

export type CustomerSupportThread = {
  conversationId: number | null;
  unreadCount: number;
  messages: SupportChatMessage[];
};

export type AdminConversationDetail = {
  conversation: SupportConversationSummary;
  messages: SupportChatMessage[];
};

export type CustomerUnreadCount = {
  unreadCount: number;
};

export type AdminUnreadCount = {
  unreadCount: number;
  unreadConversations: number;
};

export type SupportStreamEvent = {
  type: "message" | "read";
  conversationId: number;
  conversation: SupportConversationSummary | null;
  message: SupportChatMessage | null;
};

export type SupportStreamStatus = "connecting" | "live" | "reconnecting";

export type SupportProductDraft = {
  id: number;
  name: string;
  slug: string;
  price: number;
  imageUrl?: string;
};

export const OPEN_SUPPORT_CHAT_EVENT = "soleva:open-support-chat";

export function openSupportChatWithProduct(product: SupportProductDraft) {
  window.dispatchEvent(new CustomEvent<SupportProductDraft>(OPEN_SUPPORT_CHAT_EVENT, { detail: product }));
}

export function getCustomerSupportThread(limit = 100) {
  return apiRequest<CustomerSupportThread>(`/me/support-chat?limit=${limit}`);
}

export function getCustomerSupportUnreadCount() {
  return apiRequest<CustomerUnreadCount>("/me/support-chat/unread-count");
}

export function sendCustomerSupportMessage(content: string, productId?: number | null) {
  return apiRequest<SupportChatMessage>("/me/support-chat/messages", {
    method: "POST",
    body: JSON.stringify({ content, productId: productId ?? null }),
  });
}

export function markCustomerSupportRead() {
  return apiRequest<SupportConversationSummary | undefined>(
    "/me/support-chat/read",
    { method: "POST" },
    { allowEmptyResponse: true },
  );
}

export function listAdminSupportConversations(query = "", unreadOnly = false) {
  const params = new URLSearchParams();
  if (query.trim()) params.set("q", query.trim());
  if (unreadOnly) params.set("unreadOnly", "true");
  const suffix = params.toString();
  return apiRequest<SupportConversationSummary[]>(`/admin/support-chat/conversations${suffix ? `?${suffix}` : ""}`);
}

export function getAdminSupportUnreadCount() {
  return apiRequest<AdminUnreadCount>("/admin/support-chat/unread-count");
}

export function getAdminSupportConversation(conversationId: number, limit = 100) {
  return apiRequest<AdminConversationDetail>(`/admin/support-chat/conversations/${conversationId}?limit=${limit}`);
}

export function sendAdminSupportMessage(conversationId: number, content: string) {
  return apiRequest<SupportChatMessage>(`/admin/support-chat/conversations/${conversationId}/messages`, {
    method: "POST",
    body: JSON.stringify({ content }),
  });
}

export function markAdminSupportRead(conversationId: number) {
  return apiRequest<SupportConversationSummary>(`/admin/support-chat/conversations/${conversationId}/read`, {
    method: "POST",
  });
}

export function subscribeSupportChatStream(
  role: SupportSenderRole,
  onEvent: (event: SupportStreamEvent) => void,
  onStatus?: (status: SupportStreamStatus) => void,
) {
  if (typeof window === "undefined" || typeof EventSource === "undefined") {
    return () => {};
  }

  onStatus?.("connecting");
  const path = role === "ADMIN" ? "/admin/support-chat/stream" : "/me/support-chat/stream";
  const source = new EventSource(apiResourceUrl(path), { withCredentials: true });

  const handleParsed = (raw: MessageEvent<string>) => {
    try {
      const parsed = JSON.parse(raw.data) as SupportStreamEvent;
      onEvent(parsed);
    } catch {
      // Ignore malformed keep-alive payloads.
    }
  };

  source.addEventListener("connected", () => onStatus?.("live"));
  source.addEventListener("message", handleParsed as EventListener);
  source.addEventListener("read", handleParsed as EventListener);
  source.onopen = () => onStatus?.("live");
  source.onerror = () => {
    if (source.readyState === EventSource.CLOSED) {
      onStatus?.("reconnecting");
    } else {
      onStatus?.("reconnecting");
    }
  };

  return () => {
    source.close();
  };
}

export function formatChatTime(iso: string | null | undefined): string {
  if (!iso) return "";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "";
  const now = new Date();
  const sameDay =
    date.getFullYear() === now.getFullYear()
    && date.getMonth() === now.getMonth()
    && date.getDate() === now.getDate();
  return sameDay
    ? new Intl.DateTimeFormat("vi-VN", { hour: "2-digit", minute: "2-digit" }).format(date)
    : new Intl.DateTimeFormat("vi-VN", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" }).format(date);
}
