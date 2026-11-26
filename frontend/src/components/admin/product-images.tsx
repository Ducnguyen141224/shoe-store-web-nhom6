import { useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";
import { apiRequest, apiAsset } from "@/services/http";
import { json, useAttributes, type CatalogProduct, type CatalogImage } from "@/services/catalog";
type Images = { productVersion: number; images: CatalogImage[] };
export function ProductImages({ product, saved }: { product: CatalogProduct; saved: (p: CatalogProduct) => void }) {
  const client = useQueryClient(), attrs = useAttributes(true);
  const [file, setFile] = useState<File>(), [alt, setAlt] = useState(""), [color, setColor] = useState("");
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
    mutationFn: () => {
      const body = new FormData();
      body.append("file", file!);
      return apiRequest(path + "?productVersion=" + product.version + "&altText=" + encodeURIComponent(alt) + (color ? "&colorId=" + color : ""), { method: "POST", body });
    },
    onSuccess: async () => {
      setFile(undefined);
      setAlt("");
      setColor("");
      if (fileInputRef.current) fileInputRef.current.value = "";
      await refresh();
    },
    onError: refresh,
  });
  const action = useMutation({ mutationFn: ({ image, remove, position }: { image: CatalogImage; remove?: boolean; position?: number }) => remove
    ? apiRequest("/admin/product-images/" + image.id + "?version=" + image.version, { method: "DELETE" })
    : json("/admin/product-images/" + image.id, { version: image.version, altText: image.altText, position: position ?? image.position, primaryImage: position === undefined ? true : image.primaryImage }, "PATCH"), onSuccess: refresh, onError: refresh });
  return <section className="grid gap-4"><h3 className="font-bold text-lg">Ảnh sản phẩm</h3>
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{query.data?.images.map(image => <div key={image.id} className="catalog-image-card">
      <div className="catalog-image-preview"><ProductMedia index={image.spriteIndex ?? 0} src={apiAsset(image.url)} alt={image.altText} /></div>
      <p>{image.altText || "Ảnh sản phẩm"} · Vị trí {image.position}{image.primaryImage && " · Ảnh chính"}</p>
      <div className="flex flex-wrap gap-2"><Button disabled={action.isPending || image.primaryImage} onClick={() => action.mutate({ image })}>Đặt ảnh chính</Button>
        <Button variant="outline" disabled={action.isPending || image.position === 0} onClick={() => action.mutate({ image, position: Math.max(0, image.position - 1) })}>Đưa lên trước</Button>
        <Button variant="danger" disabled={action.isPending} onClick={() => { if (window.confirm("Xóa ảnh này?")) action.mutate({ image, remove: true }); }}>Xóa</Button></div>
    </div>)}</div>
    {query.data && !query.data.images.length && <p>Chưa có ảnh.</p>}
    <form onSubmit={e => { e.preventDefault(); upload.mutate(); }} className="grid gap-3">
      <label className="field">Ảnh mới<input ref={fileInputRef} type="file" required accept="image/png,image/jpeg,image/webp" onChange={e => setFile(e.target.files?.[0])} /></label>
      <label className="field">Mô tả ảnh<input maxLength={200} value={alt} onChange={e => setAlt(e.target.value)} /></label>
      <label className="field">Màu liên quan<select value={color} onChange={e => setColor(e.target.value)}><option value="">Ảnh chung</option>{attrs.data?.colors.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <Button type="submit" disabled={upload.isPending || !file}>Tải ảnh lên</Button>
    </form>{(query.error || upload.error || action.error) && <p role="alert">{(query.error || upload.error || action.error)?.message}</p>}
  </section>;
}
