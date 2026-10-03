import { Clock3, Download, Eye, PackageCheck, Search, Truck, WalletCards } from "lucide-react";

import { DataTable } from "@/components/admin/data-table";
import { formatPrice, orders } from "@/data/products";
import type { DemoOrder } from "@/types/product";

const statusClass = {
  "Chờ xác nhận": "status-pending",
  "Đã xác nhận": "status-confirmed",
  "Đang giao hàng": "status-shipping",
  "Hoàn thành": "status-complete",
  "Đã hủy": "status-cancelled",
};

export default function AdminOrdersPage() {
  const pendingOrders = orders.filter((order) => order.status === "Chờ xác nhận").length;
  const shippingOrders = orders.filter((order) => order.status === "Đang giao hàng").length;
  const activeOrderValue = orders
    .filter((order) => order.status !== "Đã hủy")
    .reduce((total, order) => total + order.total, 0);

  const overview = [
    { icon: PackageCheck, label: "Tổng đơn", value: orders.length, note: "Trong danh sách" },
    { icon: Clock3, label: "Chờ xác nhận", value: pendingOrders, note: "Cần xử lý" },
    { icon: Truck, label: "Đang giao", value: shippingOrders, note: "Trên đường giao" },
    { icon: WalletCards, label: "Giá trị hoạt động", value: formatPrice(activeOrderValue), note: "Không gồm đơn hủy" },
  ];

  const columns = [
    { key: "code", label: "Mã đơn", render: (row: DemoOrder) => <strong>{row.code}</strong> },
    { key: "customer", label: "Khách hàng", render: (row: DemoOrder) => row.customer },
    { key: "date", label: "Ngày đặt", render: (row: DemoOrder) => row.date },
    { key: "items", label: "Sản phẩm", render: (row: DemoOrder) => `${row.items} món` },
    {
      key: "total",
      label: "Tổng tiền",
      render: (row: DemoOrder) => <span className="price">{formatPrice(row.total)}</span>,
    },
    {
      key: "status",
      label: "Trạng thái",
      render: (row: DemoOrder) => (
        <select
          className={`order-status-select ${statusClass[row.status]}`}
          defaultValue={row.status}
          aria-label={`Cập nhật trạng thái đơn ${row.code}`}
        >
          <option>Chờ xác nhận</option>
          <option>Đã xác nhận</option>
          <option>Đang giao hàng</option>
          <option>Hoàn thành</option>
          <option>Đã hủy</option>
        </select>
      ),
    },
    {
      key: "actions",
      label: "Chi tiết",
      render: (row: DemoOrder) => (
        <div className="row-actions">
          <button aria-label={`Xem đơn ${row.code}`}>
            <Eye size={16} aria-hidden="true" />
          </button>
        </div>
      ),
    },
  ];

  return (
    <div className="admin-management-page admin-orders-page">
      <header className="admin-page-head admin-management-head">
        <div>
          <h1>Đơn hàng</h1>
          <p>Theo dõi tiến độ xử lý và cập nhật trạng thái giao hàng từ một danh sách thống nhất.</p>
        </div>
        <button className="admin-primary-action">
          <Download size={17} aria-hidden="true" />
          Xuất danh sách
        </button>
      </header>

      <dl className="admin-summary-rail" aria-label="Tổng quan đơn hàng">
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

      <section className="admin-section admin-data-panel" aria-labelledby="order-list-title">
        <div className="admin-panel-heading">
          <div>
            <h2 id="order-list-title">Danh sách đơn hàng</h2>
            <p>Ưu tiên các đơn đang chờ xác nhận và đang trong quá trình giao.</p>
          </div>
          <span>{orders.length} đơn hàng</span>
        </div>

        <div className="admin-toolbar admin-filter-grid admin-order-filters">
          <label className="admin-control admin-control-search">
            <span>Tìm kiếm</span>
            <span className="admin-control-input">
              <Search size={17} aria-hidden="true" />
              <input aria-label="Tìm đơn hàng" placeholder="Mã đơn hoặc tên khách hàng" />
            </span>
          </label>
          <label className="admin-control">
            <span>Trạng thái</span>
            <select aria-label="Lọc trạng thái đơn hàng">
              <option>Tất cả trạng thái</option>
              <option>Chờ xác nhận</option>
              <option>Đang giao hàng</option>
              <option>Hoàn thành</option>
            </select>
          </label>
          <label className="admin-control">
            <span>Ngày đặt</span>
            <input type="date" aria-label="Lọc theo ngày" />
          </label>
        </div>

        <DataTable rows={orders} columns={columns} getKey={(row) => row.code} />
      </section>
    </div>
  );
}
