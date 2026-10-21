import { apiClient } from "@/lib/api-client";
import type {
  ConfirmPaymentPayload,
  CreatePaymentPayload,
  CreateRefundPayload,
  Payment,
  QrPaymentInfo,
  Refund,
} from "@/types/payment";

export const paymentApi = {
  createPayment(payload: CreatePaymentPayload): Promise<Payment> {
    return apiClient<Payment>("/api/payments", {
      method: "POST",
      body: JSON.stringify(payload),
    });
  },

  getPaymentByOrderId(orderId: number): Promise<Payment> {
    return apiClient<Payment>(`/api/payments/order/${orderId}`);
  },

  getPaymentByReference(reference: string): Promise<Payment> {
    return apiClient<Payment>(`/api/payments/reference/${encodeURIComponent(reference)}`);
  },

  confirmPayment(paymentId: number, payload: ConfirmPaymentPayload): Promise<Payment> {
    return apiClient<Payment>(`/api/payments/${paymentId}/confirm`, {
      method: "POST",
      body: JSON.stringify(payload),
    });
  },

  getQrPaymentInfo(paymentId: number): Promise<QrPaymentInfo> {
    return apiClient<QrPaymentInfo>(`/api/payments/${paymentId}/qr-info`);
  },

  requestRefund(payload: CreateRefundPayload, operatorId?: number): Promise<Refund> {
    const headers: Record<string, string> = {};
    if (operatorId != null) {
      headers["X-Operator-Id"] = String(operatorId);
    }
    return apiClient<Refund>("/api/payments/refund", {
      method: "POST",
      headers,
      body: JSON.stringify(payload),
    });
  },

  confirmRefund(refundId: number, reference?: string, operatorId?: number): Promise<Refund> {
    const params = new URLSearchParams();
    if (reference) params.append("reference", reference);
    const queryString = params.toString() ? `?${params.toString()}` : "";
    const headers: Record<string, string> = {};
    if (operatorId != null) {
      headers["X-Operator-Id"] = String(operatorId);
    }

    return apiClient<Refund>(`/api/payments/refund/${refundId}/confirm${queryString}`, {
      method: "POST",
      headers,
    });
  },
};
