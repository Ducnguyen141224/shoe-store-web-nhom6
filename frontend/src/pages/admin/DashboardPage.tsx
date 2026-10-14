import { ArrowDownRight, ArrowUpRight, Package, ShoppingCart, Users, WalletCards } from "lucide-react";
import { DataTable } from "@/components/admin/data-table";
import { formatPrice, orders, products } from "@/data/products";
import type { DemoOrder } from "@/types/product";

const metrics = [[Package, "Tổng sản phẩm", "128", "+12", true], [Users, "Khách hàng", "2.846", "+8,4%", true], [ShoppingCart, "Đơn hàng", "436", "+5,2%", true], [WalletCards, "Doanh thu", "684,2tr", "-1,8%", false]] as const;
const statusClass = { "Chờ xác nhận": "status-pending", "Đã xác nhận": "status-confirmed", "Đang giao hàng": "status-shipping", "Hoàn thành": "status-complete", "Đã hủy": "status-cancelled" };

export default function AdminDashboard() {
  const columns = [
    { key: "code", label: "Mã đơn", render: (row: DemoOrder) => <strong>{row.code}</strong> },
    { key: "customer", label: "Khách hàng", render: (row: DemoOrder) => row.customer },
    { key: "date", label: "Ngày đặt", render: (row: DemoOrder) => row.date },
    { key: "total", label: "Tổng tiền", render: (row: DemoOrder) => <span className="price">{formatPrice(row.total)}</span> },
    { key: "status", label: "Trạng thái", render: (row: DemoOrder) => <span className={`status-badge ${statusClass[row.status]}`}>{row.status}</span> },
  ];
  return <><header className="admin-page-head"><div><h1>Tổng quan</h1><p>Dữ liệu minh họa ngày 31/08/2026</p></div><button className="admin-primary-action">Xuất báo cáo</button></header><section className="metric-grid" aria-label="Chỉ số chính">{metrics.map(([Icon, label, value, delta, positive]) => <article className="metric-item" key={label}><div><Icon size={18} aria-hidden="true" /><span>{label}</span></div><strong>{value}</strong><small data-positive={positive}>{positive ? <ArrowUpRight size={13} aria-hidden="true" /> : <ArrowDownRight size={13} aria-hidden="true" />}{delta} so với tháng trước</small></article>)}</section><div className="dashboard-grid"><section className="chart-panel" aria-labelledby="revenue-title"><div className="panel-head"><div><h2 id="revenue-title">Doanh thu 7 ngày</h2><p>Đơn vị: triệu đồng</p></div><strong>168,4tr</strong></div><div className="bar-chart" role="img" aria-label="Biểu đồ doanh thu 7 ngày từ 18 đến 34 triệu đồng"><span style={{ height: "45%" }}><b>T2</b></span><span style={{ height: "62%" }}><b>T3</b></span><span style={{ height: "54%" }}><b>T4</b></span><span style={{ height: "76%" }}><b>T5</b></span><span style={{ height: "67%" }}><b>T6</b></span><span style={{ height: "92%" }}><b>T7</b></span><span className="active" style={{ height: "84%" }}><b>CN</b></span></div></section><section className="top-products" aria-labelledby="top-products-title"><div className="panel-head"><div><h2 id="top-products-title">Sản phẩm nổi bật</h2><p>Theo số lượng bán</p></div></div>{products.slice(0, 4).map((product, index) => <div className="top-product-row" key={product.id}><span>{index + 1}</span><div><strong>{product.name}</strong><small>{product.category}</small></div><b>{42 - index * 7}</b></div>)}</section></div><section className="admin-section"><div className="panel-head"><div><h2>Đơn hàng gần đây</h2><p>5 đơn hàng mới nhất</p></div><a href="/admin/don-hang">Xem tất cả</a></div><DataTable rows={orders} columns={columns} getKey={(row) => row.code} /></section></>;
}
