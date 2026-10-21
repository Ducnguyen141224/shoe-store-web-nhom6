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

  getPaymentByOrderCode(orderCode: string): Promise<Payment> {
    return apiClient<Payment>(`/api/payments/order-code/${encodeURIComponent(orderCode)}`);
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

  requestRefund(payload: CreateRefundPayload, operator = "ADMIN"): Promise<Refund> {
    return apiClient<Refund>("/api/payments/refund", {
      method: "POST",
      headers: {
        "X-Operator-User": operator,
      },
      body: JSON.stringify(payload),
    });
  },

  confirmRefund(refundId: number, proofImageUrl?: string, operator = "ADMIN"): Promise<Refund> {
    const params = new URLSearchParams();
    if (proofImageUrl) params.append("proofImageUrl", proofImageUrl);
    const queryString = params.toString() ? `?${params.toString()}` : "";

    return apiClient<Refund>(`/api/payments/refund/${refundId}/confirm${queryString}`, {
      method: "POST",
      headers: {
        "X-Operator-User": operator,
      },
    });
  },
};
