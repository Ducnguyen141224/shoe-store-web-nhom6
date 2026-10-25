import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
export type CartLine = { variantId: string; productId: string | null; slug: string | null; name: string; sku: string | null;
  color: string | null; size: string | null; storageKey: string | null; mediaKind: string | null; spriteIndex: number | null;
  quantity: number; stock: number; unitPrice: string; lineTotal: string; availability: string };
export type CartView = { version: number; lines: CartLine[]; totalQuantity: number; couponCode: string | null; subtotal: string;
  discountAmount: string; shippingFee: string; totalAmount: string; checkoutAllowed: boolean; problem: string | null };
export const cartApi = {
  get: () => apiRequest<CartView>("/cart/detail"),
  put: (id: string, quantity: number, version: number) => json("/cart/items/" + id, { quantity, expectedCartVersion: version }, "PUT"),
  remove: (id: string, version: number) => apiRequest("/cart/items/" + id + "?expectedCartVersion=" + version, { method: "DELETE" }),
  clear: (version: number) => apiRequest("/cart?expectedCartVersion=" + version, { method: "DELETE" }),
  coupon: (code: string, version: number) => code.trim() ? json("/cart/coupon", { code, expectedCartVersion: version }, "PUT")
    : apiRequest("/cart/coupon?expectedCartVersion=" + version, { method: "DELETE" })
};
