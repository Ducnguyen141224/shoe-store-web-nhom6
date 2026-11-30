import { apiRequest } from "@/services/http";
import { json, type CatalogProduct, type Page } from "@/services/catalog";

export type Promotion = {
  id: number; name: string; discountType: "PERCENT" | "FIXED"; discountValue: string;
  startsAt: string; endsAt: string; active: boolean; version: number; productIds: number[];
  status: "DISABLED" | "SCHEDULED" | "EXPIRED" | "RUNNING";
};
export type PromotionInput = Omit<Promotion, "id" | "version" | "status"> & { expectedVersion: number };

export const promotionsApi = {
  list: () => apiRequest<Promotion[]>("/admin/promotions"),
  save: (id: number | undefined, input: PromotionInput) => json<Promotion>("/admin/promotions" + (id ? "/" + id : ""), {
    name: input.name, discountType: input.discountType, discountValue: input.discountValue,
    startsAt: input.startsAt, endsAt: input.endsAt, active: input.active,
    productIds: input.productIds, expectedVersion: input.expectedVersion,
  }, id ? "PUT" : "POST"),
  remove: (promotion: Promotion) => apiRequest<void>("/admin/promotions/" + promotion.id + "?expectedVersion=" + promotion.version, { method: "DELETE" }),
  products: async () => {
    const first = await apiRequest<Page<CatalogProduct>>("/admin/products?size=100&page=0");
    const remaining = await Promise.all(Array.from({ length: Math.max(0, first.totalPages - 1) }, (_, i) =>
      apiRequest<Page<CatalogProduct>>("/admin/products?size=100&page=" + (i + 1))));
    return [...first.items, ...remaining.flatMap(page => page.items)];
  },
};
