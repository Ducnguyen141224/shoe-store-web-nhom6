import * as Dialog from "@radix-ui/react-dialog";
import {
  Boxes,
  Eye,
  PackageCheck,
  Pencil,
  Plus,
  Search,
  Trash2,
  TriangleAlert,
  Upload,
  X,
} from "lucide-react";
import { useMemo, useRef, useState } from "react";

import { DataTable } from "@/components/admin/data-table";
import { AdminSelect } from "@/components/admin/admin-select";
import { ProductVariantBuilder } from "@/components/admin/product-variant-builder";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";
import { formatPrice, products } from "@/data/products";
import type { Product } from "@/types/product";

export default function AdminProductsPage() {
  const [query, setQuery] = useState("");
  const [categoryFilter, setCategoryFilter] = useState("Tất cả danh mục");
  const [statusFilter, setStatusFilter] = useState("Tất cả trạng thái");
  const [productCode, setProductCode] = useState("");
  const productNameRef = useRef<HTMLInputElement>(null);
  const rows = useMemo(
    () =>
      products.filter((product) =>
        product.name.toLocaleLowerCase("vi").includes(query.toLocaleLowerCase("vi")) &&
        (categoryFilter === "Tất cả danh mục" || product.category === categoryFilter) &&
        (statusFilter === "Tất cả trạng thái" || (product.stock > 0 ? "Đang bán" : "Hết hàng") === statusFilter),
      ),
    [query, categoryFilter, statusFilter],
  );

  const activeProducts = products.filter((product) => product.stock > 0).length;
  const lowStockProducts = products.filter((product) => product.stock < 15).length;
  const totalStock = products.reduce((total, product) => total + product.stock, 0);

  const overview = [
    { icon: Boxes, label: "Mã sản phẩm", value: products.length, note: "Toàn bộ danh mục" },
    { icon: PackageCheck, label: "Đang bán", value: activeProducts, note: "Có thể đặt hàng" },
    { icon: TriangleAlert, label: "Sắp hết", value: lowStockProducts, note: "Dưới 15 sản phẩm" },
    { icon: Boxes, label: "Tổng tồn kho", value: totalStock, note: "Tất cả biến thể" },
  ];

  const columns = [
    {
      key: "product",
      label: "Sản phẩm",
      render: (row: Product) => (
        <div className="admin-product-cell">
          <ProductMedia index={row.imageIndex} alt="" />
          <div>
            <strong>{row.name}</strong>
            <small>SVL-{String(row.id).padStart(3, "0")}</small>
          </div>
        </div>
      ),
    },
    { key: "category", label: "Danh mục", render: (row: Product) => row.category },
    {
      key: "price",
      label: "Giá",
      render: (row: Product) => <span className="price">{formatPrice(row.price)}</span>,
    },
    {
      key: "stock",
      label: "Tồn kho",
      render: (row: Product) => <span className={row.stock < 15 ? "stock-low" : ""}>{row.stock}</span>,
    },
    {
      key: "status",
      label: "Trạng thái",
      render: (row: Product) => (
        <span className={`status-badge ${row.stock > 0 ? "status-complete" : "status-cancelled"}`}>
          {row.stock > 0 ? "Đang bán" : "Hết hàng"}
        </span>
      ),
    },
    {
      key: "actions",
      label: "Thao tác",
      render: (row: Product) => (
        <div className="row-actions">
          <button aria-label={`Xem ${row.name}`} title={`Xem ${row.name}`}>
            <Eye size={16} aria-hidden="true" />
          </button>
          <button aria-label={`Sửa ${row.name}`} title={`Sửa ${row.name}`}>
            <Pencil size={16} aria-hidden="true" />
          </button>
          <button aria-label={`Xóa ${row.name}`} title={`Xóa ${row.name}`} className="danger-action">
            <Trash2 size={16} aria-hidden="true" />
          </button>
        </div>
      ),
    },
  ];

  return (
    <Dialog.Root>
      <div className="admin-management-page admin-products-page">
        <header className="admin-page-head admin-management-head">
          <Dialog.Trigger asChild>
            <button className="admin-primary-action">
              <Plus size={17} aria-hidden="true" />
              Thêm sản phẩm
            </button>
          </Dialog.Trigger>
        </header>

        <dl className="admin-summary-rail" aria-label="Tổng quan sản phẩm">
          {overview.map(({ icon: Icon, label, value, note }) => (
            <div className="admin-summary-item" key={label}>
              <dt>
                <Icon size={16} aria-hidden="true" />
                {label}
              </dt>
              <dd>{value}</dd>
              <small>{note}</small>
            </div>
          ))}
        </dl>

        <section className="admin-section admin-data-panel" aria-labelledby="product-list-title">
          <div className="admin-panel-heading">
            <div>
              <h2 id="product-list-title">Kho sản phẩm</h2>
              <p>Lọc và kiểm tra nhanh các mẫu giày đang có trong hệ thống.</p>
            </div>
            <span>{rows.length}/{products.length} kết quả</span>
          </div>

          <div className="admin-toolbar admin-filter-grid">
            <label className="admin-control admin-control-search">
              <span>Tìm kiếm</span>
              <span className="admin-control-input">
                <Search size={17} aria-hidden="true" />
                <input
                  type="search"
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                  placeholder="Tên sản phẩm"
                />
              </span>
            </label>
            <div className="admin-control">
              <span>Danh mục</span>
              <AdminSelect aria-label="Lọc danh mục" value={categoryFilter} onValueChange={setCategoryFilter}
                options={["Tất cả danh mục", "Giày chạy bộ", "Giày thể thao", "Giày thời trang"]} />
            </div>
            <div className="admin-control">
              <span>Trạng thái</span>
              <AdminSelect aria-label="Lọc trạng thái" value={statusFilter} onValueChange={setStatusFilter}
                options={["Tất cả trạng thái", "Đang bán", "Hết hàng"]} />
            </div>
          </div>

          <DataTable rows={rows} columns={columns} getKey={(row) => row.id} />
          {rows.length === 0 && (
            <div className="admin-empty">
              <p>Không có sản phẩm phù hợp.</p>
              <button onClick={() => { setQuery(""); setCategoryFilter("Tất cả danh mục"); setStatusFilter("Tất cả trạng thái"); }}>Xóa bộ lọc</button>
            </div>
          )}
        </section>
      </div>

      <Dialog.Portal>
        <Dialog.Overlay className="admin-product-dialog-overlay" />
        <Dialog.Content
          className="admin-product-dialog"
          onOpenAutoFocus={(event) => {
            event.preventDefault();
            productNameRef.current?.focus();
          }}
        >
          <header className="admin-product-dialog-head">
            <div>
              <Dialog.Title>Thêm sản phẩm</Dialog.Title>
              <Dialog.Description>
                Khai báo thông tin, hình ảnh và tồn kho theo từng biến thể.
              </Dialog.Description>
            </div>
            <Dialog.Close asChild>
              <button className="admin-product-dialog-close" aria-label="Đóng form thêm sản phẩm">
                <X size={20} aria-hidden="true" />
              </button>
            </Dialog.Close>
          </header>

          <form className="admin-product-form admin-product-dialog-form">
            <div className="admin-product-dialog-body">
              <div className="admin-product-form-main">
                <fieldset>
                  <legend>Thông tin sản phẩm</legend>
                  <div className="admin-form-grid">
                    <div className="field admin-span">
                      <label htmlFor="product-name">Tên sản phẩm</label>
                      <input ref={productNameRef} id="product-name" />
                    </div>
                    <div className="field">
                      <label htmlFor="product-code">Mã sản phẩm</label>
                      <input
                        id="product-code"
                        value={productCode}
                        onChange={(event) => setProductCode(event.target.value)}
                        placeholder="SVL-013"
                      />
                    </div>
                    <div className="field">
                      <label htmlFor="product-category">Danh mục</label>
                      <AdminSelect id="product-category" options={["Giày chạy bộ", "Giày thể thao", "Giày thời trang"]} />
                    </div>
                    <div className="field">
                      <label htmlFor="product-status">Trạng thái</label>
                      <AdminSelect id="product-status" options={["Đang bán", "Bản nháp", "Ngừng bán"]} />
                    </div>
                    <div className="field admin-span">
                      <label htmlFor="product-description">Mô tả</label>
                      <textarea id="product-description" />
                    </div>
                  </div>
                </fieldset>

                <fieldset>
                  <legend>Giá và thuộc tính</legend>
                  <div className="admin-form-grid">
                    <div className="field">
                      <label htmlFor="product-price">Giá bán</label>
                      <input id="product-price" type="number" min="0" />
                    </div>
                    <div className="field">
                      <label htmlFor="product-old-price">Giá gốc</label>
                      <input id="product-old-price" type="number" min="0" />
                    </div>
                    <div className="field admin-span">
                      <label htmlFor="product-material">Chất liệu</label>
                      <input id="product-material" />
                    </div>
                  </div>
                </fieldset>
              </div>

              <aside className="admin-product-form-aside" aria-label="Hình ảnh sản phẩm">
                <fieldset>
                  <legend>Hình ảnh</legend>
                  <p className="admin-fieldset-note">Thêm ảnh đại diện và ảnh chi tiết của sản phẩm.</p>
                  <div className="upload-zone">
                    <Upload size={24} aria-hidden="true" />
                    <strong>Kéo ảnh vào đây hoặc chọn tệp</strong>
                    <span>PNG, JPG hoặc WebP, tối đa 8MB mỗi ảnh</span>
                    <input
                      type="file"
                      accept="image/png,image/jpeg,image/webp"
                      multiple
                      aria-label="Chọn ảnh sản phẩm"
                    />
                  </div>
                </fieldset>
              </aside>

              <ProductVariantBuilder baseSku={productCode} />
            </div>

            <div className="admin-form-actions admin-product-dialog-actions">
              <Dialog.Close asChild>
                <Button type="button" variant="ghost">Hủy</Button>
              </Dialog.Close>
              <Button type="button" variant="outline">Lưu bản nháp</Button>
              <Button type="submit" variant="cobalt">Tạo sản phẩm</Button>
            </div>
          </form>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
