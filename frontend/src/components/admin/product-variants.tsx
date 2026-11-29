import { useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { DataTable } from "@/components/admin/data-table";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { dateTime } from "@/services/order-api";
import { json, updateVariant, useAttributes, type Attributes, type Variant, type CatalogProduct } from "@/services/catalog";
type Stock = { id: number; version: number; stockQuantity: number };
type RefreshVariants = () => Promise<unknown>;

function StockEditor({ variant, refresh }: { variant: Variant; refresh: RefreshVariants }) {
  const [previousQuantity, setPreviousQuantity] = useState(variant.availableQuantity);
  const [quantity, setQuantity] = useState(variant.availableQuantity), [reason, setReason] = useState("");
  if (previousQuantity !== variant.availableQuantity) {
    setPreviousQuantity(variant.availableQuantity);
    setQuantity(variant.availableQuantity);
  }
  const key = useRef<{ quantity: number; version: number; key: string } | null>(null);
  const history = useQuery({ queryKey: ["inventory-history", variant.variantId], queryFn: () => apiRequest<{ id: number; deltaQuantity: number; reason: string; occurredAt: string }[]>("/inventory/movements/" + variant.variantId), enabled: false });
  const mutation = useMutation({ mutationFn: () => {
    if (!key.current || key.current.quantity !== quantity || key.current.version !== variant.version) {
      key.current = { quantity, version: variant.version, key: crypto.randomUUID() };
    }
    return json<Stock>("/inventory/adjust", { variantId: variant.variantId, newQuantity: quantity, expectedVersion: variant.version, reason, operationKey: key.current.key });
  }, onSuccess: async () => {
    setReason("");
    await refresh();
    if (history.data) await history.refetch();
  }, onError: refresh });
  return <section><h4 className="font-semibold">Điều chỉnh tồn kho</h4>
    <form className="grid gap-2 py-3" onSubmit={e => { e.preventDefault(); mutation.mutate(); }}>
    <label className="field">Tồn thực tế<input type="number" min={0} step={1} required value={quantity} onChange={e => setQuantity(Number(e.target.value))} /></label>
    <label className="field">Lý do<input required maxLength={500} value={reason} onChange={e => setReason(e.target.value)} /></label>
    <Button type="submit" disabled={mutation.isPending || quantity === variant.availableQuantity}>Lưu tồn kho</Button>
  </form>{mutation.error && <p role="alert">{mutation.error.message}</p>}
    {mutation.isSuccess && <p role="status">Đã cập nhật tồn kho.</p>}
    <Button variant="outline" onClick={() => void history.refetch()}>Tải lịch sử</Button>
    {history.error && <p role="alert">{history.error.message}</p>}
    {history.data && !history.data.length && <p>Chưa có biến động.</p>}
    {history.data?.map((m, i) => <p key={m.id ?? i}>{dateTime(m.occurredAt)} · {m.deltaQuantity > 0 ? "+" : ""}{m.deltaQuantity} · {m.reason}</p>)}
  </section>;
}

function VariantEditor({ variant, attributes, refresh }: {
  variant: Variant;
  attributes?: Attributes;
  refresh: RefreshVariants;
}) {
  const { register, handleSubmit, formState } = useForm({
    values: {
      sku: variant.sku,
      colorId: String(variant.color.id),
      sizeId: String(variant.size.id),
    },
  });
  const mutation = useMutation({
    mutationFn: (values: { sku: string; colorId: string; sizeId: string }) =>
      updateVariant(variant.variantId, {
        version: variant.version,
        active: variant.active,
        details: { sku: values.sku, colorId: Number(values.colorId), sizeId: Number(values.sizeId) },
      }),
    onSuccess: refresh,
    onError: refresh,
  });
  const colors = attributes?.colors.filter(c => c.active || c.id === variant.color.id) ?? [variant.color];
  const sizes = attributes?.sizes.filter(s => s.active || s.id === variant.size.id) ?? [variant.size];

  return <div className="grid gap-6 p-4 md:grid-cols-2">
    <section>
      <h4 className="font-semibold">Thông tin biến thể</h4>
      <p>Chỉ sửa được SKU, màu và size khi biến thể chưa có trong đơn hàng.</p>
      <form className="grid gap-2 py-3" onSubmit={handleSubmit(values => mutation.mutate(values))}>
        <label className="field">SKU
          <input required maxLength={100} pattern={"[A-Za-z0-9_\\-]+"} {...register("sku")} />
        </label>
        <label className="field">Màu
          <select required {...register("colorId")}>
            {colors.map(c => <option key={c.id} value={c.id}>{c.name}{c.active ? "" : " (đã ẩn)"}</option>)}
          </select>
        </label>
        <label className="field">Size
          <select required {...register("sizeId")}>
            {sizes.map(s => <option key={s.id} value={s.id}>{s.system} {s.label}{s.active ? "" : " (đã ẩn)"}</option>)}
          </select>
        </label>
        <Button type="submit" disabled={mutation.isPending || !formState.isDirty}>Lưu thông tin</Button>
      </form>
      {mutation.error && <p role="alert">{mutation.error.message}</p>}
      {mutation.isSuccess && <p role="status">Đã cập nhật thông tin biến thể.</p>}
    </section>
    <StockEditor variant={variant} refresh={refresh} />
  </div>;
}

export function ProductVariants({ product, saved }: { product: CatalogProduct; saved: (p: CatalogProduct) => void }) {
  const client = useQueryClient(), attrs = useAttributes(true);
  const [editingId, setEditingId] = useState<number | null>(null);
  const query = useQuery({ queryKey: ["admin-variants", product.id], queryFn: () => apiRequest<Variant[]>("/admin/products/" + product.id + "/variants") });
  const { register, handleSubmit, reset } = useForm<{ colorId: string; sizeId: string; sku: string; initialStock: string }>();
  const refresh = () => Promise.allSettled([
    client.invalidateQueries({ queryKey: ["admin-variants", product.id] }),
    client.invalidateQueries({ queryKey: ["catalog"] }),
    apiRequest<CatalogProduct>("/admin/products/" + product.id).then(saved),
  ]);
  const create = useMutation({ mutationFn: (v: { colorId: string; sizeId: string; sku: string; initialStock: string }) => json("/admin/products/" + product.id + "/variants", { productVersion: product.version, variants: [{ ...v, colorId: Number(v.colorId), sizeId: Number(v.sizeId), initialStock: Number(v.initialStock), active: true }] }), onSuccess: () => { reset(); return refresh(); }, onError: refresh });
  const action = useMutation({
    mutationFn: ({ v, remove }: { v: Variant; remove: boolean }) => remove
      ? apiRequest("/admin/variants/" + v.variantId + "?version=" + v.version, { method: "DELETE" })
      : updateVariant(v.variantId, { version: v.version, active: !v.active }),
    onSuccess: (_, { v, remove }) => {
      if (remove) setEditingId(id => id === v.variantId ? null : id);
      return refresh();
    },
    onError: refresh,
  });
  const rows = (query.data ?? []).map(variant => ({
    ...variant,
    _expanded: editingId === variant.variantId
      ? <VariantEditor variant={variant} attributes={attrs.data} refresh={refresh} />
      : null,
  }));
  return <section className="grid gap-4"><h3 className="font-bold text-lg">Biến thể và tồn kho</h3>
    {query.isPending && <p role="status">Đang tải biến thể…</p>}{(query.error || attrs.error) && <p role="alert">{(query.error || attrs.error)?.message}</p>}
    <DataTable rows={rows} getKey={v => v.variantId} columns={[
      { key: "sku", label: "SKU", render: v => v.sku }, { key: "option", label: "Màu / Size", render: v => v.color.name + " / " + v.size.label },
      { key: "stock", label: "Tồn kho", render: v => v.availableQuantity },
      { key: "active", label: "Thao tác", render: v => <div className="flex flex-wrap gap-2">
        <Button variant="outline" aria-expanded={editingId === v.variantId} onClick={() => setEditingId(id => id === v.variantId ? null : v.variantId)}>
          {editingId === v.variantId ? "Đóng chỉnh sửa" : "Sửa"}
        </Button>
        <Button disabled={action.isPending} onClick={() => action.mutate({ v, remove: false })}>{v.active ? "Ngừng bán" : "Kích hoạt"}</Button>
        <Button variant="danger" disabled={action.isPending} onClick={() => { if (window.confirm("Xóa biến thể " + v.sku + "?")) action.mutate({ v, remove: true }); }}>Xóa</Button>
      </div> }
    ]} />
    <form className="grid gap-3 md:grid-cols-2" onSubmit={handleSubmit(v => create.mutate(v))}>
      <label className="field">Màu<select required {...register("colorId")}><option value="">Chọn màu</option>{attrs.data?.colors.filter(c => c.active).map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <label className="field">Size<select required {...register("sizeId")}><option value="">Chọn size</option>{attrs.data?.sizes.filter(s => s.active).map(s => <option key={s.id} value={s.id}>{s.system} {s.label}</option>)}</select></label>
      <label className="field">SKU<input required maxLength={100} {...register("sku")} /></label>
      <label className="field">Tồn ban đầu<input required type="number" min={0} step={1} {...register("initialStock")} /></label><Button type="submit" disabled={create.isPending}>Thêm biến thể</Button>
    </form>{(create.error || action.error) && <p role="alert">{(create.error || action.error)?.message}</p>}
  </section>;
}
