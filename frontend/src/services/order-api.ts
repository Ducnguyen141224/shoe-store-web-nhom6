export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string) { super(message); }
}
const base = (import.meta.env.VITE_API_URL ?? "/api/v1").replace(/\/$/, "");
type Csrf = { token: string; headerName: string };
async function csrf(): Promise<Csrf> {
  const response = await fetch(base + "/auth/csrf", { credentials: "include" });
  if (!response.ok) throw new ApiError(response.status, "CSRF_FAILED", "Không lấy được phiên bảo mật.");
  return response.json();
}
export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body && !(init.body instanceof URLSearchParams)) headers.set("Content-Type", "application/json");
  if (init.method && !["GET", "HEAD"].includes(init.method)) {
    const token = await csrf();
    headers.set(token.headerName, token.token);
  }
  const response = await fetch(base + path, { ...init, headers, credentials: "include" });
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    throw new ApiError(response.status, body.code ?? "HTTP_ERROR",
      body.detail ?? (response.status === 401 ? "Bạn cần đăng nhập." : "Không thực hiện được yêu cầu."));
  }
  return response.status === 204 ? undefined as T : response.json();
}
export const send = <T>(path: string, body: unknown, method = "POST", headers?: HeadersInit) =>
  api<T>(path, { method, body: JSON.stringify(body), headers });

export type OrderStatus = "PENDING_CONFIRMATION" | "CONFIRMED" | "SHIPPING" | "COMPLETED" | "CANCELLED";
export const statusNames: Record<OrderStatus, string> = {
  PENDING_CONFIRMATION: "Chờ xác nhận", CONFIRMED: "Đã xác nhận",
  SHIPPING: "Đang giao hàng", COMPLETED: "Hoàn thành", CANCELLED: "Đã hủy"
};
export const paymentNames: Record<string, string> = {
  UNPAID: "Chưa thanh toán", PAID: "Đã thanh toán", REFUND_PENDING: "Đang chờ hoàn tiền",
  REFUNDED: "Đã hoàn tiền", CANCELLED: "Đã hủy thanh toán"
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
};
export type OrderView = {
  order: OrderDetail;
  payment: { status: string; method: string; amount: string; reference: string; due_at: string | null } | null;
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
export const dateTime = (value: string) => new Date(
  /Z$|[+-]\d\d:\d\d$/.test(value) ? value : value.replace(" ", "T") + "Z"
).toLocaleString("vi-VN", { timeZone: "Asia/Ho_Chi_Minh" });
