import { apiRequest } from "@/services/http";
import { json, type Page } from "@/services/catalog";
import type { RefundSummary } from "@/services/refunds";

export const requestStatuses = { REQUESTED: "Chờ duyệt", APPROVED: "Đã duyệt, chờ nhận hàng", REJECTED: "Đã từ chối", COMPLETED: "Đã xử lý", CANCELLED: "Khách đã rút yêu cầu" } as const;
export type RequestStatus = keyof typeof requestStatuses;
export type RequestType = "CANCEL" | "RETURN";
export type AfterSalesRequest = {
  id: string; type: RequestType; orderId: string; orderCode: string; customerName: string; customerEmail: string;
  orderItemId: string | null; productName: string | null; color: string | null; size: string | null; quantity: number | null;
  reason: string; status: RequestStatus; refundAmount: string; refundId: string | null; refundStatus: string | null;
  staffNote: string | null; restockReturned: boolean; version: number; createdAt: string;
  history: { status: RequestStatus; note: string; actorName: string; occurredAt: string }[];
};
export type AfterSalesOptions = {
  cancellationEligible: boolean; cancellationRequiresApproval: boolean; cancellationMessage: string; returnEligible: boolean; returnMessage: string;
  lines: { id: string; productName: string; color: string; size: string; remainingQuantity: number }[];
};
export type RefundRow = RefundSummary & {
  id: string; orderId: string; orderCode: string; customerName: string; customerEmail: string; paymentId: string;
  amount: string; status: "PENDING" | "COMPLETED" | "FAILED"; reason: string; reference: string | null; createdAt: string;
};
export type RequestInput = { requestKey: string; type: RequestType; orderId: string; orderItemId?: string; quantity?: number; reason: string };
export const afterSalesApi = {
  options: (orderId: string) => apiRequest<AfterSalesOptions>(`/me/orders/${orderId}/after-sales-options`),
  list: (operator: boolean, orderId?: string, type = "", status = "", page = 0) => apiRequest<Page<AfterSalesRequest>>(
    `${operator ? "/admin" : "/me"}/after-sales?` + new URLSearchParams({ ...(orderId ? { orderId } : {}), type, status, page: String(page), size: "20" })),
  create: (input: RequestInput) => json<AfterSalesRequest>("/me/after-sales", {
    requestKey: input.requestKey, type: input.type, orderId: input.orderId, reason: input.reason,
    ...(input.type === "RETURN" ? { orderItemId: input.orderItemId, quantity: input.quantity } : {}),
  }),
  withdraw: (request: AfterSalesRequest) => json<AfterSalesRequest>(`/me/after-sales/${request.id}/withdraw`, { version: request.version }),
  process: (request: AfterSalesRequest, status: string, note: string, receivedReturned: boolean, restockReturned: boolean) =>
    json<AfterSalesRequest>(`/admin/after-sales/${request.id}/process`, { status, note, receivedReturned, restockReturned, version: request.version }),
  refunds: (status = "PENDING", page = 0) => apiRequest<Page<RefundRow>>("/admin/after-sales/refunds?" + new URLSearchParams({ status, page: String(page), size: "20" })),
};
