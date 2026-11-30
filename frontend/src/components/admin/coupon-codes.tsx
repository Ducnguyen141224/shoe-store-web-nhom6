import * as Dialog from "@radix-ui/react-dialog";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { CalendarDays, Plus, TicketPercent, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ActionNotice } from "@/components/ui/action-notice";
import { useActionNotice } from "@/components/ui/use-action-notice";
import { formatPrice } from "@/lib/format";
import { dateLabel, localDateTime, promotionEndIn } from "@/lib/promotions";
import { couponsApi, type Coupon, type CouponInput } from "@/services/coupons";

type Values = { code: string; discountType: "PERCENT" | "FIXED"; discountValue: string; maximumDiscount: string; minimumSubtotal: string; startsAt: string; expiresAt: string; usageLimit: string; perUserLimit: string; active: boolean };
function couponInput(coupon: Coupon): CouponInput {
  return { ...coupon, expectedVersion: coupon.version };
}
function status(coupon: Coupon) {
  if (!coupon.active) return { label: "Đã tắt", tone: "DISABLED" };
  const now = Date.now();
  if (coupon.expiresAt && Date.parse(coupon.expiresAt) <= now) return { label: "Đã hết hạn", tone: "EXPIRED" };
  if (coupon.usageLimit !== null && coupon.usedCount >= coupon.usageLimit) return { label: "Đã hết lượt", tone: "EXPIRED" };
  if (coupon.startsAt && Date.parse(coupon.startsAt) > now) return { label: "Sắp bắt đầu", tone: "SCHEDULED" };
  return { label: "Đang áp dụng", tone: "RUNNING" };
}

function CouponEditor({ coupon, close, saved }: { coupon: Coupon | null; close: () => void; saved: () => Promise<void> }) {
  const [formError, setFormError] = useState("");
  const { register, handleSubmit, control, setValue, formState: { errors } } = useForm<Values>({ defaultValues: coupon ? {
    code: coupon.code, discountType: coupon.discountType, discountValue: coupon.discountValue,
    maximumDiscount: coupon.maximumDiscount ?? "", minimumSubtotal: coupon.minimumSubtotal,
    startsAt: localDateTime(coupon.startsAt), expiresAt: localDateTime(coupon.expiresAt),
    usageLimit: coupon.usageLimit === null ? "" : String(coupon.usageLimit), perUserLimit: coupon.perUserLimit === null ? "" : String(coupon.perUserLimit), active: coupon.active,
  } : { code: "", discountType: "PERCENT", discountValue: "10", maximumDiscount: "", minimumSubtotal: "0", startsAt: "", expiresAt: promotionEndIn(30), usageLimit: "", perUserLimit: "1", active: true } });
  const [discountType, discountValue, minimumSubtotal, maximumDiscount, perUserLimit] = useWatch({ control, name: ["discountType", "discountValue", "minimumSubtotal", "maximumDiscount", "perUserLimit"] });
  const save = useMutation({ mutationFn: (v: Values) => couponsApi.save(coupon?.id, {
    code: v.code, discountType: v.discountType, discountValue: v.discountValue, minimumSubtotal: v.minimumSubtotal || "0",
    maximumDiscount: v.maximumDiscount.trim() || null, active: v.active,
    startsAt: v.startsAt ? new Date(v.startsAt).toISOString() : null, expiresAt: v.expiresAt ? new Date(v.expiresAt).toISOString() : null,
    usageLimit: v.usageLimit.trim() ? Number(v.usageLimit) : null, perUserLimit: v.perUserLimit.trim() ? Number(v.perUserLimit) : null, expectedVersion: coupon?.version ?? 0,
  }), onSuccess: saved });
  const pending = save.isPending;
  const clearFeedback = () => { setFormError(""); save.reset(); };
  return <Dialog.Root open onOpenChange={open => { if (!open && !pending) close(); }}><Dialog.Portal>
    <Dialog.Overlay className="promotion-editor-overlay" /><Dialog.Content className="admin-product-dialog promotion-dialog promotion-code-dialog" onEscapeKeyDown={e => { if (pending) e.preventDefault(); }} onInteractOutside={e => { if (pending) e.preventDefault(); }}>
      <header className="admin-product-dialog-head"><div><Dialog.Title>{coupon ? "Sửa mã giảm giá" : "Tạo mã giảm giá"}</Dialog.Title><Dialog.Description>Khách nhập mã ở giỏ hàng. Mã giảm trên tiền hàng, trước phí vận chuyển.</Dialog.Description></div><Dialog.Close asChild><button type="button" className="admin-product-dialog-close" disabled={pending} aria-label="Đóng mã giảm giá"><X size={20} /></button></Dialog.Close></header>
      <form noValidate className="promotion-editor-form" onChange={clearFeedback} onSubmit={handleSubmit(values => {
        if (values.startsAt && values.expiresAt && Date.parse(values.expiresAt) <= Date.parse(values.startsAt)) { setFormError("Ngày kết thúc phải sau thời gian bắt đầu."); return; }
        if (values.usageLimit && Number(values.usageLimit) < (coupon?.usedCount ?? 0)) { setFormError("Tổng lượt sử dụng không được ít hơn số lượt đã dùng."); return; }
        save.mutate(values);
      }, () => setFormError("Vui lòng kiểm tra mã, mức giảm và các điều kiện đã nhập."))}>
        <div className="promotion-editor-scroll"><fieldset className="promotion-fieldset" disabled={pending}>
          <section className="promotion-step"><h3><span>1</span> Đặt mã cho khách</h3>
            <label className="field">Mã giảm giá<input className="coupon-code-input" placeholder="Ví dụ: GIAM10" readOnly={!!coupon} maxLength={40} {...register("code", { required: true, pattern: /^[A-Za-z0-9_-]{1,40}$/, setValueAs: (v: string) => v.trim().toUpperCase() })} aria-invalid={!!errors.code} /></label>
            <p className="promotion-help">{coupon ? "Mã đã tạo giữ nguyên. Bạn có thể sửa mức giảm hoặc tắt mã." : "Dùng chữ không dấu, số, dấu gạch ngang hoặc gạch dưới."}</p>
            {errors.code && <p role="alert" className="promotion-field-error">Nhập mã từ 1–40 ký tự, gồm chữ không dấu, số, dấu - hoặc _.</p>}
          </section>
          <section className="promotion-step"><h3><span>2</span> Giảm bao nhiêu?</h3>
            <div className="promotion-input-row"><label className="field">Cách giảm<select {...register("discountType")}><option value="PERCENT">Giảm theo phần trăm (%)</option><option value="FIXED">Giảm một số tiền (đ)</option></select></label>
              <label className="field">{discountType === "PERCENT" ? "Mức giảm (%)" : "Số tiền giảm cho đơn hàng (đ)"}<input type="number" min={1} max={discountType === "PERCENT" ? 100 : 999999999999} step={1} {...register("discountValue", { required: true, min: 1, max: discountType === "PERCENT" ? 100 : 999999999999, validate: value => Number.isSafeInteger(Number(value)) })} aria-invalid={!!errors.discountValue} /></label></div>
            <div className="promotion-presets" aria-label="Mức giảm gợi ý">{(discountType === "PERCENT" ? [10, 15, 20] : [20000, 50000, 100000]).map(value => <button type="button" key={value} aria-pressed={Number(discountValue) === value} onClick={() => { setValue("discountValue", String(value), { shouldValidate: true }); clearFeedback(); }}>{discountType === "PERCENT" ? value + "%" : formatPrice(value)}</button>)}</div>
            {errors.discountValue && <p role="alert" className="promotion-field-error">{discountType === "PERCENT" ? "Nhập số nguyên từ 1 đến 100%." : "Nhập số tiền giảm hợp lệ."}</p>}
            <p className="promotion-rule-summary">{Number(minimumSubtotal) > 0 ? "Đơn từ " + formatPrice(minimumSubtotal) : "Không yêu cầu giá trị đơn tối thiểu"}{maximumDiscount ? " · Giảm tối đa " + formatPrice(maximumDiscount) : ""}{perUserLimit ? " · Mỗi khách " + perUserLimit + " lượt" : " · Không giới hạn lượt mỗi khách"}.</p>
          </section>
          <section className="promotion-step"><h3><span>3</span> Dùng đến khi nào?</h3>
            <label className="field">Ngày, giờ hết hạn<input type="datetime-local" {...register("expiresAt")} /></label><p className="promotion-help">Để trống nếu muốn mã không hết hạn.</p>
            <details className="promotion-optional"><summary>Thêm điều kiện sử dụng (không bắt buộc)</summary><div className="promotion-optional-fields">
              <div className="promotion-input-row">{(["minimumSubtotal", "maximumDiscount", "usageLimit", "perUserLimit"] as const).map((name, index) => <label className="field" key={name}>{["Đơn hàng tối thiểu (đ)", "Giảm tối đa mỗi đơn (đ)", "Tổng lượt dùng của mã", "Số lượt cho mỗi khách"][index]}<input type="number" min={name === "minimumSubtotal" ? 0 : 1} max={name === "usageLimit" || name === "perUserLimit" ? 2147483647 : 999999999999} step={1} {...register(name, { min: name === "minimumSubtotal" ? 0 : 1, max: name === "usageLimit" || name === "perUserLimit" ? 2147483647 : 999999999999, validate: value => value === "" || Number.isSafeInteger(Number(value)) })} aria-invalid={!!errors[name]} />{errors[name] && <span className="promotion-field-error">Nhập số nguyên hợp lệ.</span>}</label>)}</div>
              <p className="promotion-help">Để trống các giới hạn nếu không cần. Đơn tối thiểu là tiền hàng sau giảm giá sản phẩm.</p>
              <label className="field">Thời gian bắt đầu<input type="datetime-local" {...register("startsAt")} /></label><p className="promotion-help">Để trống để dùng ngay.</p>
              <label className="promotion-checkbox"><input type="checkbox" {...register("active")} />Bật mã giảm giá này</label>
            </div></details>
          </section>
        </fieldset></div>
        <footer className="promotion-editor-footer">{(formError || save.error) && <p role="alert" className="promotion-field-error">{formError || save.error?.message}</p>}<div><span>Mỗi đơn dùng một mã giảm giá.</span><div className="promotion-actions"><Button variant="outline" disabled={pending} onClick={close}>Quay lại</Button><Button type="submit" variant="cobalt" disabled={pending}>{pending ? "Đang lưu…" : coupon ? "Lưu thay đổi" : "Tạo mã giảm giá"}</Button></div></div></footer>
      </form>
    </Dialog.Content>
  </Dialog.Portal></Dialog.Root>;
}

export function CouponCodes() {
  const client = useQueryClient(), { notice, notify, dismiss } = useActionNotice();
  const [page, setPage] = useState(0), [editing, setEditing] = useState<Coupon | null | undefined>();
  const query = useQuery({ queryKey: ["coupons", page], queryFn: () => couponsApi.list(page), refetchInterval: 60000 });
  const refresh = async () => { await Promise.all(["coupons", "cart"].map(key => client.invalidateQueries({ queryKey: [key] }))); };
  const toggle = useMutation({ mutationFn: (coupon: Coupon) => couponsApi.save(coupon.id, { ...couponInput(coupon), active: !coupon.active }), onSuccess: async coupon => { notify(coupon.active ? "Đã bật mã giảm giá theo thời hạn và điều kiện đã lưu." : "Đã tắt mã giảm giá."); await refresh(); }, onError: async error => { notify(error.message, "error"); await refresh(); } });
  const edit = (coupon: Coupon | null) => { dismiss(); setEditing(coupon); };
  return <section className="promotion-campaigns" aria-labelledby="coupon-title">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={dismiss} />}
    <header className="admin-page-head"><div><h2 id="coupon-title">Mã giảm giá cho đơn hàng</h2><p>Tạo mã rồi gửi cho khách. Khách nhập mã vào giỏ để được giảm thêm.</p></div><Button className="admin-primary-action" disabled={toggle.isPending} onClick={() => edit(null)}><Plus size={18} aria-hidden="true" />Tạo mã giảm giá</Button></header>
    <div className="promotion-guide"><TicketPercent size={20} aria-hidden="true" /><span>Mỗi đơn dùng một mã. Sản phẩm đang ưu đãi vẫn có thể dùng thêm mã nếu đủ điều kiện.</span></div>
    {query.isPending && <p role="status">Đang tải mã giảm giá…</p>}
    {query.error && <div className="promotion-feedback" data-tone="error" role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Tải lại</Button></div>}
    {!query.isPending && query.data?.length === 0 && <div className="promotion-empty"><h3>Chưa có mã giảm giá ở trang này</h3><p>Bạn có thể tạo mã mới hoặc quay về trang trước.</p></div>}
    <div className="promotion-list">{query.data?.map(coupon => { const badge = status(coupon); return <article key={coupon.id} className="admin-section promotion-record">
      <div className="promotion-record-main"><div className="promotion-record-heading"><h3 className="coupon-code-name">{coupon.code}</h3><span className="promotion-status" data-status={badge.tone}>{badge.label}</span></div>
        <p className="promotion-discount">Giảm {coupon.discountType === "PERCENT" ? coupon.discountValue + "%" : formatPrice(coupon.discountValue)}<small>{coupon.maximumDiscount ? " · Tối đa " + formatPrice(coupon.maximumDiscount) : ""}</small></p>
        <p>{Number(coupon.minimumSubtotal) > 0 ? "Đơn từ " + formatPrice(coupon.minimumSubtotal) : "Không yêu cầu đơn tối thiểu"} · Đã dùng {coupon.usedCount}{coupon.usageLimit !== null ? "/" + coupon.usageLimit : " lượt"}</p>
        <p className="promotion-period"><CalendarDays size={16} aria-hidden="true" />{coupon.expiresAt ? "Hết hạn: " + dateLabel(coupon.expiresAt) : "Không có ngày hết hạn"}</p>
        <details><summary>Xem điều kiện</summary><p>{coupon.perUserLimit !== null ? "Mỗi khách dùng tối đa " + coupon.perUserLimit + " lượt." : "Không giới hạn lượt mỗi khách."}</p><p>Bắt đầu: {coupon.startsAt ? dateLabel(coupon.startsAt) : "Dùng ngay"}.</p></details>
      </div><div className="promotion-actions"><Button variant="outline" disabled={toggle.isPending} onClick={() => edit(coupon)}>Sửa</Button>{(coupon.active || ((!coupon.expiresAt || Date.parse(coupon.expiresAt) > query.dataUpdatedAt) && (coupon.usageLimit === null || coupon.usedCount < coupon.usageLimit))) && <Button variant="outline" disabled={toggle.isPending} onClick={() => toggle.mutate(coupon)}>{coupon.active ? "Tắt" : "Bật"}</Button>}</div>
    </article>; })}</div>
    <nav className="store-pagination" aria-label="Phân trang mã giảm giá"><Button variant="outline" disabled={!page || query.isFetching} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button variant="outline" disabled={query.isFetching || (query.data?.length ?? 0) < 50} onClick={() => setPage(page + 1)}>Sau</Button></nav>
    {editing !== undefined && <CouponEditor coupon={editing} close={() => setEditing(undefined)} saved={async () => { setEditing(undefined); notify("Đã lưu mã giảm giá. Khách nhập mã trong giỏ hàng để sử dụng."); await refresh(); }} />}
  </section>;
}
