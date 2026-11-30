import * as Dialog from "@radix-ui/react-dialog";
import { Boxes, Check, Image, Layers3, X } from "lucide-react";
import { useEffect, useId, useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { ProductVariants } from "@/components/admin/product-variants";
import { ProductImages } from "@/components/admin/product-images";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/services/http";
import { json, useCategories, type CatalogProduct } from "@/services/catalog";

type Values = { categoryId: string; code: string; name: string; slug: string; description: string; material: string; gender: string; price: string; compareAtPrice: string };
type Section = "information" | "variants" | "images";
export function ProductEditor({ product, close, saved }: { product: CatalogProduct | null; close: () => void; saved: (p: CatalogProduct) => void }) {
  const categories = useCategories(true);
  const formId = useId();
  const [section, setSection] = useState<Section>("information");
  const { register, handleSubmit, getValues, setValue, setError, setFocus, clearErrors, formState: { errors } } = useForm<Values>({ mode: "onBlur", reValidateMode: "onChange", defaultValues: product ? { ...product, categoryId: String(product.category.id), description: product.description ?? "", material: product.material ?? "", price: product.price ?? "", compareAtPrice: product.compareAtPrice ?? "" } : { gender: "UNISEX" } });
  useEffect(() => {
    if (product && categories.data && !getValues("categoryId")) {
      setValue("categoryId", String(product.category.id));
    }
  }, [categories.data, product, getValues, setValue]);
  const mutation = useMutation({ mutationFn: (v: Values) => json<CatalogProduct>("/admin/products" + (product ? "/" + product.id : ""), { categoryId: Number(v.categoryId), code: v.code, name: v.name, slug: v.slug, description: v.description, material: v.material, gender: v.gender, version: product?.version, price: v.price || null, compareAtPrice: v.compareAtPrice || null }, product ? "PUT" : "POST"), onSuccess: saved, onError: error => {
    if (error instanceof ApiError) {
      const fields = Object.keys(error.fieldErrors).filter((key): key is keyof Values => key in fieldMessages);
      if (fields.length) {
        for (const field of fields) setError(field, { type: "server", message: fieldMessages[field] });
        setFocus(fields[0]);
        return;
      }
      const field = ({ DUPLICATE_PRODUCT_CODE: "code", DUPLICATE_PRODUCT_SLUG: "slug", INVALID_PRICE: "compareAtPrice" } as const)[error.code as "DUPLICATE_PRODUCT_CODE" | "DUPLICATE_PRODUCT_SLUG" | "INVALID_PRICE"];
      if (field) { setError(field, { type: "server", message: error.message }); setFocus(field); return; }
    }
    setError("root.server", { message: error.message });
  } });

  const fieldMessages: Record<keyof Values, string> = {
    name: "Nhập tên sản phẩm từ 1 đến 200 ký tự. Ví dụ: Giày Vans Classic.",
    code: "Mã chỉ gồm chữ không dấu, số, dấu - hoặc _. Ví dụ: SLV-014.",
    categoryId: "Vui lòng chọn một danh mục sản phẩm.",
    slug: "Chỉ dùng chữ thường không dấu, số và dấu gạch nối; không có khoảng trắng. Ví dụ: giay-vans.",
    description: "Mô tả tối đa 10.000 ký tự.", material: "Chất liệu tối đa 1.000 ký tự.",
    gender: "Vui lòng chọn Nam, Nữ hoặc Unisex.",
    price: "Giá bán là số nguyên không âm, tối đa 19 chữ số. Ví dụ: 149000.",
    compareAtPrice: "Giá so sánh phải là số nguyên lớn hơn giá bán. Ví dụ: giá bán 149000, giá so sánh 199000."
  };
  const fieldProps = (name: keyof Values) => ({
    "aria-invalid": !!errors[name],
    "aria-describedby": errors[name] ? `${formId}-${name}-error` : ["code", "slug", "price", "compareAtPrice"].includes(name) ? `${formId}-${name}-hint` : undefined,
    className: "aria-[invalid=true]:border-[var(--danger)]"
  });
  const fieldError = (name: keyof Values) => errors[name] && <span id={`${formId}-${name}-error`} className="field-error" role="alert">{errors[name]?.message}</span>;
  const integerPrice = (value: string) => !value || /^\d{1,19}$/.test(value);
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
          {section === "information" && <form id={formId} noValidate onSubmit={handleSubmit(v => { clearErrors("root"); mutation.mutate(v); })} className="admin-product-form">
            <div className="admin-product-dialog-body">
              <div className="admin-product-form-main">
                <fieldset><legend>Thông tin sản phẩm</legend><div className="admin-form-grid">
                  <label className="field admin-span"><span>Tên sản phẩm</span><input maxLength={200} {...fieldProps("name")} {...register("name", { validate: v => !!v?.trim() || fieldMessages.name, maxLength: { value: 200, message: fieldMessages.name } })} />{fieldError("name")}</label>
                  <label className="field"><span>Mã sản phẩm</span><input maxLength={64} placeholder="SLV-014" {...fieldProps("code")} {...register("code", { required: fieldMessages.code, pattern: { value: /^[A-Za-z0-9_-]{1,64}$/, message: fieldMessages.code } })} /><small id={`${formId}-code-hint`}>Ví dụ: SLV-014.</small>{fieldError("code")}</label>
                  <label className="field"><span>Danh mục</span><select {...fieldProps("categoryId")} {...register("categoryId", { required: fieldMessages.categoryId })}><option value="">Chọn danh mục</option>{categories.data?.items.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select>{fieldError("categoryId")}</label>
                  <label className="field admin-span"><span>Đường dẫn sản phẩm (slug)</span><input maxLength={180} placeholder="giay-vans" {...fieldProps("slug")} {...register("slug", { required: fieldMessages.slug, pattern: { value: /^[a-z0-9]+(?:-[a-z0-9]+)*$/, message: fieldMessages.slug }, maxLength: { value: 180, message: "Slug tối đa 180 ký tự." } })} /><small id={`${formId}-slug-hint`}>Ví dụ: giay-vans, giay-chay-bo-nam.</small>{fieldError("slug")}</label>
                  <label className="field admin-span"><span>Mô tả</span><textarea maxLength={10000} rows={4} {...fieldProps("description")} {...register("description", { maxLength: { value: 10000, message: fieldMessages.description } })} />{fieldError("description")}</label>
                </div></fieldset>
                <fieldset><legend>Giá và thuộc tính</legend><div className="admin-form-grid">
                  <label className="field"><span>Giá bán (VND)</span><input type="number" min={0} step={1} {...fieldProps("price")} {...register("price", { validate: v => integerPrice(v) || fieldMessages.price, deps: ["compareAtPrice"] })} /><small id={`${formId}-price-hint`}>Ví dụ: 149000 (149.000 đ).</small>{fieldError("price")}</label>
                  <label className="field"><span>Giá so sánh (VND)</span><input type="number" min={0} step={1} {...fieldProps("compareAtPrice")} {...register("compareAtPrice", { validate: v => !v || (integerPrice(v) && integerPrice(getValues("price")) && !!getValues("price") && BigInt(v) > BigInt(getValues("price"))) || fieldMessages.compareAtPrice })} /><small id={`${formId}-compareAtPrice-hint`}>Có thể để trống. Nếu nhập, phải lớn hơn giá bán.</small>{fieldError("compareAtPrice")}</label>
                  <label className="field"><span>Giới tính</span><select {...fieldProps("gender")} {...register("gender", { validate: v => ["UNISEX", "MALE", "FEMALE"].includes(v) || fieldMessages.gender })}><option value="UNISEX">Unisex</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option></select>{fieldError("gender")}</label>
                  <label className="field"><span>Chất liệu</span><input maxLength={1000} {...fieldProps("material")} {...register("material", { maxLength: { value: 1000, message: fieldMessages.material } })} />{fieldError("material")}</label>
                </div></fieldset>
                {errors.root?.server && <p className="field-error" role="alert">{errors.root.server.message}</p>}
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
