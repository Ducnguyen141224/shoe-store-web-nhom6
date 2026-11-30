import { apiRequest } from "@/services/http";

export type AfterSalesDashboard = {
  cancelledOrders: number;
  exchanges: { total: number; waiting: number; completed: number };
  returns: { total: number; waiting: number; completed: number };
  refundedAmount: string;
  pending: Record<"cancellations" | "exchanges" | "returns" | "refunds", number>;
  pendingRefundAmount: string;
  recentRequests: { id: string; type: "CANCEL" | "EXCHANGE" | "RETURN" | "REFUND";
    orderId: string; orderCode: string; reason: string; status: string; amount: string | null; createdAt: string }[];
};
export function getAfterSalesDashboard(startDate: string, endDate: string) {
  return apiRequest<AfterSalesDashboard>("/reports/dashboard/after-sales?" + new URLSearchParams({ startDate, endDate }));
}
