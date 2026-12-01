import { apiRequest } from "@/services/http";
export { ApiError } from "@/services/http";
export const api = apiRequest;
export const send = <T>(path: string, body: unknown, method = "POST", headers?: HeadersInit) =>
  api<T>(path, { method, body: JSON.stringify(body), headers });

export type OrderStatus = "PENDING_CONFIRMATION" | "CONFIRMED" | "SHIPPING" | "COMPLETED" | "CANCELLED";
export const statusNames: Record<OrderStatus, string> = {
  PENDING_CONFIRMATION: "Chờ xác nhận", CONFIRMED: "Đã xác nhận",
  SHIPPING: "Đang giao hàng", COMPLETED: "Hoàn thành", CANCELLED: "Đã hủy"
};
export const paymentNames: Record<string, string> = {
  UNPAID: "Chưa thanh toán", PAID: "Đã thanh toán", REFUND_PENDING: "Đang chờ hoàn tiền",
  PARTIALLY_REFUNDED: "Đã hoàn tiền một phần", REFUNDED: "Đã hoàn tiền", CANCELLED: "Đã hủy thanh toán"
};
export type OrderItem = {
  id: string; variantId: string; productName: string; sku: string;
  colorName: string; sizeLabel: string; quantity: number; unitPrice: string; lineTotal: string;
  imageStorageKey: string | null; imageMediaKind: string | null; imageSpriteIndex: number | null;
};
export type OrderDetail = {
  id: string; orderCode: string; status: OrderStatus; paymentMethod: "COD" | "BANK_QR";
  recipientName: string; recipientEmail: string; recipientPhone: string;
  shippingAddress: string; customerNote: string | null; couponCode: string | null;
  subtotal: string; discountAmount: string; shippingFee: string; totalAmount: string;
  currency: string; orderedAt: string; updatedAt: string; version: number; items: OrderItem[];
  shippingCarrier?: string | null; trackingCode?: string | null;
};
export type OrderView = {
  order: OrderDetail;
  payment: {
    status: string; method: string; amount: string; reference: string; due_at: string | null;
    cancel_after_at?: string | null; claim_status?: string | null; claim_reference?: string | null;
    claim_note?: string | null; claim_staff_note?: string | null; claimed_at?: string | null;
    missing_refund_bank?: boolean;
  } | null;
  history: { from_status: string | null; to_status: OrderStatus; reason: string | null; occurred_at: string }[];
  allowedActions: string[];
};
export type OrderPage = { content: OrderView[]; totalElements: number; page: number; size: number };
export type Cart = { version: number; lines: { variantId: string; quantity: number }[]; couponCode: string | null };
export type Variant = { id: string; sku: string; stock_quantity: number; color_name: string; hex_value: string; size_label: string; price: string };
export type QuoteLine = {
  variantId: string; quantity: number; name: string; color: string; size: string; unitPrice: string;
  imageStorageKey: string | null; imageMediaKind: string | null; imageSpriteIndex: number | null;
};
export type Quote = {
  token: string; cartVersion: number; expiresAt: string; lines: QuoteLine[];
  subtotal: string; discountAmount: string; shippingFee: string; totalAmount: string;
};
export type ReorderPreview = {
  previewToken: string; cartVersion: number;
  lines: { variantId: string; quantity: number; name: string; available: boolean; unitPrice?: string; reason?: string }[];
};
export const money = (value: string | number) => new Intl.NumberFormat("vi-VN", {
  style: "currency", currency: "VND", maximumFractionDigits: 0
}).format(BigInt(value));
export const parseUtcMs = (value: string) => Date.parse(
  /Z$|[+-]\d\d:\d\d$/.test(value) ? value : value.replace(" ", "T") + "Z"
);
export const dateTime = (value: string) => new Date(parseUtcMs(value)).toLocaleString("vi-VN", { timeZone: "Asia/Ho_Chi_Minh" });
