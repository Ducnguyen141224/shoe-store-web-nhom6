import { useState } from "react";
import { useMutation, useQueries, useQuery, useQueryClient } from "@tanstack/react-query";
import { Boxes, FilePenLine, PackageCheck, PackageX, Pencil, Plus, Search, Trash2, Upload, Power } from "lucide-react";
import { DataTable } from "@/components/admin/data-table";
import { AdminSelect } from "@/components/admin/admin-select";
import { ProductEditor } from "@/components/admin/product-editor";
import { CatalogAttributes } from "@/components/admin/catalog-attributes";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { apiAsset, apiRequest } from "@/services/http";
import { json, useCategories, queryString, type CatalogImage, type CatalogProduct, type Page } from "@/services/catalog";
import { formatPrice } from "@/lib/format";

function ProductCell({ product }: { product: CatalogProduct }) {
  const images = useQuery({ queryKey: ["admin-images", product.id], queryFn: () => apiRequest<{ images: CatalogImage[] }>("/admin/products/" + product.id + "/images"), staleTime: 30000 });
  const image = images.data?.images.find(i => i.primaryImage) ?? images.data?.images[0];
  return <div className="admin-product-cell">
    <div className="admin-product-thumbnail">{image ? <ProductMedia index={image.spriteIndex ?? 0} src={apiAsset(image.url)} alt="" /> : <Boxes size={22} aria-hidden="true" />}</div>
    <div><strong>{product.name}</strong><small>{product.code}</small></div>
  </div>;
}

export default function ProductsAdminPage() {
  const confirm = useConfirmation();
  const [q, setQ] = useState(""), [categoryId, setCategory] = useState(""), [status, setStatus] = useState(""), [page, setPage] = useState(0);
  const [editing, setEditing] = useState<CatalogProduct | null | undefined>();
  const client = useQueryClient(), categories = useCategories(true);
  const filter = { q, categoryId, lifecycleStatus: status, page };
  const query = useQuery({ queryKey: ["admin-products", filter], queryFn: () => apiRequest<Page<CatalogProduct>>("/admin/products?" + queryString(filter)) });
  const counts = useQueries({ queries: ["", "ACTIVE", "DRAFT", "INACTIVE"].map(lifecycleStatus => ({
    queryKey: ["admin-products", "count", lifecycleStatus],
    queryFn: () => apiRequest<Page<CatalogProduct>>("/admin/products?" + queryString({ lifecycleStatus, size: 1 })),
    staleTime: 30000,
  })) });
  const overview = [
    { icon: Boxes, label: "Tổng sản phẩm", note: "Toàn bộ danh mục" },
    { icon: PackageCheck, label: "Đang bán", note: "Đã xuất bản tại cửa hàng" },
    { icon: FilePenLine, label: "Bản nháp", note: "Đang chuẩn bị thông tin" },
    { icon: PackageX, label: "Ngừng bán", note: "Tạm ẩn khỏi cửa hàng" },
  ];
  const refresh = () => { void client.invalidateQueries({ queryKey: ["admin-products"] }); void client.invalidateQueries({ queryKey: ["catalog"] }); };
  const action = useMutation({ mutationFn: ({ p, operation }: { p: CatalogProduct; operation: string }) => operation === "delete"
    ? apiRequest("/admin/products/" + p.id + "?version=" + p.version, { method: "DELETE" })
    : operation === "publish" ? json("/admin/products/" + p.id + "/publish", { version: p.version })
    : json("/admin/products/" + p.id + "/status", { version: p.version, lifecycleStatus: operation }, "PATCH"), onSuccess: refresh, onError: refresh });
  const resetFilters = () => { setQ(""); setCategory(""); setStatus(""); setPage(0); };
  return <div className="admin-management-page admin-products-page">
    <header className="admin-page-head admin-management-head">
      <Button className="admin-primary-action" onClick={() => setEditing(null)}><Plus size={17} aria-hidden="true" />Thêm sản phẩm</Button>
    </header>
    <dl className="admin-summary-rail" aria-label="Tổng quan sản phẩm">
      {overview.map(({ icon: Icon, label, note }, index) => <div className="admin-summary-item" key={label}>
        <dt><Icon size={16} aria-hidden="true" />{label}</dt><dd>{counts[index].data?.totalElements ?? "—"}</dd>
        <small>{counts[index].error ? "Chưa tải được thống kê" : note}</small>
      </div>)}
    </dl>
    <section className="admin-section admin-data-panel" aria-labelledby="product-list-title">
      <div className="admin-panel-heading"><div><h2 id="product-list-title">Kho sản phẩm</h2><p>Quản lý thông tin, hình ảnh và biến thể của từng mẫu giày.</p></div><span>{query.data?.totalElements ?? "—"} kết quả</span></div>
      <div className="admin-toolbar admin-filter-grid">
        <label className="admin-control admin-control-search"><span>Tìm kiếm</span><span className="admin-control-input"><Search size={17} aria-hidden="true" /><input type="search" placeholder="Tên hoặc mã sản phẩm" value={q} onChange={e => { setQ(e.target.value); setPage(0); }} /></span></label>
        <div className="admin-control"><span>Danh mục</span><AdminSelect aria-label="Lọc danh mục" value={categoryId || "all"} onValueChange={value => { setCategory(value === "all" ? "" : value); setPage(0); }} options={[{ value: "all", label: "Tất cả danh mục" }, ...(categories.data?.items.map(c => ({ value: String(c.id), label: c.name })) ?? [])]} /></div>
        <div className="admin-control"><span>Trạng thái</span><AdminSelect aria-label="Lọc trạng thái" value={status || "all"} onValueChange={value => { setStatus(value === "all" ? "" : value); setPage(0); }} options={[{ value: "all", label: "Tất cả trạng thái" }, { value: "ACTIVE", label: "Đang bán" }, { value: "DRAFT", label: "Bản nháp" }, { value: "INACTIVE", label: "Ngừng bán" }]} /></div>
      </div>
      {query.isPending && <p className="admin-catalog-feedback" role="status">Đang tải sản phẩm…</p>}
      {(query.error || categories.error) && <div className="admin-catalog-feedback" role="alert"><p>{(query.error || categories.error)?.message}</p><Button variant="outline" onClick={() => { void query.refetch(); void categories.refetch(); }}>Thử lại</Button></div>}
      <DataTable rows={query.data?.items ?? []} getKey={p => p.id} columns={[
        { key: "product", label: "Sản phẩm", render: p => <ProductCell product={p} /> },
        { key: "category", label: "Danh mục", render: p => p.category.name },
        { key: "price", label: "Giá", render: p => <span className="price">{p.price === null ? "Chưa đặt giá" : formatPrice(p.price)}</span> },
        { key: "status", label: "Trạng thái", render: p => <span className={"status-badge " + ({ ACTIVE: "status-complete", DRAFT: "status-pending", INACTIVE: "status-cancelled" }[p.lifecycleStatus])}>{({ ACTIVE: "Đang bán", DRAFT: "Bản nháp", INACTIVE: "Ngừng bán" }[p.lifecycleStatus])}</span> },
        { key: "actions", label: "Thao tác", render: p => <div className="row-actions">
          <button type="button" title={"Chi tiết / Sửa " + p.name} aria-label={"Chi tiết / Sửa " + p.name} onClick={() => setEditing(p)}><Pencil size={16} aria-hidden="true" /></button>
          <button type="button" title={p.lifecycleStatus === "ACTIVE" ? "Ngừng bán " + p.name : "Xuất bản " + p.name} aria-label={p.lifecycleStatus === "ACTIVE" ? "Ngừng bán " + p.name : "Xuất bản " + p.name} disabled={action.isPending} onClick={() => action.mutate({ p, operation: p.lifecycleStatus === "ACTIVE" ? "INACTIVE" : "publish" })}>{p.lifecycleStatus === "ACTIVE" ? <Power size={16} aria-hidden="true" /> : <Upload size={16} aria-hidden="true" />}</button>
          <button type="button" className="danger-action" title={"Xóa " + p.name} aria-label={"Xóa " + p.name} disabled={action.isPending} onClick={async () => { if (await confirm({ title: "Xóa sản phẩm?", description: `Bạn muốn xóa sản phẩm “${p.name}”? Sản phẩm có lịch sử mua hàng sẽ được hệ thống bảo vệ.`, confirmLabel: "Xóa sản phẩm" })) action.mutate({ p, operation: "delete" }); }}><Trash2 size={16} aria-hidden="true" /></button>
        </div> }
      ]} />
      {query.data && !query.data.items.length && <div className="admin-empty"><p>Không có sản phẩm phù hợp.</p><button type="button" onClick={resetFilters}>Xóa bộ lọc</button></div>}
      <nav className="admin-catalog-pagination" aria-label="Phân trang sản phẩm"><span>Trang {page + 1} / {Math.max(1, query.data?.totalPages ?? 1)}</span><div><Button size="sm" variant="outline" disabled={!page || query.isFetching} onClick={() => setPage(page - 1)}>Trước</Button><Button size="sm" variant="outline" disabled={query.isFetching || page + 1 >= (query.data?.totalPages ?? 0)} onClick={() => setPage(page + 1)}>Sau</Button></div></nav>
    </section>
    {action.error && <p className="admin-catalog-feedback" role="alert">{action.error.message}</p>}
    {editing !== undefined && <ProductEditor key={editing?.id ?? "new"} product={editing} preferredCategoryId={categoryId} close={() => setEditing(undefined)} saved={refresh} />}
    <CatalogAttributes />
  </div>;
}
