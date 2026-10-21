import { apiClient } from "@/lib/api-client";
import type { DashboardSummary } from "@/types/report";

const API_BASE_URL = import.meta.env.VITE_API_URL || "http://localhost:8080";

function getBaseUrl(): string {
  return API_BASE_URL.replace(/\/$/, "");
}

export const reportApi = {
  getDashboardSummary(days = 30, metric = "all"): Promise<DashboardSummary> {
    const params = new URLSearchParams({
      days: String(days),
      metric,
    });
    return apiClient<DashboardSummary>(`/api/reports/dashboard?${params.toString()}`);
  },

  getOrdersCsvUrl(status?: string): string {
    const query = status ? `?status=${encodeURIComponent(status)}` : "";
    return `${getBaseUrl()}/api/reports/export/orders/csv${query}`;
  },

  getCustomersCsvUrl(): string {
    return `${getBaseUrl()}/api/reports/export/customers/csv`;
  },

  getOrderPdfUrl(orderId: number): string {
    return `${getBaseUrl()}/api/reports/export/orders/${orderId}/pdf`;
  },

  async downloadOrdersCsv(status?: string): Promise<void> {
    const url = this.getOrdersCsvUrl(status);
    const response = await fetch(url);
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
    const response = await fetch(url);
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
    const response = await fetch(url);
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
