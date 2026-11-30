import * as Dialog from "@radix-ui/react-dialog";
import { ArrowLeft, ArrowRight, Check, X } from "lucide-react";
import { useEffect, useId, useRef, useState } from "react";
import { useIsMutating, useMutation, useQuery } from "@tanstack/react-query";
import { useForm, useWatch } from "react-hook-form";
import { ProductVariants } from "@/components/admin/product-variants";
import { ProductImages } from "@/components/admin/product-images";
import { Button } from "@/components/ui/button";
import { apiRequest, ApiError } from "@/services/http";
import { json, useCategories, type CatalogImage, type CatalogProduct, type Variant } from "@/services/catalog";
import { suggestedDescription } from "@/lib/product-defaults";

type Values = { categoryId: string; code: string; name: string; slug: string; description: string; material: string; gender: string; price: string; compareAtPrice: string };
type Section = "information" | "variants" | "images";
const sections: { key: Section; label: string; hint: string }[] = [
  { key: "information", label: "Thông tin", hint: "Nhập thông tin và giá bán. Đường dẫn được tạo từ tên sản phẩm." },
  { key: "variants", label: "Màu, size và tồn kho", hint: "Thêm các mẫu màu và size bạn bán, kèm số lượng ban đầu." },
  { key: "images", label: "Ảnh và mở bán", hint: "Tải ảnh lên, kiểm tra lại rồi mở bán ngay tại đây." },
];
function productSlug(name: string) {
  return name.normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[đĐ]/g, "d").toLowerCase()
    .replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "").slice(0, 180).replace(/-$/, "");
}

export function ProductEditor({ product: initialProduct, preferredCategoryId = "", close, saved }: { product: CatalogProduct | null; preferredCategoryId?: string; close: () => void; saved: (p: CatalogProduct) => void }) {
  const [product, setProduct] = useState(initialProduct);
  const [setup] = useState(!initialProduct || initialProduct.lifecycleStatus === "DRAFT");
  const [section, setSection] = useState<Section>("information");
  const [notice, setNotice] = useState("");
  const [autoSlug, setAutoSlug] = useState(!initialProduct);
  const scroll = useRef<HTMLDivElement>(null);
  const requestedCode = useRef(false);
  const categories = useCategories(true);
  const formId = useId();
  const { register, handleSubmit, setValue, setError, getValues, getFieldState, control, formState: { errors } } = useForm<Values>({
    defaultValues: initialProduct ? { ...initialProduct, categoryId: String(initialProduct.category.id), description: initialProduct.description ?? "", material: initialProduct.material ?? "", price: initialProduct.price ?? "", compareAtPrice: initialProduct.compareAtPrice ?? "" } : { gender: "UNISEX" },
  });
  const [name, categoryId, gender, material, description] = useWatch({ control, name: ["name", "categoryId", "gender", "material", "description"] });
  const { mutate: reserveCode, isPending: reservingCode, error: codeError } = useMutation({
    mutationFn: () => json<{ code: string }>("/admin/products/code-reservations", {}),
    onSuccess: value => { if (!getValues("code")) setValue("code", value.code); },
  });
  useEffect(() => {
    if (!initialProduct && !requestedCode.current) { requestedCode.current = true; reserveCode(); }
  }, [initialProduct, reserveCode]);
  useEffect(() => {
    if (initialProduct || getValues("categoryId") || getFieldState("categoryId").isDirty) return;
    const active = categories.data?.items.filter(category => category.active) ?? [];
    const suggested = active.find(category => String(category.id) === preferredCategoryId) ?? (active.length === 1 ? active[0] : undefined);
    if (suggested) setValue("categoryId", String(suggested.id));
  }, [categories.data, preferredCategoryId, initialProduct, getValues, getFieldState, setValue]);
  const descriptionSuggestion = suggestedDescription(name ?? "", categories.data?.items.find(category => String(category.id) === categoryId)?.name ?? "", gender ?? "UNISEX", material ?? "");
  const acceptProduct = (value: CatalogProduct) => { setProduct(value); saved(value); };
  const changeSection = (value: Section) => { setSection(value); scroll.current?.scrollTo({ top: 0 }); };
  const variants = useQuery({ queryKey: ["admin-variants", product?.id], queryFn: () => apiRequest<Variant[]>(`/admin/products/${product!.id}/variants`), enabled: setup && !!product, retry: false });
  const images = useQuery({ queryKey: ["admin-images", product?.id], queryFn: () => apiRequest<{ images: CatalogImage[] }>(`/admin/products/${product!.id}/images`), enabled: setup && !!product, retry: false });
  const childWrites = useIsMutating({ mutationKey: ["admin-product-write", product?.id] });
  const mutation = useMutation({
    mutationFn: ({ values: v }: { values: Values; finish: boolean }) => json<CatalogProduct>("/admin/products" + (product ? "/" + product.id : ""), {
      categoryId: Number(v.categoryId), code: v.code.trim(), name: v.name.trim(), slug: v.slug.trim(), description: v.description, material: v.material, gender: v.gender,
      version: product?.version, price: v.price || null, compareAtPrice: v.compareAtPrice || null,
    }, product ? "PUT" : "POST"),
    onSuccess: (value, { finish }) => {
      acceptProduct(value);
      setNotice("Đã lưu thông tin sản phẩm.");
      if (finish) close();
      else if (setup) changeSection("variants");
    },
    onError: error => {
      if (error instanceof ApiError) for (const [field, message] of Object.entries(error.fieldErrors)) {
        if (["categoryId", "code", "name", "slug", "description", "material", "gender", "price", "compareAtPrice"].includes(field)) setError(field as keyof Values, { message }, { shouldFocus: true });
      }
    },
  });
  const publish = useMutation({
    mutationFn: () => json<CatalogProduct>(`/admin/products/${product!.id}/publish`, { version: product!.version }),
    onSuccess: value => { acceptProduct(value); close(); },
    onError: async () => { if (product) acceptProduct(await apiRequest<CatalogProduct>(`/admin/products/${product.id}`)); },
  });
  const busy = mutation.isPending || publish.isPending || childWrites > 0;
  const step = sections.findIndex(item => item.key === section);
  const hasVariants = variants.data?.some(variant => variant.active) ?? false;
  const hasImage = images.data?.images.some(image => image.primaryImage) ?? false;
  const checks: { label: string; ready: boolean; section: Section }[] = [
    { label: "Thông tin, mô tả, chất liệu và giá bán", ready: !!product && product.category.active && !!product.description?.trim() && !!product.material?.trim() && !!product.gender && Number(product.price) > 0, section: "information" },
    { label: "Có ít nhất một mẫu màu / size đang bán", ready: hasVariants, section: "variants" },
    { label: "Có ảnh đại diện", ready: hasImage, section: "images" },
  ];
  const ready = checks.every(check => check.ready) && !variants.isFetching && !images.isFetching && !variants.error && !images.error;
  return <Dialog.Root open onOpenChange={open => { if (!open && !busy) close(); }}>
    <Dialog.Portal>
      <Dialog.Overlay className="admin-product-dialog-overlay" />
      <Dialog.Content className="admin-product-dialog catalog-editor-dialog" aria-describedby={formId + "-description"}>
        <header className="admin-product-dialog-head">
          <div><Dialog.Title>{setup ? initialProduct ? "Hoàn thiện sản phẩm" : "Thêm sản phẩm" : "Chỉnh sửa sản phẩm"}</Dialog.Title><Dialog.Description id={formId + "-description"}>{setup ? "Hoàn thành 3 bước để mở bán. Bạn có thể lưu nháp và tiếp tục sau." : product!.code + " · " + product!.name}</Dialog.Description></div>
          <Dialog.Close asChild><button type="button" className="admin-product-dialog-close" aria-label="Đóng biên tập sản phẩm" disabled={busy}><X size={20} aria-hidden="true" /></button></Dialog.Close>
        </header>
        <nav className="catalog-editor-navigation catalog-setup-steps" aria-label="Phần biên tập sản phẩm">{sections.map(({ key, label }, index) => <button type="button" key={key} aria-current={section === key ? "step" : undefined} disabled={busy || setup && index > step} onClick={() => changeSection(key)}><span className="catalog-step-number">{index + 1}</span><span>{!setup && key === "images" ? "Hình ảnh" : label}</span></button>)}</nav>
        <div className="catalog-editor-scroll" ref={scroll}>
          {setup && <div className="catalog-setup-intro"><h3>Bước {step + 1}: {sections[step].label}</h3><p>{sections[step].hint}</p>{notice && <p role="status">{notice}</p>}</div>}
          {section === "information" && <form id={formId} onSubmit={handleSubmit((values, event) => mutation.mutate({ values, finish: (event?.nativeEvent as SubmitEvent).submitter?.getAttribute("data-action") === "finish" }))} className="admin-product-form">
            <div className="admin-product-form-main">
              <div className="admin-form-grid">
                <label className="field admin-span"><span>Tên sản phẩm *</span><input required maxLength={200} {...register("name", { onChange: event => { if (autoSlug) setValue("slug", productSlug(event.target.value)); } })} />{errors.name && <small className="field-error">{errors.name.message}</small>}</label>
                <label className="field"><span>Mã sản phẩm *</span><input required maxLength={64} pattern="[A-Za-z0-9_\-]+" placeholder={reservingCode ? "Đang tạo mã…" : "Mã sẽ được điền tự động"} {...register("code")} /><small className="catalog-setup-note">{initialProduct ? "Mã đang dùng của sản phẩm." : reservingCode ? "Đang cấp mã mới…" : "Mã tự tăng được điền sẵn. Bạn có thể đổi nếu cần."}</small>{errors.code && <small className="field-error">{errors.code.message}</small>}</label>
                <label className="field"><span>Danh mục *</span><select required {...register("categoryId")}><option value="">Chọn danh mục</option>{categories.data?.items.filter(c => c.active || c.id === product?.category.id).map(c => <option key={c.id} value={c.id}>{c.name}{!c.active && " (đang ẩn)"}</option>)}</select>{errors.categoryId && <small className="field-error">{errors.categoryId.message}</small>}</label>
                <label className="field"><span>Giá bán (VND)</span><input type="number" min={0} step={1} placeholder="Ví dụ: 590000" {...register("price")} />{errors.price && <small className="field-error">{errors.price.message}</small>}</label>
                <label className="field"><span>Dành cho</span><select {...register("gender")}><option value="UNISEX">Nam và nữ</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option></select></label>
                <label className="field admin-span"><span>Chất liệu</span><input maxLength={1000} list={formId + "-materials"} placeholder="Nhập hoặc chọn chất liệu gợi ý" {...register("material")} /><datalist id={formId + "-materials"}>{["Vải lưới", "Da tổng hợp", "Da tự nhiên", "Vải canvas", "Vải lưới, đế cao su"].map(value => <option key={value} value={value} />)}</datalist></label>
                <label className="field admin-span"><span>Mô tả sản phẩm</span><textarea maxLength={10000} rows={3} placeholder="Đặc điểm và công dụng của sản phẩm" {...register("description")} /></label>
              </div>
              {!description?.trim() && descriptionSuggestion && <div className="catalog-description-suggestion"><p className="catalog-setup-note">Gợi ý: {descriptionSuggestion}</p><Button size="sm" variant="outline" onClick={() => setValue("description", descriptionSuggestion, { shouldDirty: true })}>Dùng mô tả gợi ý</Button></div>}
              <p className="catalog-setup-note">Cần giá bán lớn hơn 0, chất liệu và mô tả để mở bán. Bạn có thể bổ sung sau nếu chỉ lưu nháp.</p>
              <details className="catalog-extra-fields" open={errors.slug ? true : undefined}><summary>Đường dẫn và giá tham khảo</summary><div className="admin-form-grid">
                <label className="field admin-span"><span>Đường dẫn sản phẩm (tự tạo từ tên)</span><input maxLength={180} pattern="[a-z0-9]+(-[a-z0-9]+)*" {...register("slug", { onChange: () => setAutoSlug(false) })} />{errors.slug && <small className="field-error">{errors.slug.message}</small>}</label>
                <label className="field"><span>Giá tham khảo (VND, không bắt buộc)</span><input type="number" min={0} step={1} {...register("compareAtPrice")} /></label>
              </div></details>
              {mutation.error && <p className="field-error" role="alert">{mutation.error.message}</p>}
              {!initialProduct && codeError && <p className="field-error" role="alert">Chưa tạo được mã tự động. Bạn có thể nhập mã riêng hoặc <Button size="sm" variant="outline" disabled={reservingCode} onClick={() => reserveCode()}>Thử tạo mã lại</Button></p>}
              {categories.error && <p className="field-error" role="alert">{categories.error.message} <Button variant="outline" onClick={() => void categories.refetch()}>Tải lại danh mục</Button></p>}
            </div>
          </form>}
          {section === "variants" && product && <div className="catalog-editor-section"><ProductVariants product={product} saved={acceptProduct} setup={setup} />{setup && !hasVariants && <p className="catalog-setup-note">Thêm ít nhất một mẫu màu và size trước khi sang bước tiếp theo.</p>}</div>}
          {section === "images" && product && <div className="catalog-editor-section">
            {setup && <section className="catalog-setup-review" aria-label="Kiểm tra trước khi mở bán"><h3>Kiểm tra trước khi mở bán</h3><strong>{product.name} · {product.code}</strong><ul>{checks.map(check => <li key={check.label}><span>{check.ready ? <Check size={17} aria-hidden="true" /> : <span aria-hidden="true">○</span>}{check.label}</span><Button size="sm" variant="ghost" disabled={busy} onClick={() => changeSection(check.section)}>{check.ready ? "Xem lại" : "Bổ sung"}</Button></li>)}</ul><p>Mở bán sẽ hiển thị sản phẩm trên cửa hàng. Mẫu có tồn kho bằng 0 sẽ hiển thị hết hàng.</p></section>}
            <ProductImages product={product} saved={acceptProduct} />
          </div>}
          {setup && section !== "information" && (variants.error || images.error) && <p className="field-error catalog-editor-section" role="alert">Chưa kiểm tra được màu, size hoặc ảnh. <Button variant="outline" onClick={() => { void variants.refetch(); void images.refetch(); }}>Kiểm tra lại</Button></p>}
          {publish.error && <p className="field-error catalog-editor-section" role="alert">{publish.error.message}</p>}
        </div>
        <footer className="admin-form-actions admin-product-dialog-actions">
          {setup && step > 0 && <Button variant="ghost" disabled={busy} onClick={() => changeSection(sections[step - 1].key)}><ArrowLeft size={16} aria-hidden="true" />Quay lại</Button>}
          <Button variant="ghost" disabled={busy} onClick={close}>{product && setup && section !== "information" ? "Lưu nháp và đóng" : "Đóng"}</Button>
          {setup && section === "information" && <Button form={formId} type="submit" data-action="finish" variant="outline" disabled={busy || categories.isPending}>Lưu nháp và đóng</Button>}
          {section === "information" && <Button form={formId} type="submit" variant="cobalt" disabled={busy || categories.isPending}>{mutation.isPending ? "Đang lưu…" : setup ? "Lưu và tiếp tục" : "Lưu thay đổi"}{setup && <ArrowRight size={16} aria-hidden="true" />}</Button>}
          {setup && section === "variants" && <Button variant="cobalt" disabled={busy || !hasVariants || variants.isFetching || !!variants.error} onClick={() => { setNotice("Màu, size và tồn kho đã được lưu."); changeSection("images"); }}>Tiếp tục: thêm ảnh<ArrowRight size={16} aria-hidden="true" /></Button>}
          {setup && section === "images" && <Button variant="cobalt" disabled={busy || !ready} onClick={() => publish.mutate()}>{publish.isPending ? "Đang mở bán…" : "Hoàn tất và mở bán"}</Button>}
        </footer>
      </Dialog.Content>
    </Dialog.Portal>
  </Dialog.Root>;
}
