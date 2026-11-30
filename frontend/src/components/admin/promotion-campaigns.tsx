import { useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { formatPrice } from "@/lib/format";
import { promotionsApi, type Promotion } from "@/services/promotions";
import "./promotion-campaigns.css";

type Values = { name: string; discountType: "PERCENT" | "FIXED"; discountValue: string; startsAt: string; endsAt: string; active: boolean };
const localTime = (iso: string) => {
  const date = new Date(iso);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
};
const statusLabels = { DISABLED: "Đã tắt", SCHEDULED: "Sắp diễn ra", EXPIRED: "Đã kết thúc", RUNNING: "Đang áp dụng" };

export function PromotionCampaigns() {
  const confirm = useConfirmation();
  const client = useQueryClient();
  const campaigns = useQuery({ queryKey: ["promotions"], queryFn: promotionsApi.list, refetchInterval: 60000 });
  const products = useQuery({ queryKey: ["catalog", "promotion-products"], queryFn: promotionsApi.products });
  const [editing, setEditing] = useState<Promotion | null | undefined>();
  const [selected, setSelected] = useState<number[]>([]);
  const [search, setSearch] = useState("");
  const [message, setMessage] = useState("");
  const [formError, setFormError] = useState("");
  const { register, handleSubmit, reset, control } = useForm<Values>();
  const discountType = useWatch({ control, name: "discountType" });
  const refresh = async () => {
    await Promise.all([
      client.invalidateQueries({ queryKey: ["promotions"] }),
      client.invalidateQueries({ queryKey: ["catalog"] }),
      client.invalidateQueries({ queryKey: ["cart"] }),
    ]);
  };
  const save = useMutation({
    mutationFn: (values: Values) => promotionsApi.save(editing?.id, {
      ...values, productIds: selected, expectedVersion: editing?.version ?? 0,
      startsAt: new Date(values.startsAt).toISOString(), endsAt: new Date(values.endsAt).toISOString(),
    }),
    onSuccess: async () => { setEditing(undefined); setMessage("Đã lưu đợt khuyến mãi. Giá được áp dụng tự động trong thời gian hiệu lực."); await refresh(); },
  });
  const remove = useMutation({
    mutationFn: promotionsApi.remove,
    onSuccess: async () => { setMessage("Đã xóa đợt khuyến mãi. Giá của các đơn đã đặt được giữ nguyên."); await refresh(); },
  });
  const edit = (promotion: Promotion | null) => {
    save.reset(); remove.reset(); setMessage(""); setFormError(""); setSearch(""); setEditing(promotion);
    setSelected(promotion?.productIds ?? []);
    reset(promotion ? { ...promotion, startsAt: localTime(promotion.startsAt), endsAt: localTime(promotion.endsAt) } : {
      name: "", discountType: "PERCENT", discountValue: "10", active: true,
      startsAt: localTime(new Date().toISOString()), endsAt: localTime(new Date(Date.now() + 7 * 86400000).toISOString()),
    });
  };
  const filtered = products.data?.filter(product => (product.name + " " + product.code).toLocaleLowerCase("vi").includes(search.toLocaleLowerCase("vi"))) ?? [];
  const pending = save.isPending || remove.isPending;
  return <section className="promotion-campaigns" aria-labelledby="campaign-title">
    <header className="admin-page-head"><div><h2 id="campaign-title">Ưu đãi theo đợt</h2>
      <p>Chọn sản phẩm và thời gian áp dụng. Nếu các đợt trùng nhau, khách nhận mức giá tốt nhất.</p></div>
      <Button className="admin-primary-action" disabled={pending} onClick={() => edit(null)}>Thêm đợt ưu đãi</Button></header>
    {message && <p role="status">{message}</p>}
    {campaigns.isPending && <p role="status">Đang tải các đợt ưu đãi…</p>}
    {(campaigns.error || remove.error) && <p role="alert">{(campaigns.error || remove.error)?.message}</p>}
    {campaigns.isError && <Button variant="outline" onClick={() => void campaigns.refetch()}>Thử lại</Button>}
    {campaigns.data?.length === 0 && <div className="admin-section"><p>Chưa có đợt ưu đãi. Tạo đợt đầu tiên để giảm giá trực tiếp cho sản phẩm.</p></div>}
    <div className="promotion-list">{campaigns.data?.map(promotion => <article className="admin-section promotion-record" key={promotion.id}>
      <div><h3>{promotion.name}</h3><p><strong>{promotion.discountType === "PERCENT" ? promotion.discountValue + "%" : formatPrice(promotion.discountValue)}</strong>
        {" · "}{promotion.productIds.length} sản phẩm · {statusLabels[promotion.status]}</p>
        <p>{new Date(promotion.startsAt).toLocaleString("vi-VN")} — {new Date(promotion.endsAt).toLocaleString("vi-VN")}</p>
        <details><summary>Sản phẩm áp dụng</summary><ul>{promotion.productIds.map(id => <li key={id}>{products.data?.find(p => p.id === id)?.name ?? "Sản phẩm #" + id}</li>)}</ul></details>
      </div>
      <div className="promotion-actions"><Button variant="outline" disabled={pending} onClick={() => edit(promotion)}>Sửa / Bật tắt</Button>
        <Button variant="outline" disabled={pending} onClick={async () => {
          if (await confirm({ title: "Xóa đợt ưu đãi?", description: `Bạn muốn xóa đợt “${promotion.name}”? Giá của các đơn đã đặt được giữ nguyên.`, confirmLabel: "Xóa đợt ưu đãi" })) {
            if (editing?.id === promotion.id) setEditing(undefined);
            setMessage(""); remove.mutate(promotion);
          }
        }}>Xóa</Button></div>
    </article>)}</div>
    {editing !== undefined && <form className="admin-form-section" onSubmit={handleSubmit(values => {
      setFormError("");
      if (!selected.length) { setFormError("Vui lòng chọn ít nhất một sản phẩm."); return; }
      if (new Date(values.endsAt) <= new Date(values.startsAt)) { setFormError("Thời gian kết thúc phải sau thời gian bắt đầu."); return; }
      save.mutate(values);
    })}>
      <h3>{editing ? "Chỉnh sửa đợt ưu đãi" : "Tạo đợt ưu đãi"}</h3>
      <fieldset disabled={pending} className="promotion-fieldset">
        <div className="admin-form-grid">
          <label className="field">Tên đợt<input required maxLength={160} {...register("name")} placeholder="Ví dụ: Ưu đãi cuối tuần" /></label>
          <label className="field">Hình thức giảm<select {...register("discountType")}><option value="PERCENT">Giảm theo phần trăm</option><option value="FIXED">Giảm theo số tiền / sản phẩm</option></select></label>
          <label className="field">{discountType === "PERCENT" ? "Phần trăm giảm" : "Số tiền giảm (đ)"}<input required type="number" min={1} max={discountType === "PERCENT" ? 99 : 999999999999} step={1} {...register("discountValue")} /></label>
          <label className="field">Bắt đầu<input required type="datetime-local" {...register("startsAt")} /></label>
          <label className="field">Kết thúc<input required type="datetime-local" {...register("endsAt")} /></label>
          <label className="promotion-checkbox"><input type="checkbox" {...register("active")} /> Bật đợt ưu đãi</label>
        </div>
        <div className="promotion-selection"><h4>Sản phẩm áp dụng ({selected.length}/500)</h4>
          <label className="field">Tìm sản phẩm<input type="search" value={search} onChange={event => setSearch(event.target.value)} placeholder="Tên hoặc mã sản phẩm" /></label>
          {products.isPending && <p role="status">Đang tải sản phẩm…</p>}
          {products.error && <p role="alert">{products.error.message} <Button type="button" variant="outline" onClick={() => void products.refetch()}>Thử lại</Button></p>}
          <div className="promotion-product-list">{filtered.map(product => <label className="promotion-checkbox" key={product.id}>
            <input type="checkbox" checked={selected.includes(product.id)} disabled={!selected.includes(product.id) && selected.length >= 500} onChange={event => setSelected(ids => event.target.checked ? [...ids, product.id] : ids.filter(id => id !== product.id))} />
            <span><strong>{product.name}</strong><small>{product.code} · {formatPrice(product.price ?? 0)} · {product.lifecycleStatus === "ACTIVE" ? "Đang bán" : "Chưa mở bán"}</small></span>
          </label>)}</div>
          {!products.isPending && !products.isError && !filtered.length && <p>Không có sản phẩm phù hợp.</p>}
        </div>
        {(formError || save.error) && <p role="alert">{formError || save.error?.message}</p>}
        <div className="promotion-actions"><Button type="submit" disabled={pending || !selected.length || products.isPending || products.isError}>{save.isPending ? "Đang lưu…" : "Lưu đợt ưu đãi"}</Button>
          <Button type="button" variant="outline" onClick={() => setEditing(undefined)}>Hủy</Button></div>
      </fieldset>
    </form>}
  </section>;
}
