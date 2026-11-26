import { useState } from "react";
import { useForm } from "react-hook-form";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import { PromotionCampaigns } from "@/components/admin/promotion-campaigns";
type Coupon = { id: string; code: string; discountType: string; discountValue: string; maximumDiscount: string | null; minimumSubtotal: string; startsAt: string | null; expiresAt: string | null; usageLimit: number | null; perUserLimit: number | null; usedCount: number; active: boolean; version: number };
type Values = { code: string; discountType: string; discountValue: string; maximumDiscount: string; minimumSubtotal: string; startsAt: string; expiresAt: string; usageLimit: string; perUserLimit: string; active: boolean };
const local = (iso: string | null) => {
  if (!iso) return "";
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "" : new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
};
export default function CouponsAdminPage() {
  const [page, setPage] = useState(0), [editing, setEditing] = useState<Coupon | null | undefined>();
  const client = useQueryClient(), query = useQuery({ queryKey: ["coupons", page], queryFn: () => apiRequest<Coupon[]>("/admin/coupons?page=" + page) });
  const { register, handleSubmit, reset } = useForm<Values>();
  const edit = (c: Coupon | null) => {
    setEditing(c);
    reset(c ? {
      code: c.code, discountType: c.discountType, discountValue: c.discountValue,
      maximumDiscount: c.maximumDiscount ?? "", minimumSubtotal: c.minimumSubtotal,
      startsAt: local(c.startsAt), expiresAt: local(c.expiresAt),
      usageLimit: c.usageLimit != null ? String(c.usageLimit) : "",
      perUserLimit: c.perUserLimit != null ? String(c.perUserLimit) : "",
      active: c.active,
    } : {
      code: "", discountType: "PERCENT", discountValue: "10", maximumDiscount: "", minimumSubtotal: "0",
      usageLimit: "100", perUserLimit: "1", active: true,
      startsAt: local(new Date().toISOString()), expiresAt: local(new Date(Date.now() + 30 * 86400000).toISOString()),
    });
  };
  const mutation = useMutation({
    mutationFn: (v: Values) => json("/admin/coupons" + (editing ? "/" + editing.id : ""), {
      code: v.code, discountType: v.discountType, discountValue: v.discountValue, minimumSubtotal: v.minimumSubtotal,
      active: v.active, maximumDiscount: v.maximumDiscount.trim() || null,
      startsAt: v.startsAt ? new Date(v.startsAt).toISOString() : null,
      expiresAt: v.expiresAt ? new Date(v.expiresAt).toISOString() : null,
      usageLimit: v.usageLimit.trim() ? Number(v.usageLimit) : null,
      perUserLimit: v.perUserLimit.trim() ? Number(v.perUserLimit) : null,
      expectedVersion: editing?.version ?? 0,
    }, editing ? "PUT" : "POST"),
    onSuccess: () => { setEditing(undefined); void client.invalidateQueries({ queryKey: ["coupons"] }); },
  });
  return <div className="admin-management-page admin-coupons-page"><PromotionCampaigns /><header className="admin-page-head"><div><h2>Mã giảm giá cho đơn hàng</h2><p>Áp dụng riêng bằng mã khi khách xem giỏ hoặc thanh toán.</p></div><Button className="admin-primary-action" onClick={() => edit(null)}>Tạo mã</Button></header>
    {query.data?.map(c => <div key={c.id} className="admin-section admin-record-row"><div><strong>{c.code}</strong><p>{c.discountValue}{c.discountType === "PERCENT" ? "%" : " VND"} · Đã dùng {c.usedCount}{c.usageLimit != null ? `/${c.usageLimit}` : " (không giới hạn)"} · {c.active ? "Hoạt động" : "Đã tắt"}</p></div><Button onClick={() => edit(c)}>Sửa / Tắt mã</Button></div>)}
    {query.data && !query.data.length && <p>Chưa có mã giảm giá.</p>}
    {editing !== undefined && <form className="admin-form-section admin-form-grid" onSubmit={handleSubmit(v => mutation.mutate(v))}>
      <label className="field">Mã<input required maxLength={40} {...register("code")} /></label>
      <label className="field">Loại<select {...register("discountType")}><option value="PERCENT">Phần trăm</option><option value="FIXED">Số tiền</option></select></label>
      {(["discountValue","maximumDiscount","minimumSubtotal","usageLimit","perUserLimit"] as const).map((name,i) => <label className="field" key={name}>{["Giá trị giảm","Giảm tối đa (để trống nếu không giới hạn)","Giá trị đơn tối thiểu","Tổng lượt sử dụng (để trống nếu không giới hạn)","Lượt mỗi khách (để trống nếu không giới hạn)"][i]}<input required={name === "discountValue" || name === "minimumSubtotal"} type="number" min={name === "minimumSubtotal" ? 0 : 1} step={1} {...register(name)} /></label>)}
      <label className="field">Bắt đầu (để trống nếu không giới hạn)<input type="datetime-local" {...register("startsAt")} /></label><label className="field">Kết thúc (để trống nếu không giới hạn)<input type="datetime-local" {...register("expiresAt")} /></label>
      <label><input type="checkbox" {...register("active")} /> Hoạt động</label><div className="flex gap-3"><Button type="submit" disabled={mutation.isPending}>Lưu mã</Button><Button type="button" variant="outline" onClick={() => setEditing(undefined)}>Đóng</Button></div>
    </form>}
    <nav className="store-pagination" aria-label="Phân trang mã giảm giá"><Button disabled={!page} onClick={() => setPage(page-1)}>Trước</Button><span>Trang {page+1}</span><Button disabled={(query.data?.length ?? 0) < 50} onClick={() => setPage(page+1)}>Sau</Button></nav>
    {query.isPending && <p role="status">Đang tải…</p>}{(query.error || mutation.error) && <p role="alert">{(query.error || mutation.error)?.message}</p>}
  </div>;
}
