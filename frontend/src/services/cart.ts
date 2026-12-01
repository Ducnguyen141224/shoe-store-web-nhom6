import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import type { Quote } from "@/services/order-api";
export type CartLine = { variantId: string; productId: string | null; slug: string | null; name: string; sku: string | null;
  color: string | null; size: string | null; storageKey: string | null; mediaKind: string | null; spriteIndex: number | null;
  quantity: number; stock: number; unitPrice: string; lineTotal: string; availability: string };
export type CartView = { cartId: string; version: number; lines: CartLine[]; totalQuantity: number; couponCode: string | null; subtotal: string;
  discountAmount: string; shippingFee: string; totalAmount: string; checkoutAllowed: boolean; problem: string | null };
export type CartSelection = { cartId: string; variantIds: string[] };
export function cartSelectionQuery(selection: CartSelection) {
  return "?" + new URLSearchParams({ cartId: selection.cartId, variantIds: selection.variantIds.join(",") });
}
export const cartApi = {
  get: () => apiRequest<CartView>("/cart/detail"),
  preview: (selection: CartSelection) => apiRequest<CartView>("/cart/detail" + cartSelectionQuery(selection)),
  quote: (selection: CartSelection) => apiRequest<Quote>("/checkout/quote" + cartSelectionQuery(selection)),
  put: (id: string, quantity: number, version: number) => json("/cart/items/" + id, { quantity, expectedCartVersion: version }, "PUT"),
  remove: (id: string, version: number) => apiRequest("/cart/items/" + id + "?expectedCartVersion=" + version, { method: "DELETE" }),
  clear: (version: number) => apiRequest("/cart?expectedCartVersion=" + version, { method: "DELETE" }),
  coupon: (code: string, version: number, selection?: CartSelection) => code.trim()
    ? json("/cart/coupon" + (selection ? cartSelectionQuery(selection) : ""), { code, expectedCartVersion: version }, "PUT")
    : apiRequest("/cart/coupon?expectedCartVersion=" + version, { method: "DELETE" })
};
