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

  confirmPayment(paymentId: number, payload: ConfirmPaymentPayload): Promise<Payment> {
    return apiClient<Payment>(`/api/payments/${paymentId}/confirm`, {
      method: "POST",
      body: JSON.stringify(payload),
    });
  },

  getQrPaymentInfo(paymentId: number): Promise<QrPaymentInfo> {
    return apiClient<QrPaymentInfo>(`/api/payments/${paymentId}/qr-info`);
  },

  requestRefund(payload: CreateRefundPayload): Promise<Refund> {
    return apiClient<Refund>("/api/payments/refund", {
      method: "POST",
      body: JSON.stringify(payload),
    });
  },

  confirmRefund(refundId: number, reference: string): Promise<Refund> {
    const params = new URLSearchParams({ reference });
    return apiClient<Refund>(`/api/payments/refund/${refundId}/confirm?${params.toString()}`, {
      method: "POST",
    });
  },
};
