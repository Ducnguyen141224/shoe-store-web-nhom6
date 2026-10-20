import { ArrowDownToLine, ArrowUpRight, ChartColumn, ChartNoAxesCombined, ChevronRight, Package, ShoppingBag, Wallet } from "lucide-react";
import { useState } from "react";
import { Link } from "react-router-dom";
import { DashboardChart } from "@/components/admin/dashboard-chart";
import { DataTable } from "@/components/admin/data-table";
import { ProductMedia } from "@/components/store/product-media";
import { formatPrice, orders, products } from "@/data/products";
import type { DemoOrder } from "@/types/product";

const statusClass = { "Chờ xác nhận": "status-pending", "Đã xác nhận": "status-confirmed", "Đang giao hàng": "status-shipping", "Hoàn thành": "status-complete", "Đã hủy": "status-cancelled" };
const statuses = [
  { label: "Hoàn thành", color: "var(--admin-violet)" }, { label: "Chờ xác nhận", color: "var(--admin-rose)" },
  { label: "Đã hủy", color: "var(--admin-coral)" }, { label: "Đang xử lý", color: "var(--admin-green)" },
] as const;
const orderTime = (date: string) => { const [d, m, y] = date.split("/").map(Number); return new Date(y, m - 1, d).getTime(); };

export default function AdminDashboard() {
  const [days, setDays] = useState(30);
  const [metric, setMetric] = useState<"all" | "completed">("all");
  const [mode, setMode] = useState<"line" | "bar">("line");
  const active = orders.filter(order => order.status !== "Đã hủy");
  const metricOrders = active.filter(order => metric === "all" || order.status === "Hoàn thành");
  const end = Math.max(...orders.map(order => orderTime(order.date)));
  const filtered = metricOrders.filter(order => orderTime(order.date) >= end - (days - 1) * 86400000);
  const total = filtered.reduce((sum, order) => sum + order.total, 0);
  const counts = statuses.map(({ label }) => label === "Đang xử lý" ? orders.filter(order => ["Đã xác nhận", "Đang giao hàng"].includes(order.status)).length : orders.filter(order => order.status === label).length);
  const overview = [
    { icon: ShoppingBag, label: "Đơn hàng", value: `${orders.length} đơn`, href: "/admin/don-hang" },
    { icon: Package, label: "Sản phẩm", value: `${products.length} mẫu`, href: "/admin/san-pham" },
    { icon: Wallet, label: "Giá trị đơn trung bình", value: formatPrice(Math.round(active.reduce((sum, order) => sum + order.total, 0) / (active.length || 1))), href: "/admin/don-hang" },
    { icon: ArrowUpRight, label: "Tồn kho hiện tại", value: `${products.reduce((sum, product) => sum + product.stock, 0)} đôi`, href: "/admin/san-pham" },
  ];
  const columns = [
    { key: "code", label: "Mã đơn", render: (row: DemoOrder) => <strong>{row.code}</strong> },
    { key: "customer", label: "Khách hàng", render: (row: DemoOrder) => <span className="admin-customer-name"><span className="admin-table-avatar" aria-hidden="true">{row.customer.split(" ").at(-1)?.charAt(0)}</span>{row.customer}</span> },
    { key: "date", label: "Ngày đặt", render: (row: DemoOrder) => row.date },
    { key: "total", label: "Tổng tiền", render: (row: DemoOrder) => <span className="price">{formatPrice(row.total)}</span> },
    { key: "status", label: "Trạng thái", render: (row: DemoOrder) => <span className={`status-badge ${statusClass[row.status]}`}>{row.status}</span> },
  ];
  const exportReport = () => {
    const csv = ["Mã đơn,Ngày đặt,Số sản phẩm,Tổng tiền,Trạng thái", ...orders.map(order => [order.code, order.date, order.items, order.total, order.status].join(","))].join("\r\n");
    const url = URL.createObjectURL(new Blob(["\uFEFF", csv], { type: "text/csv;charset=utf-8;" }));
    const link = document.createElement("a"); link.href = url; link.download = "soleva-bao-cao-don-hang.csv"; link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  };
  return <div className="admin-dashboard">
    <section className="admin-balance-panel" aria-labelledby="balance-title">
      <header className="admin-balance-header"><h2 id="balance-title">Hiệu quả kinh doanh</h2><div className="admin-balance-tools"><div className="admin-period-control" role="group" aria-label="Khoảng thời gian thống kê">{[7, 30].map(value => <button key={value} aria-pressed={days === value} onClick={() => setDays(value)}>{value} ngày</button>)}</div><div className="admin-chart-modes" role="group" aria-label="Kiểu biểu đồ"><button aria-label="Biểu đồ đường" title="Biểu đồ đường" aria-pressed={mode === "line"} onClick={() => setMode("line")}><ChartNoAxesCombined size={18} /></button><button aria-label="Biểu đồ cột" title="Biểu đồ cột" aria-pressed={mode === "bar"} onClick={() => setMode("bar")}><ChartColumn size={18} /></button></div></div></header>
      <div className="admin-balance-body"><div className="admin-balance-summary"><div className="admin-metric-tabs" role="group" aria-label="Loại giá trị đơn hàng"><button aria-pressed={metric === "all"} onClick={() => setMetric("all")}>Tổng giá trị</button><button aria-pressed={metric === "completed"} onClick={() => setMetric("completed")}>Đã hoàn thành</button></div><p className="admin-balance-value">{formatPrice(total)}</p><span className="admin-balance-context"><span className="admin-positive-mark"><ShoppingBag size={14} />{filtered.length} đơn</span>trong {days} ngày gần nhất</span><small>Không bao gồm đơn đã hủy</small></div><DashboardChart orders={metricOrders} end={end} days={days} mode={mode} /></div>
      <dl className="admin-dashboard-stats">{overview.map(({ icon: Icon, label, value, href }) => <div key={label}><dt>{label}</dt><dd><Icon size={18} aria-hidden="true" />{value}<Link to={href} aria-label={`Xem ${label.toLocaleLowerCase("vi")}`} title={`Xem ${label.toLocaleLowerCase("vi")}`}><ArrowUpRight size={16} /></Link></dd></div>)}</dl>
    </section>
    <div className="admin-dashboard-middle">
      <section className="admin-order-overview" aria-labelledby="order-overview-title"><header className="panel-head"><h2 id="order-overview-title">Tình hình đơn hàng</h2><Link to="/admin/don-hang">Chi tiết <ChevronRight size={15} /></Link></header><div className="admin-order-overview-body"><div><span className="admin-small-label">Tổng đơn hàng</span><strong className="admin-order-count">{orders.length}<ShoppingBag size={20} aria-hidden="true" /></strong><ul className="admin-chart-legend">{statuses.map((status, index) => <li key={status.label}><i style={{ background: status.color }} aria-hidden="true" /><span>{status.label}</span><strong>{counts[index]}</strong></li>)}</ul></div><div className="admin-order-rings" role="img" aria-label={statuses.map((status, index) => `${status.label}: ${counts[index]}`).join(", ")}><svg viewBox="0 0 220 220" aria-hidden="true">{statuses.map((status, index) => <g key={status.label} transform="rotate(-90 110 110)"><circle cx="110" cy="110" r={94 - index * 19} fill="none" stroke="var(--admin-panel-muted)" strokeWidth="12" /><circle cx="110" cy="110" r={94 - index * 19} fill="none" stroke={status.color} strokeWidth="12" pathLength="100" strokeDasharray={`${counts[index] / (orders.length || 1) * 100} 100`} strokeLinecap="round" /></g>)}</svg><span><ShoppingBag size={22} /><small>ĐƠN HÀNG</small></span></div></div></section>
      <section className="admin-best-products" aria-labelledby="best-products-title"><header className="panel-head"><h2 id="best-products-title">Sản phẩm nổi bật</h2><Link to="/admin/san-pham">Xem kho <ChevronRight size={15} /></Link></header><div className="admin-featured-products">{products.filter(product => product.status === "bestseller").slice(0, 3).map((product, index) => <Link to={`/san-pham/${product.slug}`} key={product.id} className="admin-featured-product"><span className="admin-product-rank">0{index + 1}</span><ProductMedia index={product.imageIndex} alt={product.name} /><span><strong>{product.name}</strong><small>{product.category}</small></span><b>{formatPrice(product.price)}<small>Còn {product.stock} đôi</small></b></Link>)}</div><div className="admin-inventory-hint"><span className="admin-hint-dot" />{products.filter(product => product.stock < 15).length} mẫu có tồn kho dưới 15 đôi<Link to="/admin/san-pham" aria-label="Kiểm tra sản phẩm sắp hết hàng" title="Kiểm tra tồn kho"><ArrowUpRight size={17} /></Link></div></section>
    </div>
    <section className="admin-section admin-recent-orders" aria-labelledby="recent-orders-title"><header className="panel-head"><div><h2 id="recent-orders-title">Đơn hàng gần đây</h2><p>5 đơn hàng mới nhất · Dữ liệu minh họa</p></div><div className="admin-report-actions"><button className="admin-icon-button" onClick={exportReport} aria-label="Xuất báo cáo CSV" title="Xuất báo cáo CSV"><ArrowDownToLine size={18} /></button><Link to="/admin/don-hang">Xem tất cả <ChevronRight size={15} /></Link></div></header><DataTable rows={orders} columns={columns} getKey={row => row.code} /></section>
    <p className="admin-demo-note">Dữ liệu minh họa · Chưa kết nối hệ thống máy chủ</p>
  </div>;
}
