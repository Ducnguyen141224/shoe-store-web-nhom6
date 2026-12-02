import { apiRequest } from "@/services/http";
import { json, type Page } from "@/services/catalog";
import type { RefundSummary } from "@/services/refunds";

export const requestStatuses = { REQUESTED: "Chờ duyệt", APPROVED: "Đã duyệt, chờ nhận hàng", REJECTED: "Đã từ chối", COMPLETED: "Đã xử lý", CANCELLED: "Khách đã rút yêu cầu" } as const;
export type RequestStatus = keyof typeof requestStatuses;
export type RequestType = "CANCEL" | "RETURN";
export const cancelRequestStatuses = { REQUESTED: "Chờ duyệt", REJECTED: "Đã từ chối", COMPLETED: "Đã hủy đơn", CANCELLED: "Khách đã rút yêu cầu" } as const;
export const returnRequestStatuses = { REQUESTED: "Chờ duyệt", APPROVED: "Đã duyệt, chờ nhận hàng", REJECTED: "Đã từ chối", COMPLETED: "Đã nhận hàng trả", CANCELLED: "Khách đã rút yêu cầu" } as const;
export const refundFilterStatuses = { PENDING: "Chờ hoàn tiền", COMPLETED: "Đã hoàn tiền" } as const;
export function afterSalesStatusLabel(type: RequestType, status: RequestStatus) {
  return (type === "CANCEL" ? cancelRequestStatuses[status as keyof typeof cancelRequestStatuses] : returnRequestStatuses[status]) ?? requestStatuses[status];
}
export type UploadedEvidence = {
  key: string; url: string; width: number; height: number; byteSize: number;
};
export type AfterSalesRequest = {
  id: string; type: RequestType; orderId: string; orderCode: string; customerName: string; customerEmail: string;
  orderItemId: string | null; productName: string | null; color: string | null; size: string | null; quantity: number | null;
  reason: string; status: RequestStatus; refundAmount: string; refundId: string | null; refundStatus: string | null;
  staffNote: string | null; restockReturned: boolean; version: number; createdAt: string;
  history: { status: RequestStatus; note: string; actorName: string; occurredAt: string }[];
  returnCarrier?: string | null; returnTrackingCode?: string | null; returnShippedAt?: string | null;
  evidenceImages?: string[]; returnDeliveryStatus?: string | null; returnDeliveredAt?: string | null;
};
export type AfterSalesOptions = {
  cancellationEligible: boolean; cancellationRequiresApproval: boolean; cancellationRequiresRefundBankAccount: boolean;
  cancellationMessage: string; returnEligible: boolean; returnMessage: string;
  lines: { id: string; productName: string; color: string; size: string; remainingQuantity: number; sourceExchangeId?: string | null }[];
  returnWarehouseName?: string | null; returnWarehousePhone?: string | null; returnWarehouseAddress?: string | null;
};
export type RefundRow = RefundSummary & {
  id: string; orderId: string; orderCode: string; customerName: string; customerEmail: string; paymentId: string;
  amount: string; status: "PENDING" | "COMPLETED" | "FAILED"; reason: string; reference: string | null; createdAt: string;
};
export type PendingCounts = {
  orders: number; paymentClaims: number; cancel: number; exchange: number; returns: number; refunds: number;
  statusCounts?: Record<"orders" | "cancel" | "exchange" | "return" | "refunds", Record<string, number>>;
};
export type RequestInput = {
  requestKey: string; type: RequestType; orderId: string; orderItemId?: string; quantity?: number; reason: string;
  bankName?: string; accountNumber?: string; accountHolder?: string; sourceExchangeId?: string | null;
  evidenceImages?: string[];
};
export const afterSalesApi = {
  options: (orderId: string) => apiRequest<AfterSalesOptions>(`/me/orders/${orderId}/after-sales-options`),
  list: (operator: boolean, orderId?: string, type = "", status = "", page = 0) => apiRequest<Page<AfterSalesRequest>>(
    `${operator ? "/admin" : "/me"}/after-sales?` + new URLSearchParams({ ...(orderId ? { orderId } : {}), type, status, page: String(page), size: "20" })),
  uploadEvidence: (file: File) => {
    const body = new FormData();
    body.append("file", file);
    return apiRequest<UploadedEvidence>("/me/after-sales/evidence-images", { method: "POST", body });
  },
  create: (input: RequestInput) => json<AfterSalesRequest>("/me/after-sales", {
    requestKey: input.requestKey, type: input.type, orderId: input.orderId, reason: input.reason,
    ...(input.type === "RETURN" ? {
      orderItemId: input.orderItemId, quantity: input.quantity, sourceExchangeId: input.sourceExchangeId ?? null,
      evidenceImages: input.evidenceImages ?? [],
    } : {}),
    ...(input.bankName ? { bankName: input.bankName, accountNumber: input.accountNumber, accountHolder: input.accountHolder } : {}),
  }),
  withdraw: (request: AfterSalesRequest) => json<AfterSalesRequest>(`/me/after-sales/${request.id}/withdraw`, { version: request.version }),
  submitShipment: (id: string, carrier: string, trackingCode: string, version: number) => json<AfterSalesRequest>(
    `/me/after-sales/${id}/shipment`, { carrier: carrier.trim(), trackingCode: trackingCode.trim(), version }),
  process: (request: AfterSalesRequest, status: string, note: string, receivedReturned: boolean, restockReturned: boolean) =>
    json<AfterSalesRequest>(`/admin/after-sales/${request.id}/process`, { status, note, receivedReturned, restockReturned, version: request.version }),
  quickComplete: (request: AfterSalesRequest, note: string, receivedReturned: boolean, restockReturned: boolean) =>
    json<AfterSalesRequest>(`/admin/after-sales/${request.id}/quick-complete`, { note, receivedReturned, restockReturned, version: request.version }),
  refunds: (status = "PENDING", page = 0) => apiRequest<Page<RefundRow>>("/admin/after-sales/refunds?" + new URLSearchParams({ status, page: String(page), size: "20" })),
  pendingCounts: () => apiRequest<PendingCounts>("/admin/after-sales/pending-counts"),
};
