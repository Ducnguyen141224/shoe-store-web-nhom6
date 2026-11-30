import { useState, type FormEvent } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { ArrowDownToLine, ArrowRight, ArrowUpRight, BarChart3, Boxes, CircleDollarSign, Landmark, Package, PieChart, RefreshCw, ShoppingBag, ShoppingCart, Wallet } from "lucide-react";
import { DashboardAfterSales } from "@/components/admin/dashboard-after-sales";
import { DashboardChart } from "@/components/admin/dashboard-chart";
import { DashboardDistribution } from "@/components/admin/dashboard-distribution";
import { DataTable } from "@/components/admin/data-table";
import { Button } from "@/components/ui/button";
import { formatPrice } from "@/lib/format";
import { reportApi } from "@/services/report-api";
import "./dashboard.css";

function presetRange(days: number) {
  const today = new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Ho_Chi_Minh" }).format(new Date());
  const start = new Date(today + "T00:00:00Z");
  start.setUTCDate(start.getUTCDate() - days + 1);
  return { startDate: start.toISOString().slice(0, 10), endDate: today };
}
const count = (value: number) => new Intl.NumberFormat("vi-VN").format(value);


export default function DashboardPage() {
  const client = useQueryClient();
  const [days, setDays] = useState(30);
  const [period, setPeriod] = useState("30");
  const [draftRange, setDraftRange] = useState(() => presetRange(30));
  const [range, setRange] = useState<{ startDate: string; endDate: string }>();
  const [rangeError, setRangeError] = useState("");
  function choosePeriod(value: string) {
    setPeriod(value);
    setRangeError("");
    if (value !== "custom") {
      setDays(Number(value)); setRange(undefined); setDraftRange(presetRange(Number(value)));
    }
  }
  function applyRange(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    const nextRange = { startDate: String(fields.get("startDate") ?? ""), endDate: String(fields.get("endDate") ?? "") };
    const length = (Date.parse(nextRange.endDate) - Date.parse(nextRange.startDate)) / 86400000 + 1;
    if (!Number.isFinite(length) || length < 1 || length > 365) {
      setRangeError("Chọn đủ hai ngày, đến ngày không trước từ ngày và tối đa 365 ngày."); return;
    }
    setRangeError(""); setPeriod("custom"); setDraftRange(nextRange); setRange(nextRange);
  }
  const [metric, setMetric] = useState("completed");
  const [chartMetric, setChartMetric] = useState<"revenue" | "orders">("revenue");
  const query = useQuery({ queryKey: ["dashboard", days, metric, range], queryFn: () => reportApi.getDashboardSummary(days, metric, range) });
  const data = query.data;
  const series = data?.revenueChart.map(p => ({ label: p.date, value: Number(chartMetric === "revenue" ? p.revenue : p.orderCount) })) ?? [];
  const periodTotal = series.reduce((sum, p) => sum + p.value, 0);
  const cards = data ? [
    { icon: CircleDollarSign, label: "Doanh thu thuần", value: formatPrice(data.totalRevenue), note: "Đơn hoàn thành đặt trong kỳ, trừ tiền đã hoàn của các đơn này", featured: true },
    { icon: ShoppingCart, label: "Tổng đơn hàng", value: count(data.totalOrders), note: "Đơn đặt trong kỳ, gồm tất cả trạng thái" },
    { icon: Wallet, label: "Tiền mặt", value: formatPrice(data.cashCollected), note: "COD đã xác nhận thu tiền trong kỳ, chưa trừ hoàn tiền" },
    { icon: Landmark, label: "Chuyển khoản", value: formatPrice(data.transferCollected), note: "Chuyển khoản đã đối soát trong kỳ, chưa trừ hoàn tiền" },
  ] : [];
  return <div className="soleva-sales-dashboard" aria-label="Dashboard kinh doanh SOLEVA">
    <header className="sales-heading">
      <div className="sales-filter-group">
        <form className="sales-date-filter" onSubmit={applyRange} aria-label="Lọc số liệu theo thời gian">
          <label className="sales-select"><span>Khoảng thời gian</span><select value={period} onChange={e => choosePeriod(e.target.value)}><option value="7">7 ngày qua</option><option value="30">30 ngày qua</option><option value="90">90 ngày qua</option><option value="custom">Tùy chọn</option></select></label>
          <label className="sales-date-field"><span>Từ ngày</span><input type="date" name="startDate" required value={draftRange.startDate} aria-invalid={!!rangeError} aria-describedby={rangeError ? "sales-range-error" : undefined} onChange={e => { const value = e.target.value; setDraftRange(current => ({ ...current, startDate: value })); setPeriod("custom"); setRangeError(""); }} /></label>
          <label className="sales-date-field"><span>Đến ngày</span><input type="date" name="endDate" required value={draftRange.endDate} aria-invalid={!!rangeError} aria-describedby={rangeError ? "sales-range-error" : undefined} onChange={e => { const value = e.target.value; setDraftRange(current => ({ ...current, endDate: value })); setPeriod("custom"); setRangeError(""); }} /></label>
          <Button type="submit" variant="outline">Áp dụng</Button>
        </form>
        {rangeError && <p className="sales-range-error" id="sales-range-error" role="alert">{rangeError}</p>}
      </div>
      <div className="sales-heading-actions">
        <button type="button" className="sales-refresh" aria-label="Làm mới số liệu" title="Làm mới số liệu" disabled={query.isFetching} onClick={() => void client.invalidateQueries({ queryKey: ["dashboard"] })}><RefreshCw size={17} className={query.isFetching ? "sales-spinning" : ""} aria-hidden="true" /></button>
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

          </div>
          <div className="sales-chart-toolbar"><div className="sales-segmented" aria-label="Chỉ số biểu đồ"><button type="button" aria-pressed={chartMetric === "revenue"} onClick={() => setChartMetric("revenue")}>Doanh thu</button><button type="button" aria-pressed={chartMetric === "orders"} onClick={() => setChartMetric("orders")}>Đơn hàng</button></div>
            <label className="sales-select"><span className="sr-only">Lọc đơn hàng trên biểu đồ</span><select value={metric} onChange={e => setMetric(e.target.value)}><option value="completed">Đã hoàn thành</option><option value="all">Tất cả trừ đơn hủy</option></select></label>
          </div>
          <div className="sales-period-total"><strong>{chartMetric === "revenue" ? formatPrice(periodTotal) : count(periodTotal)}</strong><span>{chartMetric === "revenue" ? "Giá trị đơn trong kỳ" : "Đơn hàng trong kỳ"}{query.isFetching ? " · Đang cập nhật…" : ""}</span></div>
          <DashboardChart days={data.days} mode="line" dailyPoints={series} metric={chartMetric} />
          <p className="sales-chart-note">Biểu đồ thể hiện giá trị đơn theo ngày đặt, chưa trừ hoàn tiền. Bộ lọc trạng thái chỉ áp dụng cho biểu đồ.</p>
        </section>
        <section className="sales-panel sales-distribution" aria-labelledby="sales-distribution-title">
          <div className="sales-panel-heading"><div className="sales-section-title"><span className="sales-icon"><PieChart size={19} aria-hidden="true" /></span><div><h3 id="sales-distribution-title">Phân bổ đơn hàng</h3><p>Đơn đặt trong khoảng ngày đã chọn</p></div></div></div>
          <DashboardDistribution counts={data.orderStatusCounts} />
          <Link className="sales-inline-link" to="/admin/hau-mai?tab=orders&status=">Quản lý đơn hàng <ArrowRight size={15} aria-hidden="true" /></Link>
        </section>
      </div>
      <DashboardAfterSales startDate={data.startDate} endDate={data.endDate}>
        <section className="sales-panel sales-products" aria-labelledby="sales-products-title">
          <div className="sales-panel-heading"><div className="sales-section-title"><ShoppingBag size={20} aria-hidden="true" /><div><h3 id="sales-products-title">Sản phẩm bán chạy</h3><p>Top 5 từ đơn hoàn thành đặt trong kỳ</p></div></div><Link className="sales-inline-link" to="/admin/san-pham">Xem tất cả <ArrowRight size={14} aria-hidden="true" /></Link></div>
          {data.topSellingProducts.length ? <DataTable rows={data.topSellingProducts} getKey={p => p.productCode} columns={[
            { key: "name", label: "Sản phẩm", render: p => <div className="sales-product-name"><span className="sales-product-symbol"><Package size={19} aria-hidden="true" /></span><div><strong>{p.productName}</strong><small>{p.productCode}</small></div></div> },
            { key: "quantity", label: "Đã bán", render: p => count(p.quantitySold) },
            { key: "revenue", label: "Giá trị", render: p => <span className="sales-table-money">{formatPrice(p.totalRevenue)}</span> },
          ]} /> : <div className="sales-empty"><ShoppingBag size={28} aria-hidden="true" /><strong>Chưa có sản phẩm bán ra</strong><p>Số liệu sẽ xuất hiện khi có đơn hoàn thành.</p></div>}
          <div className="sales-stock-strip"><span><Boxes size={15} aria-hidden="true" />{count(data.totalStock)} đôi trong kho</span><Link to="/admin/san-pham">{count(data.lowStockCount)} biến thể sắp hết <ArrowRight size={14} aria-hidden="true" /></Link></div>
        </section>
      </DashboardAfterSales>
    </>}
  </div>;
}
