import { apiRequest } from "@/services/http";
import { json, type Page } from "@/services/catalog";

export const exchangeStatuses = { REQUESTED: "Chờ duyệt", APPROVED: "Đã duyệt, chờ nhận hàng", REJECTED: "Đã từ chối", COMPLETED: "Đã đổi hàng", CANCELLED: "Đã hủy / Quá hạn" } as const;
export type ExchangeStatus = keyof typeof exchangeStatuses;
export type Exchange = {
  id: string; orderId: string; orderItemId: string; userId: string; orderCode: string; customerName: string; customerEmail: string;
  productName: string; originalColor: string; originalSize: string; replacementColor: string; replacementSize: string;
  quantity: number; reason: string; status: ExchangeStatus; staffNote: string | null; restockReturned: boolean; version: number;
  createdAt: string; updatedAt: string; reserveExpiresAt: string | null;
  history: { status: ExchangeStatus; note: string; actorName: string; occurredAt: string }[];
};
export type ExchangeOptions = { eligible: boolean; remainingQuantity: number; message: string; variants: { id: string; color: string; size: string; stock: number }[] };
export const exchangesApi = {
  list: (admin: boolean, orderId?: string, status = "", page = 0) => apiRequest<Page<Exchange>>((admin ? "/admin" : "/me") + "/exchanges?" + new URLSearchParams({ ...(orderId ? { orderId } : {}), status, page: String(page), size: "20" })),
  options: (itemId: string) => apiRequest<ExchangeOptions>(`/me/order-items/${itemId}/exchange-options`),
  create: (input: { requestKey: string; orderItemId: string; replacementVariantId: string; quantity: number; reason: string }) => json<Exchange>("/me/exchanges", input),
  cancel: (exchange: Exchange) => json<Exchange>(`/me/exchanges/${exchange.id}/cancel`, { version: exchange.version }),
  process: (exchange: Exchange, status: string, note: string, restockReturned: boolean, receivedReturned: boolean) => json<Exchange>(`/admin/exchanges/${exchange.id}/process`, { status, note, restockReturned, receivedReturned, version: exchange.version }),
  quickComplete: (exchange: Exchange, note: string, restockReturned: boolean, receivedReturned: boolean) => json<Exchange>(`/admin/exchanges/${exchange.id}/quick-complete`, { note, restockReturned, receivedReturned, version: exchange.version }),
};
