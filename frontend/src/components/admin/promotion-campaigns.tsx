import * as Dialog from "@radix-ui/react-dialog";
import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowRight, CalendarDays, Check, Plus, Search, X } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ActionNotice } from "@/components/ui/action-notice";
import { useActionNotice } from "@/components/ui/use-action-notice";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { formatPrice } from "@/lib/format";
import { dateLabel, localDateTime, promotionEndIn, promotionPrice, promotionStatusLabels } from "@/lib/promotions";
import { promotionsApi, type Promotion } from "@/services/promotions";
import type { CatalogProduct } from "@/services/catalog";
import "./promotion-campaigns.css";

type Values = { name: string; discountType: "PERCENT" | "FIXED"; discountValue: string; startsAt: string; endsAt: string; active: boolean };

function PromotionEditor({ promotion, products, loading, loadError, retry, close, saved }: {
  promotion: Promotion | null; products: CatalogProduct[]; loading: boolean; loadError: Error | null;
  retry: () => void; close: () => void; saved: () => Promise<void>;
}) {
  const [selected, setSelected] = useState<number[]>(promotion?.productIds ?? []);
  const [search, setSearch] = useState("");
  const [immediate, setImmediate] = useState(!promotion);
  const [formError, setFormError] = useState("");
  const { register, handleSubmit, control, setValue, formState: { errors } } = useForm<Values>({ defaultValues: promotion ? {
    name: promotion.name, discountType: promotion.discountType, discountValue: promotion.discountValue,
    startsAt: localDateTime(promotion.startsAt), endsAt: localDateTime(promotion.endsAt), active: promotion.active,
  } : { name: "", discountType: "PERCENT", discountValue: "10", startsAt: localDateTime(new Date().toISOString()), endsAt: promotionEndIn(7), active: true } });
  const [discountType, discountValue, endsAt, active] = useWatch({ control, name: ["discountType", "discountValue", "endsAt", "active"] });
  const chosen = products.filter(p => selected.includes(p.id));
  const filtered = products.filter(p => (p.lifecycleStatus === "ACTIVE" && Number(p.price) > 0 || selected.includes(p.id))
    && (p.name + " " + p.code).toLocaleLowerCase("vi").includes(search.trim().toLocaleLowerCase("vi")));
  const allChecked = !!filtered.length && filtered.every(p => selected.includes(p.id));
  const invalidPrice = discountType === "FIXED" && Number(discountValue) > 0 && chosen.some(p => Number(p.price) <= Number(discountValue));
  const save = useMutation({ mutationFn: (values: Values) => {
    const starts = immediate ? new Date() : new Date(values.startsAt), ends = new Date(values.endsAt);
    if (!Number.isFinite(starts.getTime()) || !Number.isFinite(ends.getTime()) || ends <= starts) throw new Error("Ngày kết thúc phải sau thời gian bắt đầu.");
    return promotionsApi.save(promotion?.id, {
    name: values.name.trim() || `Giảm ${values.discountValue}${values.discountType === "PERCENT" ? "%" : "đ"} cho ${selected.length} sản phẩm`,
    discountType: values.discountType, discountValue: values.discountValue, active: values.active,
    startsAt: starts.toISOString(), endsAt: ends.toISOString(), productIds: selected, expectedVersion: promotion?.version ?? 0,
  }); }, onSuccess: saved });
  const pending = save.isPending;
  const clearFeedback = () => { setFormError(""); save.reset(); };
  return <Dialog.Root open onOpenChange={open => { if (!open && !pending) close(); }}>
    <Dialog.Portal><Dialog.Overlay className="promotion-editor-overlay" />
      <Dialog.Content className="admin-product-dialog promotion-dialog" onEscapeKeyDown={e => { if (pending) e.preventDefault(); }} onInteractOutside={e => { if (pending) e.preventDefault(); }}>
        <header className="admin-product-dialog-head"><div><Dialog.Title>{promotion ? "Sửa khuyến mãi sản phẩm" : "Tạo khuyến mãi sản phẩm"}</Dialog.Title><Dialog.Description>Chọn sản phẩm, mức giảm và ngày kết thúc. Giá được áp dụng tự động.</Dialog.Description></div><Dialog.Close asChild><button type="button" className="admin-product-dialog-close" disabled={pending} aria-label="Đóng khuyến mãi"><X size={20} /></button></Dialog.Close></header>
        <form noValidate className="promotion-editor-form" onChange={clearFeedback} onSubmit={handleSubmit(values => {
          if (!selected.length) { setFormError("Chọn ít nhất một sản phẩm để áp dụng."); return; }
          if (selected.length !== chosen.length) { setFormError("Có sản phẩm không còn trong danh sách. Hãy tải lại danh sách trước khi lưu."); return; }
          if (chosen.some(p => promotionPrice(p.price, values.discountType, values.discountValue) === null)) { setFormError("Mức giảm chưa hợp lệ. Số tiền giảm phải nhỏ hơn giá của từng sản phẩm."); return; }
          save.mutate(values);
        }, () => setFormError("Vui lòng kiểm tra mức giảm và ngày kết thúc."))}>
          <div className="promotion-editor-scroll"><fieldset disabled={pending} className="promotion-fieldset">
            <section className="promotion-step"><h3><span>1</span> Chọn sản phẩm <small>{selected.length} đã chọn</small></h3>
              <label className="field promotion-search"><span className="sr-only">Tìm sản phẩm</span><Search size={17} aria-hidden="true" /><input type="search" value={search} onChange={e => setSearch(e.target.value)} placeholder="Tìm tên hoặc mã sản phẩm…" /></label>
              <div className="promotion-selection-toolbar"><label className="promotion-checkbox"><input type="checkbox" checked={allChecked} disabled={!filtered.length || loading || !!loadError} onChange={e => setSelected(ids => e.target.checked ? [...new Set([...ids, ...filtered.map(p => p.id)])].slice(0, 500) : ids.filter(id => !filtered.some(p => p.id === id)))} />Chọn kết quả đang hiển thị</label><button type="button" disabled={!selected.length} onClick={() => setSelected([])}>Bỏ chọn tất cả</button></div>
              {loading && <p role="status">Đang tải sản phẩm…</p>}
              {loadError && <div className="promotion-feedback" data-tone="error" role="alert">{loadError.message} <Button variant="outline" onClick={retry}>Tải lại</Button></div>}
              <div className="promotion-product-list">{filtered.map(product => <label className="promotion-product-option" key={product.id}>
                <input type="checkbox" checked={selected.includes(product.id)} disabled={!selected.includes(product.id) && selected.length >= 500} onChange={e => setSelected(ids => e.target.checked ? [...ids, product.id] : ids.filter(id => id !== product.id))} />
                <span><strong>{product.name}</strong><small>{product.code}{product.lifecycleStatus !== "ACTIVE" && " · Chưa mở bán"}</small></span><strong>{product.price ? formatPrice(product.price) : "Chưa có giá"}</strong>
              </label>)}</div>
              {!loading && !loadError && !filtered.length && <p>Không có sản phẩm phù hợp.</p>}
              {selected.length >= 500 && <p>Đã chọn tối đa 500 sản phẩm cho một đợt.</p>}
            </section>
            <section className="promotion-step"><h3><span>2</span> Giảm bao nhiêu?</h3>
              <div className="promotion-input-row"><label className="field">Cách giảm<select {...register("discountType")}><option value="PERCENT">Giảm theo phần trăm (%)</option><option value="FIXED">Giảm một số tiền (đ)</option></select></label>
                <label className="field">{discountType === "PERCENT" ? "Mức giảm (%)" : "Số tiền giảm mỗi sản phẩm (đ)"}<input type="number" min={1} max={discountType === "PERCENT" ? 99 : 999999999999} step={1} {...register("discountValue", { required: true, min: 1, max: discountType === "PERCENT" ? 99 : 999999999999, validate: value => Number.isSafeInteger(Number(value)) })} aria-invalid={!!errors.discountValue} /></label></div>
              <div className="promotion-presets" aria-label="Mức giảm gợi ý">{(discountType === "PERCENT" ? [10, 15, 20, 30] : [20000, 50000, 100000]).map(value => <button type="button" key={value} aria-pressed={Number(discountValue) === value} onClick={() => { setValue("discountValue", String(value), { shouldValidate: true }); clearFeedback(); }}>{discountType === "PERCENT" ? value + "%" : formatPrice(value)}</button>)}</div>
              {errors.discountValue && <p className="promotion-field-error" role="alert">{discountType === "PERCENT" ? "Nhập số nguyên từ 1 đến 99%." : "Nhập số tiền giảm hợp lệ."}</p>}
              {invalidPrice && <p className="promotion-field-error" role="alert">Số tiền giảm phải nhỏ hơn giá của tất cả sản phẩm đã chọn.</p>}
              {!!chosen.length && <div className="promotion-price-preview"><h4>Giá theo mức giảm này</h4>{chosen.slice(0, 3).map(p => { const price = promotionPrice(p.price, discountType, discountValue); return <div key={p.id}><span>{p.name}</span><span><del>{formatPrice(p.price ?? 0)}</del><ArrowRight size={14} aria-hidden="true" /><strong>{price === null ? "Kiểm tra mức giảm" : formatPrice(price)}</strong></span></div>; })}{chosen.length > 3 && <small>Và {chosen.length - 3} sản phẩm khác cùng mức giảm.</small>}<small>Nếu có ưu đãi khác tốt hơn, khách được giá thấp hơn.</small></div>}
            </section>
            <section className="promotion-step"><h3><span>3</span> Áp dụng đến khi nào?</h3>
              <label className="field">Ngày, giờ kết thúc<input type="datetime-local" {...register("endsAt", { required: true })} aria-invalid={!!errors.endsAt} /></label>
              <div className="promotion-presets" aria-label="Thời gian gợi ý">{[7, 14, 30].map(days => <button type="button" key={days} onClick={() => { setValue("endsAt", promotionEndIn(days), { shouldValidate: true }); clearFeedback(); }}>{days} ngày</button>)}</div>
              <p className="promotion-help">{immediate ? "Bắt đầu ngay sau khi lưu." : "Bắt đầu: " + dateLabel(promotion?.startsAt ?? null) + "."} Hết thời gian, hệ thống tự ngừng giảm giá.</p>
              <details className="promotion-optional"><summary>Đặt lịch bắt đầu, tên đợt và trạng thái</summary><div className="promotion-optional-fields">
                <label className="promotion-checkbox"><input type="checkbox" checked={immediate} onChange={e => setImmediate(e.target.checked)} />Bắt đầu ngay sau khi lưu</label>
                {!immediate && <label className="field">Thời gian bắt đầu<input type="datetime-local" {...register("startsAt")} /></label>}
                <label className="field">Tên đợt (để trống sẽ tự đặt)<input maxLength={160} placeholder="Ví dụ: Ưu đãi cuối tuần" {...register("name")} /></label>
                <label className="promotion-checkbox"><input type="checkbox" {...register("active")} />Bật khuyến mãi này</label>
              </div></details>
            </section>
          </fieldset></div>
          <footer className="promotion-editor-footer">{(formError || save.error) && <p role="alert" className="promotion-field-error">{formError || save.error?.message}</p>}
            <div><span>{selected.length} sản phẩm · {active ? immediate ? "Áp dụng ngay" : "Theo lịch đã chọn" : "Lưu ở trạng thái tắt"}{endsAt && <> · Đến {dateLabel(endsAt)}</>}</span><div className="promotion-actions"><Button variant="outline" disabled={pending} onClick={close}>Quay lại</Button><Button type="submit" variant="cobalt" disabled={pending || !selected.length || loading || !!loadError}>{pending ? "Đang lưu…" : promotion ? "Lưu thay đổi" : "Áp dụng khuyến mãi"}</Button></div></div>
          </footer>
        </form>
      </Dialog.Content>
    </Dialog.Portal>
  </Dialog.Root>;
}

export function PromotionCampaigns() {
  const confirm = useConfirmation(), client = useQueryClient();
  const { notice, notify, dismiss } = useActionNotice();
  const [editing, setEditing] = useState<Promotion | null | undefined>();
  const campaigns = useQuery({ queryKey: ["promotions"], queryFn: promotionsApi.list, refetchInterval: 60000 });
  const products = useQuery({ queryKey: ["catalog", "promotion-products"], queryFn: promotionsApi.products });
  const refresh = async () => { await Promise.all(["promotions", "catalog", "cart"].map(key => client.invalidateQueries({ queryKey: [key] }))); };
  const remove = useMutation({ mutationFn: promotionsApi.remove, onSuccess: async () => { notify("Đã xóa khuyến mãi. Giá các đơn đã đặt được giữ nguyên."); await refresh(); }, onError: async error => { notify(error.message, "error"); await refresh(); } });
  const toggle = useMutation({ mutationFn: (p: Promotion) => promotionsApi.save(p.id, { ...p, active: !p.active, expectedVersion: p.version }),
    onSuccess: async value => { notify(value.active ? "Đã bật khuyến mãi theo thời gian đã chọn." : "Đã tắt khuyến mãi. Sản phẩm ngừng áp dụng ưu đãi này."); await refresh(); }, onError: async error => { notify(error.message, "error"); await refresh(); } });
  const busy = remove.isPending || toggle.isPending;
  const edit = (promotion: Promotion | null) => { dismiss(); setEditing(promotion); };
  return <section className="promotion-campaigns" aria-labelledby="campaign-title">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={dismiss} />}
    <header className="admin-page-head"><div><h2 id="campaign-title">Giảm giá trực tiếp trên sản phẩm</h2><p>Khách tự nhận giá ưu đãi trên sản phẩm, giỏ hàng và khi đặt hàng.</p></div><Button className="admin-primary-action" disabled={busy} onClick={() => edit(null)}><Plus size={18} aria-hidden="true" />Tạo khuyến mãi</Button></header>
    <div className="promotion-guide"><span><Check size={17} aria-hidden="true" />Chọn sản phẩm</span><ArrowRight size={16} aria-hidden="true" /><span>Nhập mức giảm</span><ArrowRight size={16} aria-hidden="true" /><span>Chọn ngày kết thúc</span></div>
    {campaigns.isPending && <p role="status">Đang tải khuyến mãi…</p>}
    {campaigns.error && <div className="promotion-feedback" data-tone="error" role="alert">{campaigns.error.message} <Button variant="outline" onClick={() => void campaigns.refetch()}>Tải lại</Button></div>}
    {campaigns.data?.length === 0 && <div className="promotion-empty"><h3>Chưa có khuyến mãi sản phẩm</h3><p>Tạo một đợt, chọn những sản phẩm muốn giảm và hệ thống sẽ tự áp dụng.</p></div>}
    <div className="promotion-list">{campaigns.data?.map(p => <article className="admin-section promotion-record" key={p.id}>
      <div className="promotion-record-main"><div className="promotion-record-heading"><h3>{p.name}</h3><span className="promotion-status" data-status={p.status}>{promotionStatusLabels[p.status]}</span></div>
        <p className="promotion-discount">Giảm {p.discountType === "PERCENT" ? p.discountValue + "%" : formatPrice(p.discountValue)} <small>cho {p.productIds.length} sản phẩm</small></p>
        <p className="promotion-period"><CalendarDays size={16} aria-hidden="true" />{dateLabel(p.startsAt)} → {dateLabel(p.endsAt)}</p>
        <details><summary>Xem sản phẩm áp dụng</summary><ul>{p.productIds.map(id => <li key={id}>{products.data?.find(product => product.id === id)?.name ?? "Sản phẩm #" + id}</li>)}</ul></details>
      </div><div className="promotion-actions"><Button variant="outline" disabled={busy} onClick={() => edit(p)}>{p.status === "EXPIRED" ? "Sửa / Gia hạn" : "Sửa"}</Button>
        {Date.parse(p.endsAt) > campaigns.dataUpdatedAt && <Button variant="outline" disabled={busy} onClick={() => toggle.mutate(p)}>{p.active ? "Tắt" : "Bật"}</Button>}
        <Button variant="ghost" disabled={busy} onClick={async () => { if (await confirm({ title: "Xóa đợt ưu đãi?", description: `Bạn muốn xóa đợt “${p.name}”? Giá của các đơn đã đặt được giữ nguyên.`, confirmLabel: "Xóa đợt ưu đãi" })) remove.mutate(p); }}>Xóa</Button>
      </div>
    </article>)}</div>
    {!!campaigns.data?.length && <p className="promotion-help">Nếu một sản phẩm có nhiều ưu đãi cùng lúc, hệ thống chọn giá thấp nhất. Các đợt không cộng dồn với nhau.</p>}
    {editing !== undefined && <PromotionEditor promotion={editing} products={products.data ?? []} loading={products.isPending} loadError={products.error} retry={() => void products.refetch()} close={() => setEditing(undefined)} saved={async () => { setEditing(undefined); notify("Đã lưu khuyến mãi. Giá sẽ tự áp dụng trong thời gian đã chọn."); await refresh(); }} />}
  </section>;
}
