import { apiClient } from "@/lib/api-client";
import type { DashboardSummary } from "@/types/report";

const API_BASE_URL = import.meta.env.VITE_API_URL || "/api/v1";

function getBaseUrl(): string {
  return API_BASE_URL.replace(/\/$/, "");
}

export const reportApi = {
  getDashboardSummary(days = 30, metric = "all", range?: { startDate: string; endDate: string }): Promise<DashboardSummary> {
    const params = new URLSearchParams({
      days: String(days),
      metric,
    });
    if (range) { params.set("startDate", range.startDate); params.set("endDate", range.endDate); }
    return apiClient<DashboardSummary>(`/reports/dashboard?${params.toString()}`);
  },

  getOrdersCsvUrl(status?: string, q = "", date = "", customerId = ""): string {
    const params = new URLSearchParams({ status: status ?? "", q, date });
    if (customerId) params.set("customerId", customerId);
    return `${getBaseUrl()}/reports/export/orders/csv?${params.toString()}`;
  },

  getCustomersCsvUrl(q = "", status = ""): string {
    return `${getBaseUrl()}/reports/export/customers/csv?` + new URLSearchParams({ q, status });
  },

  getOrderPdfUrl(orderId: number): string {
    return `${getBaseUrl()}/reports/export/orders/${orderId}/pdf`;
  },

  async downloadOrdersCsv(status?: string): Promise<void> {
    const url = this.getOrdersCsvUrl(status);
    const response = await fetch(url, { credentials: "include" });
    if (!response.ok) {
      throw new Error(`Tải CSV đơn hàng thất bại: HTTP ${response.status}`);
    }
    const blob = await response.blob();
    const blobUrl = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = blobUrl;
    link.download = "soleva-orders-report.csv";
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(blobUrl), 1000);
  },

  async downloadCustomersCsv(): Promise<void> {
    const url = this.getCustomersCsvUrl();
    const response = await fetch(url, { credentials: "include" });
    if (!response.ok) {
      throw new Error(`Tải CSV khách hàng thất bại: HTTP ${response.status}`);
    }
    const blob = await response.blob();
    const blobUrl = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = blobUrl;
    link.download = "soleva-customers-report.csv";
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(blobUrl), 1000);
  },

  async downloadOrderPdf(orderId: number): Promise<void> {
    const url = this.getOrderPdfUrl(orderId);
    const response = await fetch(url, { credentials: "include" });
    if (!response.ok) {
      throw new Error(`Tải PDF đơn hàng #${orderId} thất bại: HTTP ${response.status}`);
    }
    const blob = await response.blob();
    const blobUrl = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = blobUrl;
    link.download = `soleva-order-${orderId}.pdf`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    setTimeout(() => URL.revokeObjectURL(blobUrl), 1000);
  },
};
