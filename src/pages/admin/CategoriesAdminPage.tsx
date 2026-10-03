import { Eye, EyeOff, FolderTree, Package, Pencil, Plus, Trash2 } from "lucide-react";
import type { CSSProperties } from "react";

import { DataTable } from "@/components/admin/data-table";

type Category = { id: number; name: string; count: number; status: string };

const categories: Category[] = [
  { id: 1, name: "Giày chạy bộ", count: 42, status: "Đang hiển thị" },
  { id: 2, name: "Giày thể thao", count: 36, status: "Đang hiển thị" },
  { id: 3, name: "Giày thời trang", count: 31, status: "Đang hiển thị" },
  { id: 4, name: "Sandal và dép", count: 19, status: "Ẩn" },
];

export default function CategoriesPage() {
  const visibleCategories = categories.filter((category) => category.status !== "Ẩn").length;
  const hiddenCategories = categories.length - visibleCategories;
  const totalProducts = categories.reduce((total, category) => total + category.count, 0);

  const overview = [
    { icon: FolderTree, label: "Tổng danh mục", value: categories.length, note: "Cấu trúc hiện tại" },
    { icon: Eye, label: "Đang hiển thị", value: visibleCategories, note: "Có trên cửa hàng" },
    { icon: EyeOff, label: "Đang ẩn", value: hiddenCategories, note: "Không hiển thị" },
    { icon: Package, label: "Sản phẩm", value: totalProducts, note: "Trong các danh mục" },
  ];

  const columns = [
    { key: "id", label: "ID", render: (row: Category) => `#${String(row.id).padStart(3, "0")}` },
    { key: "name", label: "Tên loại", render: (row: Category) => <strong>{row.name}</strong> },
    { key: "count", label: "Sản phẩm", render: (row: Category) => row.count },
    {
      key: "status",
      label: "Trạng thái",
      render: (row: Category) => (
        <span className={`status-badge ${row.status === "Ẩn" ? "status-pending" : "status-complete"}`}>
          {row.status}
        </span>
      ),
    },
    {
      key: "actions",
      label: "Thao tác",
      render: (row: Category) => (
        <div className="row-actions">
          <button aria-label={`Sửa ${row.name}`}>
            <Pencil size={16} aria-hidden="true" />
          </button>
          <button aria-label={`Xóa ${row.name}`} className="danger-action">
            <Trash2 size={16} aria-hidden="true" />
          </button>
        </div>
      ),
    },
  ];

  return (
    <div className="admin-management-page admin-categories-page">
      <header className="admin-page-head admin-management-head">
        <div>
          <h1>Danh mục</h1>
          <p>Tổ chức cấu trúc sản phẩm và kiểm soát nội dung đang hiển thị tại cửa hàng.</p>
        </div>
        <button className="admin-primary-action">
          <Plus size={17} aria-hidden="true" />
          Thêm danh mục
        </button>
      </header>

      <dl className="admin-summary-rail" aria-label="Tổng quan danh mục">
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

      <div className="admin-category-workbench">
        <section className="admin-section admin-data-panel" aria-labelledby="category-list-title">
          <div className="admin-panel-heading">
            <div>
              <h2 id="category-list-title">Cấu trúc danh mục</h2>
              <p>Danh sách nhóm sản phẩm và trạng thái hiển thị hiện tại.</p>
            </div>
            <span>{categories.length} danh mục</span>
          </div>
          <DataTable rows={categories} columns={columns} getKey={(row) => row.id} />
        </section>

        <aside className="admin-insight-panel" aria-labelledby="category-distribution-title">
          <div>
            <h2 id="category-distribution-title">Cơ cấu sản phẩm</h2>
            <p>Tỷ trọng số lượng theo từng danh mục.</p>
          </div>
          <div className="category-distribution">
            {categories.map((category) => {
              const share = Math.round((category.count / totalProducts) * 100);
              return (
                <div className="category-distribution-row" key={category.id}>
                  <div>
                    <strong>{category.name}</strong>
                    <span>{category.count} sản phẩm</span>
                  </div>
                  <div
                    className="category-distribution-track"
                    style={{ "--category-share": `${share}%` } as CSSProperties}
                    aria-label={`${category.name}: ${share}%`}
                  >
                    <span />
                  </div>
                </div>
              );
            })}
          </div>
        </aside>
      </div>
    </div>
  );
}
