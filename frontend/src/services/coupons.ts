import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";

export type Coupon = { id: string; code: string; discountType: "PERCENT" | "FIXED"; discountValue: string; maximumDiscount: string | null; minimumSubtotal: string; startsAt: string | null; expiresAt: string | null; usageLimit: number | null; perUserLimit: number | null; usedCount: number; active: boolean; version: number };
export type CouponInput = Omit<Coupon, "id" | "usedCount" | "version"> & { expectedVersion: number };
export const couponsApi = {
  list: (page: number) => apiRequest<Coupon[]>("/admin/coupons?page=" + page),
  save: (id: string | undefined, input: CouponInput) => json<Coupon>("/admin/coupons" + (id ? "/" + id : ""), {
    code: input.code.trim().toUpperCase(), discountType: input.discountType, discountValue: input.discountValue,
    minimumSubtotal: input.minimumSubtotal, maximumDiscount: input.maximumDiscount,
    startsAt: input.startsAt, expiresAt: input.expiresAt, usageLimit: input.usageLimit, perUserLimit: input.perUserLimit,
    active: input.active, expectedVersion: input.expectedVersion,
  }, id ? "PUT" : "POST"),
};
