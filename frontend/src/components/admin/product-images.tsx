import { useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { apiRequest, apiAsset } from "@/services/http";
import { json, useAttributes, type CatalogProduct, type CatalogImage, type Variant } from "@/services/catalog";
type Images = { productVersion: number; images: CatalogImage[] };
export function ProductImages({ product, saved }: { product: CatalogProduct; saved: (p: CatalogProduct) => void }) {
  const confirm = useConfirmation();
  const client = useQueryClient(), attrs = useAttributes(true);
  const [file, setFile] = useState<File>(), [customAlt, setCustomAlt] = useState<string | null>(null), [chosenColor, setChosenColor] = useState<string | null>(null);
  const variants = useQuery({ queryKey: ["admin-variants", product.id], queryFn: () => apiRequest<Variant[]>(`/admin/products/${product.id}/variants`) });
  const variantColors = [...new Set(variants.data?.filter(variant => variant.active && variant.color.active).map(variant => variant.color.id))];
  const color = chosenColor ?? (variantColors.length === 1 ? String(variantColors[0]) : "");
  const colorName = attrs.data?.colors.find(option => String(option.id) === color)?.name;
  const alt = customAlt ?? (product.name + (colorName ? " - " + colorName : "")).slice(0, 200);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const path = "/admin/products/" + product.id + "/images";
  const query = useQuery({ queryKey: ["admin-images", product.id], queryFn: () => apiRequest<Images>(path) });
  const refresh = async () => {
    await Promise.all([
      client.invalidateQueries({ queryKey: ["admin-images", product.id] }),
      client.invalidateQueries({ queryKey: ["catalog"] }),
      apiRequest<CatalogProduct>("/admin/products/" + product.id).then(saved),
    ]);
  };
  const upload = useMutation({
    mutationKey: ["admin-product-write", product.id],
    mutationFn: () => {
      const body = new FormData();
      body.append("file", file!);
      return apiRequest(path + "?productVersion=" + product.version + "&altText=" + encodeURIComponent(alt) + (color ? "&colorId=" + color : ""), { method: "POST", body });
    },
    onSuccess: async () => {
      setFile(undefined);
      setCustomAlt(null);
      setChosenColor(null);
      if (fileInputRef.current) fileInputRef.current.value = "";
      await refresh();
    },
    onError: refresh,
  });
  const action = useMutation({ mutationKey: ["admin-product-write", product.id], mutationFn: ({ image, remove, position }: { image: CatalogImage; remove?: boolean; position?: number }) => remove
    ? apiRequest("/admin/product-images/" + image.id + "?version=" + image.version, { method: "DELETE" })
    : json("/admin/product-images/" + image.id, { version: image.version, altText: image.altText, position: position ?? image.position, primaryImage: position === undefined ? true : image.primaryImage }, "PATCH"), onSuccess: refresh, onError: refresh });
  return <section className="grid gap-4"><h3 className="font-bold text-lg">Ảnh sản phẩm</h3><p className="catalog-setup-note">Ảnh đầu tiên tự làm ảnh đại diện. Chọn PNG, JPEG hoặc WebP, tối đa 8 MB mỗi ảnh.</p>
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{query.data?.images.map(image => <div key={image.id} className="catalog-image-card">
      <div className="catalog-image-preview"><ProductMedia index={image.spriteIndex ?? 0} src={apiAsset(image.url)} alt={image.altText} /></div>
      <p>{image.altText || "Ảnh sản phẩm"} · Vị trí {image.position}{image.primaryImage && " · Ảnh chính"}</p>
      <div className="flex flex-wrap gap-2"><Button disabled={action.isPending || image.primaryImage} onClick={() => action.mutate({ image })}>Đặt ảnh chính</Button>
        <Button variant="outline" disabled={action.isPending || image.position === 0} onClick={() => action.mutate({ image, position: Math.max(0, image.position - 1) })}>Đưa lên trước</Button>
        <Button variant="danger" disabled={action.isPending} onClick={async () => { if (await confirm({ title: "Xóa ảnh sản phẩm?", description: "Ảnh này sẽ được gỡ khỏi sản phẩm. Bạn có thể tải ảnh khác lên sau khi xóa.", confirmLabel: "Xóa ảnh" })) action.mutate({ image, remove: true }); }}>Xóa</Button></div>
    </div>)}</div>
    {query.data && !query.data.images.length && <p>Chưa có ảnh.</p>}
    <form onSubmit={e => { e.preventDefault(); upload.mutate(); }} className="grid gap-3">
      <label className="field">Ảnh mới<input ref={fileInputRef} type="file" required accept="image/png,image/jpeg,image/webp" onChange={e => setFile(e.target.files?.[0])} /></label>
      <label className="field">Mô tả ảnh<input maxLength={200} value={alt} onChange={e => setCustomAlt(e.target.value)} /></label>
      <label className="field">Màu liên quan<select value={color} onChange={e => setChosenColor(e.target.value)}><option value="">Ảnh chung</option>{attrs.data?.colors.filter(option => option.active).map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <p className="catalog-setup-note">Mô tả ảnh được gợi ý từ tên sản phẩm. Nếu chỉ có một màu đang bán, màu đó được chọn sẵn; bạn có thể đổi sang ảnh chung.</p>
      <Button type="submit" disabled={upload.isPending || !file}>{upload.isPending ? "Đang tải ảnh…" : "Tải ảnh lên"}</Button>
    </form>{(query.error || upload.error || action.error) && <p role="alert">{(query.error || upload.error || action.error)?.message}</p>}
  </section>;
}
