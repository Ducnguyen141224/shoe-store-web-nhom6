import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { ArrowDownToLine, ArrowRight, ArrowUpRight, BarChart3, Boxes, CircleDollarSign, Package, PieChart, RefreshCw, ShoppingBag, ShoppingCart, Wallet } from "lucide-react";
import { DashboardChart } from "@/components/admin/dashboard-chart";
import { DashboardDistribution } from "@/components/admin/dashboard-distribution";
import { DataTable } from "@/components/admin/data-table";
import { Button } from "@/components/ui/button";
import { formatPrice } from "@/lib/format";
import { apiRequest } from "@/services/http";
import { reportApi } from "@/services/report-api";
import type { DashboardSummary } from "@/types/report";
import "./dashboard.css";
import { AssistantInsights } from "@/components/admin/assistant-insights";

const count = (value: number) => new Intl.NumberFormat("vi-VN").format(value);
function orderStatusClass(status: string) {
  return ({ "Hoàn thành": "status-complete", "Đang giao hàng": "status-shipping", "Đã xác nhận": "status-confirmed", "Đã hủy": "status-cancelled" } as Record<string, string>)[status] ?? "status-pending";
}

export default function DashboardPage() {
  const [days, setDays] = useState(30);
  const [metric, setMetric] = useState("completed");
  const [chartMetric, setChartMetric] = useState<"revenue" | "orders">("revenue");
  const query = useQuery({ queryKey: ["dashboard", days, metric], queryFn: () => apiRequest<DashboardSummary>("/reports/dashboard?days=" + days + "&metric=" + metric) });
  const data = query.data;
  const series = data?.revenueChart.map(p => ({ label: p.date, value: Number(chartMetric === "revenue" ? p.revenue : p.orderCount) })) ?? [];
  const periodTotal = series.reduce((sum, p) => sum + p.value, 0);
  const cards = data ? [
    { icon: CircleDollarSign, label: "Doanh thu thuần", value: formatPrice(data.totalRevenue), note: "Đơn hoàn thành, đã trừ tiền hoàn", featured: true },
    { icon: ShoppingCart, label: "Tổng đơn hàng", value: count(data.totalOrders), note: "Tất cả trạng thái trong hệ thống" },
    { icon: Boxes, label: "Sản phẩm", value: count(data.totalProducts), note: count(data.totalStock) + " đôi trong kho" },
    { icon: Wallet, label: "Giá trị đơn trung bình", value: formatPrice(data.averageOrderValue), note: "Trung bình trên toàn bộ đơn hàng" },
  ] : [];
  return <div className="soleva-sales-dashboard" aria-label="Dashboard kinh doanh SOLEVA">
    <header className="sales-heading">
      <div className="sales-heading-actions">
        <button type="button" className="sales-refresh" aria-label="Làm mới số liệu" title="Làm mới số liệu" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={17} className={query.isFetching ? "sales-spinning" : ""} aria-hidden="true" /></button>
        <a className="sales-report-button" href={reportApi.getOrdersCsvUrl()}><ArrowDownToLine size={17} aria-hidden="true" />Xuất báo cáo</a>
      </div>
    </header>
    {query.isPending && <div className="sales-loading" role="status"><span className="sr-only">Đang tải dashboard…</span>{[0,1,2,3].map(i => <div className="sales-skeleton" key={i} />)}<div className="sales-skeleton sales-skeleton-chart" /></div>}
    {query.error && <div className="sales-error" role="alert"><div><strong>Chưa tải được số liệu</strong><p>{query.error.message}</p></div><Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></div>}
    {data && <>
      <dl className="sales-kpis">{cards.map(({ icon: Icon, label, value, note, featured }) => <div className="sales-kpi" data-featured={!!featured} key={label}>
        <div className="sales-kpi-top"><span className="sales-icon"><Icon size={20} strokeWidth={1.8} aria-hidden="true" /></span><ArrowUpRight size={17} aria-hidden="true" /></div>
        <dt>{label}</dt><dd>{value}</dd><small>{note}</small>
      </div>)}</dl>
      <div className="sales-analysis-grid">
        <section className="sales-panel sales-revenue" aria-labelledby="sales-revenue-title">
          <div className="sales-panel-heading"><div className="sales-section-title"><span className="sales-icon"><BarChart3 size={19} aria-hidden="true" /></span><div><h3 id="sales-revenue-title">Tổng quan doanh thu</h3><p>Giá trị theo ngày đặt · Giờ Việt Nam</p></div></div>
            <label className="sales-select"><span className="sr-only">Khoảng thời gian</span><select value={days} onChange={e => setDays(Number(e.target.value))}><option value={7}>7 ngày qua</option><option value={30}>30 ngày qua</option><option value={90}>90 ngày qua</option></select></label>
          </div>
          <div className="sales-chart-toolbar"><div className="sales-segmented" aria-label="Chỉ số biểu đồ"><button type="button" aria-pressed={chartMetric === "revenue"} onClick={() => setChartMetric("revenue")}>Doanh thu</button><button type="button" aria-pressed={chartMetric === "orders"} onClick={() => setChartMetric("orders")}>Đơn hàng</button></div>
            <label className="sales-select"><span className="sr-only">Lọc đơn hàng trên biểu đồ</span><select value={metric} onChange={e => setMetric(e.target.value)}><option value="completed">Đã hoàn thành</option><option value="all">Tất cả trừ đơn hủy</option></select></label>
          </div>
          <div className="sales-period-total"><strong>{chartMetric === "revenue" ? formatPrice(periodTotal) : count(periodTotal)}</strong><span>{chartMetric === "revenue" ? "Giá trị đơn trong kỳ" : "Đơn hàng trong kỳ"}{query.isFetching ? " · Đang cập nhật…" : ""}</span></div>
          <DashboardChart days={days} mode="line" dailyPoints={series} metric={chartMetric} />
          <p className="sales-chart-note">Biểu đồ tính theo bộ lọc. Doanh thu thuần phía trên là số toàn kỳ, đã trừ các khoản hoàn.</p>
        </section>
        <section className="sales-panel sales-distribution" aria-labelledby="sales-distribution-title">
          <div className="sales-panel-heading"><div className="sales-section-title"><span className="sales-icon"><PieChart size={19} aria-hidden="true" /></span><div><h3 id="sales-distribution-title">Phân bổ đơn hàng</h3><p>Trạng thái trên toàn hệ thống</p></div></div></div>
          <DashboardDistribution counts={data.orderStatusCounts} />
          <Link className="sales-inline-link" to="/admin/hau-mai?tab=orders&status=">Quản lý đơn hàng <ArrowRight size={15} aria-hidden="true" /></Link>
        </section>
      </div>
      <div className="sales-bottom-grid">
        <section className="sales-panel sales-products" aria-labelledby="sales-products-title">
          <div className="sales-panel-heading"><div className="sales-section-title"><ShoppingBag size={20} aria-hidden="true" /><h3 id="sales-products-title">Sản phẩm bán chạy</h3></div><Link className="sales-inline-link" to="/admin/san-pham">Xem tất cả <ArrowRight size={14} aria-hidden="true" /></Link></div>
          {data.topSellingProducts.length ? <DataTable rows={data.topSellingProducts} getKey={p => p.productCode} columns={[
            { key: "name", label: "Sản phẩm", render: p => <div className="sales-product-name"><span className="sales-product-symbol"><Package size={19} aria-hidden="true" /></span><div><strong>{p.productName}</strong><small>{p.productCode}</small></div></div> },
            { key: "quantity", label: "Đã bán", render: p => count(p.quantitySold) },
            { key: "revenue", label: "Giá trị", render: p => <span className="sales-table-money">{formatPrice(p.totalRevenue)}</span> },
          ]} /> : <div className="sales-empty"><ShoppingBag size={28} aria-hidden="true" /><strong>Chưa có sản phẩm bán ra</strong><p>Số liệu sẽ xuất hiện khi có đơn hoàn thành.</p></div>}
          <div className="sales-stock-strip"><span><Boxes size={15} aria-hidden="true" />{count(data.totalStock)} đôi trong kho</span><Link to="/admin/san-pham">{count(data.lowStockCount)} biến thể sắp hết <ArrowRight size={14} aria-hidden="true" /></Link></div>
        </section>
        <section className="sales-panel sales-orders" aria-labelledby="sales-orders-title">
          <div className="sales-panel-heading"><div className="sales-section-title"><ShoppingCart size={20} aria-hidden="true" /><h3 id="sales-orders-title">Đơn hàng gần đây</h3></div><Link className="sales-inline-link" to="/admin/hau-mai?tab=orders&status=">Xem tất cả <ArrowRight size={14} aria-hidden="true" /></Link></div>
          {data.recentOrders.length ? <ul className="sales-recent-orders">{data.recentOrders.slice(0,5).map(o => <li key={o.orderId}>
            <span className="sales-customer-avatar" aria-hidden="true">{o.recipientName.trim().split(/\s+/).slice(-2).map(n=>n[0]).join("")}</span>
            <div className="sales-order-person"><strong>{o.recipientName}</strong><Link to={"/admin/hau-mai?tab=orders&status=&q=" + encodeURIComponent(o.orderCode)} title={o.orderCode}>{o.orderCode}</Link></div>
            <strong className="sales-order-amount">{formatPrice(o.totalAmount)}</strong><span className={"status-badge " + orderStatusClass(o.status)}>{o.status}</span>
          </li>)}</ul> : <div className="sales-empty"><ShoppingCart size={28} aria-hidden="true" /><strong>Chưa có đơn hàng</strong><p>Các đơn mới sẽ được cập nhật tại đây.</p></div>}
        </section>
      </div>
    </>}
    <AssistantInsights />
  </div>;
}
