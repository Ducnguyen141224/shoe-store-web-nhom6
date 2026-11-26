import * as Dialog from "@radix-ui/react-dialog";
import { Boxes, Check, Image, Layers3, X } from "lucide-react";
import { useEffect, useId, useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { ProductVariants } from "@/components/admin/product-variants";
import { ProductImages } from "@/components/admin/product-images";
import { Button } from "@/components/ui/button";
import { json, useCategories, type CatalogProduct } from "@/services/catalog";

type Values = { categoryId: string; code: string; name: string; slug: string; description: string; material: string; gender: string; price: string; compareAtPrice: string };
type Section = "information" | "variants" | "images";
export function ProductEditor({ product, close, saved }: { product: CatalogProduct | null; close: () => void; saved: (p: CatalogProduct) => void }) {
  const categories = useCategories(true);
  const formId = useId();
  const [section, setSection] = useState<Section>("information");
  const { register, handleSubmit, getValues, setValue } = useForm<Values>({ defaultValues: product ? { ...product, categoryId: String(product.category.id), description: product.description ?? "", material: product.material ?? "", price: product.price ?? "", compareAtPrice: product.compareAtPrice ?? "" } : { gender: "UNISEX" } });
  useEffect(() => {
    if (product && categories.data && !getValues("categoryId")) {
      setValue("categoryId", String(product.category.id));
    }
  }, [categories.data, product, getValues, setValue]);
  const mutation = useMutation({ mutationFn: (v: Values) => json<CatalogProduct>("/admin/products" + (product ? "/" + product.id : ""), { categoryId: Number(v.categoryId), code: v.code, name: v.name, slug: v.slug, description: v.description, material: v.material, gender: v.gender, version: product?.version, price: v.price || null, compareAtPrice: v.compareAtPrice || null }, product ? "PUT" : "POST"), onSuccess: saved });
  const sections = [{ key: "information" as const, label: "Thông tin", icon: Boxes }, { key: "variants" as const, label: "Biến thể và kho", icon: Layers3 }, { key: "images" as const, label: "Hình ảnh", icon: Image }];
  return <Dialog.Root open onOpenChange={open => { if (!open && !mutation.isPending) close(); }}>
    <Dialog.Portal>
      <Dialog.Overlay className="admin-product-dialog-overlay" />
      <Dialog.Content className="admin-product-dialog catalog-editor-dialog" aria-describedby={formId + "-description"}>
        <header className="admin-product-dialog-head">
          <div><Dialog.Title>{product ? "Chỉnh sửa sản phẩm" : "Thêm sản phẩm"}</Dialog.Title><Dialog.Description id={formId + "-description"}>{product ? product.code + " · " + product.name : "Lưu thông tin cơ bản, sau đó thêm biến thể và hình ảnh."}</Dialog.Description></div>
          <Dialog.Close asChild><button type="button" className="admin-product-dialog-close" aria-label="Đóng biên tập sản phẩm" disabled={mutation.isPending}><X size={20} aria-hidden="true" /></button></Dialog.Close>
        </header>
        <nav className="catalog-editor-navigation" aria-label="Phần biên tập sản phẩm">{sections.map(({ key, label, icon: Icon }) => <button type="button" key={key} aria-current={section === key ? "page" : undefined} disabled={!product && key !== "information"} onClick={() => setSection(key)}><Icon size={16} aria-hidden="true" />{label}</button>)}</nav>
        <div className="catalog-editor-scroll">
          {section === "information" && <form id={formId} onSubmit={handleSubmit(v => mutation.mutate(v))} className="admin-product-form">
            <div className="admin-product-dialog-body">
              <div className="admin-product-form-main">
                <fieldset><legend>Thông tin sản phẩm</legend><div className="admin-form-grid">
                  <label className="field admin-span"><span>Tên sản phẩm</span><input required maxLength={180} {...register("name")} /></label>
                  <label className="field"><span>Mã sản phẩm</span><input required maxLength={64} placeholder="SVL-013" {...register("code")} /></label>
                  <label className="field"><span>Danh mục</span><select required {...register("categoryId")}><option value="">Chọn danh mục</option>{categories.data?.items.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
                  <label className="field admin-span"><span>Đường dẫn sản phẩm (slug)</span><input required maxLength={180} placeholder="ten-san-pham" {...register("slug")} /></label>
                  <label className="field admin-span"><span>Mô tả</span><textarea maxLength={10000} rows={4} {...register("description")} /></label>
                </div></fieldset>
                <fieldset><legend>Giá và thuộc tính</legend><div className="admin-form-grid">
                  <label className="field"><span>Giá bán (VND)</span><input type="number" min={0} step={1} {...register("price")} /></label>
                  <label className="field"><span>Giá so sánh (VND)</span><input type="number" min={0} step={1} {...register("compareAtPrice")} /></label>
                  <label className="field"><span>Giới tính</span><select {...register("gender")}><option value="UNISEX">Unisex</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option></select></label>
                  <label className="field"><span>Chất liệu</span><input maxLength={1000} {...register("material")} /></label>
                </div></fieldset>
                {mutation.error && <p className="field-error" role="alert">{mutation.error.message}</p>}
                {categories.error && <p className="field-error" role="alert">{categories.error.message}</p>}
              </div>
              <aside className="admin-product-form-aside">
                <h3 className="catalog-editor-aside-title">Hoàn thiện sản phẩm</h3>
                <p className="admin-fieldset-note">Sản phẩm mới được lưu ở trạng thái nháp. Xuất bản tại danh sách khi đã có đủ thông tin.</p>
                <ol className="catalog-editor-checklist">
                  <li><Check size={16} aria-hidden="true" /><span>Thông tin và giá bán</span></li>
                  <li><Layers3 size={16} aria-hidden="true" /><span>Biến thể màu, size và tồn kho</span></li>
                  <li><Image size={16} aria-hidden="true" /><span>Ảnh đại diện và gallery</span></li>
                </ol>
                {product && <span className={"status-badge " + ({ ACTIVE: "status-complete", DRAFT: "status-pending", INACTIVE: "status-cancelled" }[product.lifecycleStatus])}>{({ ACTIVE: "Đang bán", DRAFT: "Bản nháp", INACTIVE: "Ngừng bán" }[product.lifecycleStatus])}</span>}
              </aside>
            </div>
          </form>}
          {section === "variants" && product && <div className="catalog-editor-section"><ProductVariants product={product} saved={saved} /></div>}
          {section === "images" && product && <div className="catalog-editor-section"><ProductImages product={product} saved={saved} /></div>}
        </div>
        <footer className="admin-form-actions admin-product-dialog-actions">
          <Dialog.Close asChild><Button variant="ghost" disabled={mutation.isPending}>Đóng</Button></Dialog.Close>
          {section === "information" && <Button form={formId} type="submit" variant="cobalt" disabled={mutation.isPending}>{mutation.isPending ? "Đang lưu…" : product ? "Lưu thay đổi" : "Lưu bản nháp"}</Button>}
        </footer>
      </Dialog.Content>
    </Dialog.Portal>
  </Dialog.Root>;
}
