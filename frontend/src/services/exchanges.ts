import { apiRequest } from "@/services/http";
import { json, type Page } from "@/services/catalog";

export const exchangeStatuses = { REQUESTED: "Chờ duyệt", APPROVED: "Chờ nhận hàng cũ", SHIPPING: "Đang giao hàng đổi", DELIVERY_FAILED: "Giao hàng đổi chưa thành công", REJECTED: "Đã từ chối", COMPLETED: "Khách đã nhận hàng đổi", CANCELLED: "Đã hủy / Quá hạn" } as const;
export type ExchangeStatus = keyof typeof exchangeStatuses;
export type Exchange = {
  id: string; orderId: string; orderItemId: string; userId: string; orderCode: string; customerName: string; customerEmail: string;
  productName: string; originalColor: string; originalSize: string; replacementColor: string; replacementSize: string;
  quantity: number; reason: string; status: ExchangeStatus; staffNote: string | null; restockReturned: boolean; version: number;
  createdAt: string; updatedAt: string; reserveExpiresAt: string | null;
  history: { status: ExchangeStatus; note: string; actorName: string; occurredAt: string }[];
  returnCarrier?: string | null; returnTrackingCode?: string | null; returnShippedAt?: string | null;
  outboundCarrier?: string | null; outboundTrackingCode?: string | null;
  sourceExchangeId: string | null; outboundShippedAt: string | null; receivedAt: string | null; remainingQuantity: number; receiptAutomatic: boolean;
  evidenceImages?: string[]; returnDeliveryStatus?: string | null; returnDeliveredAt?: string | null; outboundDeliveryStatus?: string | null;
};
export type ExchangeOptions = {
  eligible: boolean; remainingQuantity: number; message: string;
  variants: { id: string; color: string; size: string; stock: number }[];
  returnWarehouseName?: string | null; returnWarehousePhone?: string | null; returnWarehouseAddress?: string | null;
};
export type ExchangeHolding = { orderItemId: string; sourceExchangeId: string | null; color: string; size: string; remainingQuantity: number; receivedAt: string | null };
export const exchangesApi = {
  holdings: (orderId: string) => apiRequest<ExchangeHolding[]>(`/me/exchanges/holdings?orderId=${encodeURIComponent(orderId)}`),
  list: (admin: boolean, orderId?: string, status = "", page = 0) => apiRequest<Page<Exchange>>((admin ? "/admin" : "/me") + "/exchanges?" + new URLSearchParams({ ...(orderId ? { orderId } : {}), status, page: String(page), size: "20" })),
  options: (itemId: string, sourceExchangeId?: string) => apiRequest<ExchangeOptions>(`/me/order-items/${itemId}/exchange-options${sourceExchangeId ? `?sourceExchangeId=${encodeURIComponent(sourceExchangeId)}` : ""}`),
  create: (input: { requestKey: string; orderItemId: string; replacementVariantId: string; quantity: number; reason: string; sourceExchangeId?: string; evidenceImages: string[] }) =>
    json<Exchange>("/me/exchanges", input),
  cancel: (exchange: Exchange) => json<Exchange>(`/me/exchanges/${exchange.id}/cancel`, { version: exchange.version }),
  received: (exchange: Exchange) => json<Exchange>(`/me/exchanges/${exchange.id}/received`, { version: exchange.version }),
  submitShipment: (id: string, carrier: string, trackingCode: string, version: number) => json<Exchange>(
    `/me/exchanges/${id}/shipment`, { carrier: carrier.trim(), trackingCode: trackingCode.trim(), version }),
  confirmReturnReceived: (id: string, receivedReturned: boolean, restockReturned: boolean, note: string, version: number) => json<Exchange>(
    `/admin/exchanges/${id}/confirm-return`, { receivedReturned, restockReturned, note: note.trim(), version }),
  confirmOutboundPickup: (id: string, version: number, note = "") => json<Exchange>(
    `/admin/exchanges/${id}/confirm-pickup`, { note: note.trim(), version }),
  confirmOutboundDelivered: (id: string, version: number, note = "") => json<Exchange>(
    `/admin/exchanges/${id}/confirm-delivered`, { note: note.trim(), version }),
  process: (exchange: Exchange, status: string, note: string, restockReturned: boolean, receivedReturned: boolean, outboundCarrier?: string, outboundTrackingCode?: string) =>
    json<Exchange>(`/admin/exchanges/${exchange.id}/process`, {
      status, note, restockReturned, receivedReturned, version: exchange.version,
      ...(outboundCarrier?.trim() ? { outboundCarrier: outboundCarrier.trim() } : {}),
      ...(outboundTrackingCode?.trim() ? { outboundTrackingCode: outboundTrackingCode.trim() } : {}),
    }),
};
