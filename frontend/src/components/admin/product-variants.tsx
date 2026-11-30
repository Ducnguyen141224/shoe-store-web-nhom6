import { useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useForm, useWatch } from "react-hook-form";
import { DataTable } from "@/components/admin/data-table";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { apiRequest } from "@/services/http";
import { dateTime } from "@/services/order-api";
import { json, updateVariant, useAttributes, type Attributes, type Variant, type CatalogProduct } from "@/services/catalog";
import { nextVariantOptions, suggestedSku } from "@/lib/product-defaults";
type Stock = { id: number; version: number; stockQuantity: number };
function StockEditor({ variant, productId, refresh }: { variant: Variant; productId: number; refresh: () => void }) {
  const [prevAvailable, setPrevAvailable] = useState(variant.availableQuantity);
  const [quantity, setQuantity] = useState(variant.availableQuantity), [reason, setReason] = useState("");
  if (prevAvailable !== variant.availableQuantity) {
    setPrevAvailable(variant.availableQuantity);
    setQuantity(variant.availableQuantity);
  }
  const key = useRef<{ quantity: number; key: string } | null>(null);
  const mutation = useMutation({ mutationKey: ["admin-product-write", productId], mutationFn: () => {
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
function VariantEditor({ variant, attributes, refresh, productId }: {
  variant: Variant;
  attributes?: Attributes;
  refresh: () => Promise<unknown>;
  productId: number;
}) {
  const { register, handleSubmit, formState } = useForm({
    values: {
      sku: variant.sku,
      colorId: String(variant.color.id),
      sizeId: String(variant.size.id),
    },
  });
  const mutation = useMutation({
    mutationKey: ["admin-product-write", productId],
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
    <StockEditor variant={variant} productId={productId} refresh={refresh} />
  </div>;
}

export function ProductVariants({ product, saved, setup = false }: { product: CatalogProduct; saved: (p: CatalogProduct) => void; setup?: boolean }) {
  const confirm = useConfirmation();
  const [editingId, setEditingId] = useState<number | null>(null);
  const client = useQueryClient(), attrs = useAttributes(true);
  const query = useQuery({ queryKey: ["admin-variants", product.id], queryFn: () => apiRequest<Variant[]>("/admin/products/" + product.id + "/variants") });
  const { register, handleSubmit, reset, resetField, setValue, getFieldState, control, formState: { dirtyFields } } = useForm<{ colorId: string; sizeId: string; sku: string; initialStock: string }>({ defaultValues: { colorId: "", sizeId: "", sku: "", initialStock: "0" } });
  const [colorId, sizeId, sku] = useWatch({ control, name: ["colorId", "sizeId", "sku"] });
  const selectedColor = attrs.data?.colors.find(color => color.active && String(color.id) === colorId);
  const selectedSize = attrs.data?.sizes.find(size => size.active && String(size.id) === sizeId);
  const skuSuggestion = selectedColor && selectedSize ? suggestedSku(product.code, selectedColor, selectedSize) : "";
  useEffect(() => {
    if (!attrs.data || !query.data) return;
    if (!selectedColor) {
      if (getFieldState("colorId").isDirty) return;
      const next = nextVariantOptions(attrs.data, query.data);
      if (next.colorId) { setValue("colorId", next.colorId); setValue("sizeId", next.sizeId); }
    } else if (!selectedSize || query.data.some(variant => variant.color.id === selectedColor.id && variant.size.id === selectedSize.id)) {
      if (!sizeId && getFieldState("sizeId").isDirty) return;
      const nextSize = attrs.data.sizes.find(size => size.active && !query.data.some(variant => variant.color.id === selectedColor.id && variant.size.id === size.id));
      if (String(nextSize?.id ?? "") !== sizeId) setValue("sizeId", String(nextSize?.id ?? ""));
    }
  }, [attrs.data, query.data, selectedColor, selectedSize, sizeId, getFieldState, setValue]);
  useEffect(() => { if (!dirtyFields.sku) setValue("sku", skuSuggestion); }, [skuSuggestion, dirtyFields.sku, setValue]);
  const refresh = async () => { await Promise.all([client.invalidateQueries({ queryKey: ["admin-variants", product.id] }), client.invalidateQueries({ queryKey: ["catalog"] }),
    apiRequest<CatalogProduct>("/admin/products/" + product.id).then(saved)]); };
  const create = useMutation({ mutationKey: ["admin-product-write", product.id], mutationFn: (v: { colorId: string; sizeId: string; sku: string; initialStock: string }) => json("/admin/products/" + product.id + "/variants", { productVersion: product.version, variants: [{ ...v, colorId: Number(v.colorId), sizeId: Number(v.sizeId), initialStock: Number(v.initialStock), active: true }] }), onSuccess: async (_, values) => {
    await refresh();
    const next = attrs.data ? nextVariantOptions(attrs.data, client.getQueryData<Variant[]>(["admin-variants", product.id]) ?? [], values.colorId) : { colorId: "", sizeId: "" };
    reset({ ...next, sku: "", initialStock: "0" });
  }, onError: refresh });
  const action = useMutation({ mutationKey: ["admin-product-write", product.id], mutationFn: ({ v, remove }: { v: Variant; remove: boolean }) => remove ? apiRequest("/admin/variants/" + v.variantId + "?version=" + v.version, { method: "DELETE" }) : json("/admin/variants/" + v.variantId, { version: v.version, active: !v.active }, "PATCH"), onSuccess: refresh, onError: refresh });
  const rows = (query.data ?? []).map(variant => ({ ...variant, _expanded: editingId === variant.variantId ? <VariantEditor variant={variant} productId={product.id} attributes={attrs.data} refresh={refresh} /> : null }));
  return <section className="grid gap-4"><h3 className="font-bold text-lg">{setup ? "Các mẫu màu và size" : "Biến thể và tồn kho"}</h3>
    {setup && <p className="catalog-setup-note">Mỗi màu và size là một mẫu riêng. SKU là mã riêng của mẫu đó; bạn có thể thêm nhiều mẫu trước khi tiếp tục.</p>}
    {query.isPending && <p role="status">Đang tải biến thể…</p>}{(query.error || attrs.error) && <p role="alert">{(query.error || attrs.error)?.message}</p>}
    <DataTable rows={rows} getKey={v => v.variantId} columns={[
      { key: "sku", label: "SKU", render: v => v.sku }, { key: "option", label: "Màu / Size", render: v => v.color.name + " / " + v.size.label },
      { key: "stock", label: "Tồn kho", render: v => v.availableQuantity },
      { key: "active", label: "Thao tác", render: v => <div className="flex flex-wrap gap-2"><Button variant="outline" aria-expanded={editingId === v.variantId} onClick={() => setEditingId(id => id === v.variantId ? null : v.variantId)}>{editingId === v.variantId ? "Đóng chỉnh sửa" : "Sửa"}</Button><Button disabled={action.isPending} onClick={() => action.mutate({ v, remove: false })}>{v.active ? "Ngừng bán" : "Kích hoạt"}</Button><Button variant="danger" disabled={action.isPending} onClick={async () => { if (await confirm({ title: "Xóa biến thể sản phẩm?", description: `Bạn muốn xóa biến thể ${v.sku}? Biến thể có dữ liệu liên quan sẽ được hệ thống kiểm tra trước khi xóa.`, confirmLabel: "Xóa biến thể" })) action.mutate({ v, remove: true }); }}>Xóa</Button></div> }
    ]} />
    <form className="grid gap-3 md:grid-cols-2" onSubmit={handleSubmit(v => create.mutate(v))}>
      <label className="field">Màu<select required {...register("colorId")}><option value="">Chọn màu</option>{attrs.data?.colors.filter(c => c.active).map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <label className="field">Size<select required {...register("sizeId")}><option value="">Chọn size</option>{attrs.data?.sizes.filter(s => s.active).map(s => { const exists = query.data?.some(variant => String(variant.color.id) === colorId && variant.size.id === s.id); return <option key={s.id} value={s.id} disabled={exists}>{s.system} {s.label}{exists ? " (đã có)" : ""}</option>; })}</select></label>
      <label className="field">SKU (mã riêng của mẫu)<input required maxLength={100} pattern="[A-Za-z0-9_\-]+" placeholder="Tự điền theo màu và size" {...register("sku")} /></label>
      <label className="field">Số lượng ban đầu<input required type="number" min={0} step={1} {...register("initialStock")} /></label>
      <p className="catalog-setup-note md:col-span-2">Màu và size được gợi ý từ các mẫu chưa có. SKU tự điền, bạn có thể sửa. Số lượng 0 nghĩa là chưa có hàng.</p>
      {skuSuggestion && sku !== skuSuggestion && <Button size="sm" variant="outline" title={skuSuggestion} onClick={() => resetField("sku", { defaultValue: skuSuggestion })}>Dùng SKU gợi ý</Button>}
      <Button type="submit" disabled={create.isPending || !attrs.data || !query.data || !selectedColor || !selectedSize}>{create.isPending ? "Đang thêm…" : "Thêm màu và size"}</Button>
    </form>{(create.error || action.error) && <p role="alert">{(create.error || action.error)?.message}</p>}
  </section>;
}
