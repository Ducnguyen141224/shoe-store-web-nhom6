import { useState } from "react";
import { useForm } from "react-hook-form";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import { PromotionCampaigns } from "@/components/admin/promotion-campaigns";
type Coupon = { id: string; code: string; discountType: string; discountValue: string; maximumDiscount: string | null; minimumSubtotal: string; startsAt: string; expiresAt: string; usageLimit: number; perUserLimit: number; usedCount: number; active: boolean; version: number };
type Values = { code: string; discountType: string; discountValue: string; maximumDiscount: string; minimumSubtotal: string; startsAt: string; expiresAt: string; usageLimit: number; perUserLimit: number; active: boolean };
const local = (iso: string) => { const d = new Date(iso); return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0,16); };
export default function CouponsAdminPage() {
  const [page, setPage] = useState(0), [editing, setEditing] = useState<Coupon | null | undefined>();
  const client = useQueryClient(), query = useQuery({ queryKey: ["coupons", page], queryFn: () => apiRequest<Coupon[]>("/admin/coupons?page=" + page) });
  const { register, handleSubmit, reset } = useForm<Values>();
  const edit = (c: Coupon | null) => { setEditing(c); reset(c ? { ...c, maximumDiscount: c.maximumDiscount ?? "", startsAt: local(c.startsAt), expiresAt: local(c.expiresAt) } : { code: "", discountType: "PERCENT", discountValue: "10", maximumDiscount: "", minimumSubtotal: "0", usageLimit: 100, perUserLimit: 1, active: true, startsAt: local(new Date().toISOString()), expiresAt: local(new Date(Date.now()+30*86400000).toISOString()) }); };
  const mutation = useMutation({ mutationFn: (v: Values) => json("/admin/coupons" + (editing ? "/" + editing.id : ""), { code: v.code, discountType: v.discountType, discountValue: v.discountValue, minimumSubtotal: v.minimumSubtotal, active: v.active, maximumDiscount: v.maximumDiscount || null, startsAt: new Date(v.startsAt).toISOString(), expiresAt: new Date(v.expiresAt).toISOString(), usageLimit: Number(v.usageLimit), perUserLimit: Number(v.perUserLimit), expectedVersion: editing?.version ?? 0 }, editing ? "PUT" : "POST"), onSuccess: () => { setEditing(undefined); void client.invalidateQueries({ queryKey: ["coupons"] }); } });
  return <div className="admin-management-page admin-coupons-page"><PromotionCampaigns /><header className="admin-page-head"><div><h2>Mã giảm giá cho đơn hàng</h2><p>Áp dụng riêng bằng mã khi khách xem giỏ hoặc thanh toán.</p></div><Button className="admin-primary-action" onClick={() => edit(null)}>Tạo mã</Button></header>
    {query.data?.map(c => <div key={c.id} className="admin-section admin-record-row"><div><strong>{c.code}</strong><p>{c.discountValue}{c.discountType === "PERCENT" ? "%" : " VND"} · Đã dùng {c.usedCount}/{c.usageLimit} · {c.active ? "Hoạt động" : "Đã tắt"}</p></div><Button onClick={() => edit(c)}>Sửa / Tắt mã</Button></div>)}
    {query.data && !query.data.length && <p>Chưa có mã giảm giá.</p>}
    {editing !== undefined && <form className="admin-form-section admin-form-grid" onSubmit={handleSubmit(v => mutation.mutate(v))}>
      <label className="field">Mã<input required maxLength={40} {...register("code")} /></label>
      <label className="field">Loại<select {...register("discountType")}><option value="PERCENT">Phần trăm</option><option value="FIXED">Số tiền</option></select></label>
      {(["discountValue","maximumDiscount","minimumSubtotal","usageLimit","perUserLimit"] as const).map((name,i) => <label className="field" key={name}>{["Giá trị giảm","Giảm tối đa (để trống nếu không giới hạn)","Giá trị đơn tối thiểu","Tổng lượt sử dụng","Lượt mỗi khách"][i]}<input required={name !== "maximumDiscount"} type="number" min={name === "minimumSubtotal" ? 0 : 1} step={1} {...register(name)} /></label>)}
      <label className="field">Bắt đầu<input required type="datetime-local" {...register("startsAt")} /></label><label className="field">Kết thúc<input required type="datetime-local" {...register("expiresAt")} /></label>
      <label><input type="checkbox" {...register("active")} /> Hoạt động</label><div className="flex gap-3"><Button type="submit" disabled={mutation.isPending}>Lưu mã</Button><Button type="button" variant="outline" onClick={() => setEditing(undefined)}>Đóng</Button></div>
    </form>}
    <nav className="store-pagination" aria-label="Phân trang mã giảm giá"><Button disabled={!page} onClick={() => setPage(page-1)}>Trước</Button><span>Trang {page+1}</span><Button disabled={(query.data?.length ?? 0) < 30} onClick={() => setPage(page+1)}>Sau</Button></nav>
    {query.isPending && <p role="status">Đang tải…</p>}{(query.error || mutation.error) && <p role="alert">{(query.error || mutation.error)?.message}</p>}
  </div>;
}
