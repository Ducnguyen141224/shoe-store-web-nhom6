import { useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { DataTable } from "@/components/admin/data-table";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { dateTime } from "@/services/order-api";
import { json, useAttributes, type Variant, type CatalogProduct } from "@/services/catalog";
type Stock = { id: number; version: number; stockQuantity: number };
function StockEditor({ variant, refresh }: { variant: Variant; refresh: () => void }) {
  const [prevAvailable, setPrevAvailable] = useState(variant.availableQuantity);
  const [quantity, setQuantity] = useState(variant.availableQuantity), [reason, setReason] = useState("");
  if (prevAvailable !== variant.availableQuantity) {
    setPrevAvailable(variant.availableQuantity);
    setQuantity(variant.availableQuantity);
  }
  const key = useRef<{ quantity: number; key: string } | null>(null);
  const mutation = useMutation({ mutationFn: () => {
    if (!key.current || key.current.quantity !== quantity) key.current = { quantity, key: crypto.randomUUID() };
    return json<Stock>("/inventory/adjust", { variantId: variant.variantId, newQuantity: quantity, expectedVersion: variant.version, reason, operationKey: key.current.key });
  }, onSuccess: refresh, onError: refresh });
  const history = useQuery({ queryKey: ["inventory-history", variant.variantId], queryFn: () => apiRequest<{ id: number; deltaQuantity: number; reason: string; occurredAt: string }[]>("/inventory/movements/" + variant.variantId), enabled: false });
  return <details><summary>Điều chỉnh / Lịch sử tồn kho</summary><form className="grid gap-2 py-3" onSubmit={e => { e.preventDefault(); mutation.mutate(); }}>
    <label className="field">Tồn thực tế<input type="number" min={0} required value={quantity} onChange={e => setQuantity(Number(e.target.value))} /></label>
    <label className="field">Lý do<input required maxLength={500} value={reason} onChange={e => setReason(e.target.value)} /></label>
    <Button type="submit" disabled={mutation.isPending || quantity === variant.availableQuantity}>Lưu tồn kho</Button>
  </form>{mutation.error && <p role="alert">{mutation.error.message}</p>}
    <Button variant="outline" onClick={() => void history.refetch()}>Tải lịch sử</Button>
    {history.error && <p role="alert">{history.error.message}</p>}
    {history.data && !history.data.length && <p>Chưa có biến động.</p>}
    {history.data?.map((m, i) => <p key={m.id ?? i}>{dateTime(m.occurredAt)} · {m.deltaQuantity > 0 ? "+" : ""}{m.deltaQuantity} · {m.reason}</p>)}
  </details>;
}
export function ProductVariants({ product, saved }: { product: CatalogProduct; saved: (p: CatalogProduct) => void }) {
  const client = useQueryClient(), attrs = useAttributes(true);
  const query = useQuery({ queryKey: ["admin-variants", product.id], queryFn: () => apiRequest<Variant[]>("/admin/products/" + product.id + "/variants") });
  const { register, handleSubmit, reset } = useForm<{ colorId: string; sizeId: string; sku: string; initialStock: string }>();
  const refresh = () => { void client.invalidateQueries({ queryKey: ["admin-variants", product.id] }); void client.invalidateQueries({ queryKey: ["catalog"] });
    void apiRequest<CatalogProduct>("/admin/products/" + product.id).then(saved); };
  const create = useMutation({ mutationFn: (v: { colorId: string; sizeId: string; sku: string; initialStock: string }) => json("/admin/products/" + product.id + "/variants", { productVersion: product.version, variants: [{ ...v, colorId: Number(v.colorId), sizeId: Number(v.sizeId), initialStock: Number(v.initialStock), active: true }] }), onSuccess: () => { reset(); refresh(); }, onError: refresh });
  const action = useMutation({ mutationFn: ({ v, remove }: { v: Variant; remove: boolean }) => remove ? apiRequest("/admin/variants/" + v.variantId + "?version=" + v.version, { method: "DELETE" }) : json("/admin/variants/" + v.variantId, { version: v.version, active: !v.active }, "PATCH"), onSuccess: refresh, onError: refresh });
  return <section className="grid gap-4"><h3 className="font-bold text-lg">Biến thể và tồn kho</h3>
    {query.isPending && <p role="status">Đang tải biến thể…</p>}{(query.error || attrs.error) && <p role="alert">{(query.error || attrs.error)?.message}</p>}
    <DataTable rows={query.data ?? []} getKey={v => v.variantId} columns={[
      { key: "sku", label: "SKU", render: v => v.sku }, { key: "option", label: "Màu / Size", render: v => v.color.name + " / " + v.size.label },
      { key: "stock", label: "Tồn kho", render: v => <>{v.availableQuantity}<StockEditor key={v.variantId} variant={v} refresh={refresh} /></> },
      { key: "active", label: "Thao tác", render: v => <div className="flex flex-wrap gap-2"><Button disabled={action.isPending} onClick={() => action.mutate({ v, remove: false })}>{v.active ? "Ngừng bán" : "Kích hoạt"}</Button><Button variant="danger" disabled={action.isPending} onClick={() => { if (window.confirm("Xóa biến thể " + v.sku + "?")) action.mutate({ v, remove: true }); }}>Xóa</Button></div> }
    ]} />
    <form className="grid gap-3 md:grid-cols-2" onSubmit={handleSubmit(v => create.mutate(v))}>
      <label className="field">Màu<select required {...register("colorId")}><option value="">Chọn màu</option>{attrs.data?.colors.filter(c => c.active).map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <label className="field">Size<select required {...register("sizeId")}><option value="">Chọn size</option>{attrs.data?.sizes.filter(s => s.active).map(s => <option key={s.id} value={s.id}>{s.system} {s.label}</option>)}</select></label>
      <label className="field">SKU<input required maxLength={100} {...register("sku")} /></label>
      <label className="field">Tồn ban đầu<input required type="number" min={0} step={1} {...register("initialStock")} /></label><Button type="submit" disabled={create.isPending}>Thêm biến thể</Button>
    </form>{(create.error || action.error) && <p role="alert">{(create.error || action.error)?.message}</p>}
  </section>;
}
