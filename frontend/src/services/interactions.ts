import { apiRequest } from "@/services/http";

type InteractionType = "PRODUCT_VIEW" | "CART_ADD" | "AI_RECOMMENDATION_CLICK";
const recent = new Map<string, number>();

/** Explicit events only; never capture chat contents, email or keystrokes. */
export function trackInteraction(type: InteractionType, productId: number, userId?: string) {
  if (!userId) return;
  const key = `${userId}:${type}:${productId}`;
  const now = Date.now();
  if (now - (recent.get(key) ?? 0) < (type === "PRODUCT_VIEW" ? 30_000 : 1000)) return;
  for (const [entry, time] of recent) if (now - time > 30_000) recent.delete(entry);
  recent.set(key, now);
  void apiRequest<void>("/interactions", {
    method: "POST", keepalive: true,
    body: JSON.stringify({ id: crypto.randomUUID(), type, productId }),
  }).catch(() => { recent.delete(key); });
}

export type InteractionSummary = {
  days: number;
  counts: { eventType: InteractionType; total: number }[];
  topProducts: { productId: number; productName: string; eventType: InteractionType; total: number }[];
};

export const interactionLabels: Record<InteractionType, string> = {
  PRODUCT_VIEW: "Xem sản phẩm", CART_ADD: "Thêm vào giỏ", AI_RECOMMENDATION_CLICK: "Nhấn gợi ý AI",
};
