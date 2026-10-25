import { ArrowDownToLine, ArrowUpRight, ChartColumn, ChartNoAxesCombined, ChevronRight, FileText, Package, ShoppingBag, Wallet } from "lucide-react";
import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { DashboardChart } from "@/components/admin/dashboard-chart";
import { DataTable } from "@/components/admin/data-table";
import { ProductMedia } from "@/components/store/product-media";
import { formatPrice, orders, products } from "@/data/products";
import { reportApi } from "@/services/report-api";
import type { DashboardSummary } from "@/types/report";

interface DisplayOrderRow {
  id?: number;
  code: string;
  customer: string;
  date: string;
  total: number;
  status: string;
}

const statusClass: Record<string, string> = {
  "Chờ xác nhận": "status-pending",
  "Đã xác nhận": "status-confirmed",
  "Đang giao hàng": "status-shipping",
  "Hoàn thành": "status-complete",
  "Đã hủy": "status-cancelled",
};

const statuses = [
  { label: "Hoàn thành", color: "var(--admin-violet)" },
  { label: "Chờ xác nhận", color: "var(--admin-rose)" },
  { label: "Đã hủy", color: "var(--admin-coral)" },
  { label: "Đang xử lý", color: "var(--admin-green)" },
] as const;

const orderTime = (date: string) => {
  const [d, m, y] = date.split("/").map(Number);
  return new Date(y, m - 1, d).getTime();
};

export default function AdminDashboard() {
  const [days, setDays] = useState(30);
  const [metric, setMetric] = useState<"all" | "completed">("all");
  const [mode, setMode] = useState<"line" | "bar">("line");
  const [serverData, setServerData] = useState<DashboardSummary | null>(null);
  const [isLive, setIsLive] = useState(false);
  const [isExporting, setIsExporting] = useState(false);

  useEffect(() => {
    let active = true;
    reportApi.getDashboardSummary(days, metric)
      .then(data => {
        if (active) {
          setServerData(data);
          setIsLive(true);
        }
      })
      .catch(() => {
        if (active) {
          setIsLive(false);
        }
      });
    return () => { active = false; };
  }, [days, metric]);

  const activeOrders = orders.filter(order => order.status !== "Đã hủy");
  const metricOrders = activeOrders.filter(order => metric === "all" || order.status === "Hoàn thành");
  const end = Math.max(...orders.map(order => orderTime(order.date)));
  const filtered = metricOrders.filter(order => orderTime(order.date) >= end - (days - 1) * 86400000);

  const total = serverData?.totalRevenue != null
    ? Number(serverData.totalRevenue)
    : filtered.reduce((sum, order) => sum + order.total, 0);

  const counts = statuses.map(({ label }) => {
    if (serverData?.orderStatusCounts) {
      return serverData.orderStatusCounts[label] ?? 0;
    }
    return label === "Đang xử lý"
      ? orders.filter(order => ["Đã xác nhận", "Đang giao hàng"].includes(order.status)).length
      : orders.filter(order => order.status === label).length;
  });

  const totalOrdersCount = serverData?.totalOrders != null ? serverData.totalOrders : orders.length;

  const overview = [
    {
      icon: ShoppingBag,
      label: "Đơn hàng",
      value: `${totalOrdersCount} đơn`,
      href: "/admin/don-hang",
    },
    {
      icon: Package,
      label: "Sản phẩm",
      value: `${serverData?.totalProducts != null ? serverData.totalProducts : products.length} mẫu`,
      href: "/admin/san-pham",
    },
    {
      icon: Wallet,
      label: "Giá trị đơn trung bình",
      value: serverData?.averageOrderValue != null
        ? formatPrice(Number(serverData.averageOrderValue))
        : formatPrice(Math.round(activeOrders.reduce((sum, order) => sum + order.total, 0) / (activeOrders.length || 1))),
      href: "/admin/don-hang",
    },
    {
      icon: ArrowUpRight,
      label: "Tồn kho hiện tại",
      value: `${serverData?.totalStock != null ? serverData.totalStock : products.reduce((sum, p) => sum + p.stock, 0)} đôi`,
      href: "/admin/san-pham",
    },
  ];

  const recentRows: DisplayOrderRow[] = serverData?.recentOrders && serverData.recentOrders.length > 0
    ? serverData.recentOrders.map(o => ({
        id: o.orderId,
        code: o.orderCode,
        customer: o.recipientName,
        date: o.orderedAt.split(" ")[0] || o.orderedAt,
        total: Number(o.totalAmount),
        status: o.status,
      }))
    : orders.map(o => ({
        code: o.code,
        customer: o.customer,
        date: o.date,
        total: o.total,
        status: o.status,
      }));

  const handleDownloadInvoice = async (row: DisplayOrderRow) => {
    if (row.id) {
      try {
        await reportApi.downloadOrderPdf(row.id);
      } catch (err) {
        alert("Lỗi tải PDF đơn hàng: " + (err instanceof Error ? err.message : "Thất bại"));
      }
    } else {
      alert(`Đang ở chế độ dữ liệu mẫu. Mã đơn: ${row.code}`);
    }
  };

  const columns = [
    { key: "code", label: "Mã đơn", render: (row: DisplayOrderRow) => <strong>{row.code}</strong> },
    {
      key: "customer",
      label: "Khách hàng",
      render: (row: DisplayOrderRow) => (
        <span className="admin-customer-name">
          <span className="admin-table-avatar" aria-hidden="true">
            {row.customer.split(" ").at(-1)?.charAt(0)}
          </span>
          {row.customer}
        </span>
      ),
    },
    { key: "date", label: "Ngày đặt", render: (row: DisplayOrderRow) => row.date },
    { key: "total", label: "Tổng tiền", render: (row: DisplayOrderRow) => <span className="price">{formatPrice(row.total)}</span> },
    {
      key: "status",
      label: "Trạng thái",
      render: (row: DisplayOrderRow) => <span className={`status-badge ${statusClass[row.status] || "status-pending"}`}>{row.status}</span>,
    },
    {
      key: "action",
      label: "Phiếu",
      render: (row: DisplayOrderRow) => (
        <button
          type="button"
          onClick={() => handleDownloadInvoice(row)}
          title="Tải hóa đơn PDF"
          aria-label={`Tải hóa đơn PDF ${row.code}`}
          className="admin-icon-button"
        >
          <FileText size={16} />
        </button>
      ),
    },
  ];

  const exportReport = async () => {
    setIsExporting(true);
    try {
      await reportApi.downloadOrdersCsv();
    } catch {
      // Fallback: xuất CSV client-side
      const csv = ["Mã đơn,Ngày đặt,Số sản phẩm,Tổng tiền,Trạng thái", ...orders.map(order => [order.code, order.date, order.items, order.total, order.status].join(","))].join("\r\n");
      const url = URL.createObjectURL(new Blob(["\uFEFF", csv], { type: "text/csv;charset=utf-8;" }));
      const link = document.createElement("a");
      link.href = url;
      link.download = "soleva-bao-cao-don-hang.csv";
      link.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } finally {
      setIsExporting(false);
    }
  };

  const lowStockCount = serverData?.lowStockCount != null
    ? serverData.lowStockCount
    : products.filter(product => product.stock < 15).length;

  const chartPoints = serverData?.revenueChart?.map(p => ({
    label: p.date.substring(0, 5),
    value: Number(p.revenue),
  }));

  return (
    <div className="admin-dashboard">
      <section className="admin-balance-panel" aria-labelledby="balance-title">
        <header className="admin-balance-header">
          <h2 id="balance-title">Hiệu quả kinh doanh</h2>
          <div className="admin-balance-tools">
            <div className="admin-period-control" role="group" aria-label="Khoảng thời gian thống kê">
              {[7, 30].map(value => (
                <button key={value} aria-pressed={days === value} onClick={() => setDays(value)}>
                  {value} ngày
                </button>
              ))}
            </div>
            <div className="admin-chart-modes" role="group" aria-label="Kiểu biểu đồ">
              <button aria-label="Biểu đồ đường" title="Biểu đồ đường" aria-pressed={mode === "line"} onClick={() => setMode("line")}>
                <ChartNoAxesCombined size={18} />
              </button>
              <button aria-label="Biểu đồ cột" title="Biểu đồ cột" aria-pressed={mode === "bar"} onClick={() => setMode("bar")}>
                <ChartColumn size={18} />
              </button>
            </div>
          </div>
        </header>

        <div className="admin-balance-body">
          <div className="admin-balance-summary">
            <div className="admin-metric-tabs" role="group" aria-label="Loại giá trị đơn hàng">
              <button aria-pressed={metric === "all"} onClick={() => setMetric("all")}>Tổng giá trị</button>
              <button aria-pressed={metric === "completed"} onClick={() => setMetric("completed")}>Đã hoàn thành</button>
            </div>
            <p className="admin-balance-value">{formatPrice(total)}</p>
            <span className="admin-balance-context">
              <span className="admin-positive-mark">
                <ShoppingBag size={14} />
                {serverData?.revenueChart ? serverData.revenueChart.reduce((s, p) => s + p.orderCount, 0) : filtered.length} đơn
              </span>
              trong {days} ngày gần nhất
            </span>
            <small>Doanh thu thuần (đã trừ hoàn tiền, loại trừ đơn hủy)</small>
          </div>
          <DashboardChart
            orders={metricOrders}
            end={end}
            days={days}
            mode={mode}
            dailyPoints={chartPoints}
            isLive={isLive}
          />
        </div>

        <dl className="admin-dashboard-stats">
          {overview.map(({ icon: Icon, label, value, href }) => (
            <div key={label}>
              <dt>{label}</dt>
              <dd>
                <Icon size={18} aria-hidden="true" />
                {value}
                <Link to={href} aria-label={`Xem ${label.toLocaleLowerCase("vi")}`} title={`Xem ${label.toLocaleLowerCase("vi")}`}>
                  <ArrowUpRight size={16} />
                </Link>
              </dd>
            </div>
          ))}
        </dl>
      </section>

      <div className="admin-dashboard-middle">
        <section className="admin-order-overview" aria-labelledby="order-overview-title">
          <header className="panel-head">
            <h2 id="order-overview-title">Tình hình đơn hàng</h2>
            <Link to="/admin/don-hang">Chi tiết <ChevronRight size={15} /></Link>
          </header>
          <div className="admin-order-overview-body">
            <div>
              <span className="admin-small-label">Tổng đơn hàng</span>
              <strong className="admin-order-count">
                {totalOrdersCount}
                <ShoppingBag size={20} aria-hidden="true" />
              </strong>
              <ul className="admin-chart-legend">
                {statuses.map((status, index) => (
                  <li key={status.label}>
                    <i style={{ background: status.color }} aria-hidden="true" />
                    <span>{status.label}</span>
                    <strong>{counts[index]}</strong>
                  </li>
                ))}
              </ul>
            </div>
            <div className="admin-order-rings" role="img" aria-label={statuses.map((status, index) => `${status.label}: ${counts[index]}`).join(", ")}>
              <svg viewBox="0 0 220 220" aria-hidden="true">
                {statuses.map((status, index) => (
                  <g key={status.label} transform="rotate(-90 110 110)">
                    <circle cx="110" cy="110" r={94 - index * 19} fill="none" stroke="var(--admin-panel-muted)" strokeWidth="12" />
                    <circle
                      cx="110"
                      cy="110"
                      r={94 - index * 19}
                      fill="none"
                      stroke={status.color}
                      strokeWidth="12"
                      pathLength="100"
                      strokeDasharray={`${counts[index] / (totalOrdersCount || 1) * 100} 100`}
                      strokeLinecap="round"
                    />
                  </g>
                ))}
              </svg>
              <span>
                <ShoppingBag size={22} />
                <small>ĐƠN HÀNG</small>
              </span>
            </div>
          </div>
        </section>

        <section className="admin-best-products" aria-labelledby="best-products-title">
          <header className="panel-head">
            <h2 id="best-products-title">Sản phẩm nổi bật</h2>
            <Link to="/admin/san-pham">Xem kho <ChevronRight size={15} /></Link>
          </header>
          <div className="admin-featured-products">
            {products.filter(product => product.status === "bestseller").slice(0, 3).map((product, index) => (
              <Link to={`/san-pham/${product.slug}`} key={product.id} className="admin-featured-product">
                <span className="admin-product-rank">0{index + 1}</span>
                <ProductMedia index={product.imageIndex} alt={product.name} />
                <span>
                  <strong>{product.name}</strong>
                  <small>{product.category}</small>
                </span>
                <b>
                  {formatPrice(product.price)}
                  <small>Còn {product.stock} đôi</small>
                </b>
              </Link>
            ))}
          </div>
          <div className="admin-inventory-hint">
            <span className="admin-hint-dot" />
            {lowStockCount} mẫu có tồn kho dưới 15 đôi
            <Link to="/admin/san-pham" aria-label="Kiểm tra sản phẩm sắp hết hàng" title="Kiểm tra tồn kho">
              <ArrowUpRight size={17} />
            </Link>
          </div>
        </section>
      </div>

      <section className="admin-section admin-recent-orders" aria-labelledby="recent-orders-title">
        <header className="panel-head">
          <div>
            <h2 id="recent-orders-title">Đơn hàng gần đây</h2>
            <p>{isLive ? "5 đơn hàng mới nhất từ hệ thống máy chủ" : "5 đơn hàng mới nhất · Dữ liệu minh họa"}</p>
          </div>
          <div className="admin-report-actions">
            <button
              className="admin-icon-button"
              onClick={exportReport}
              disabled={isExporting}
              aria-label="Xuất báo cáo CSV"
              title="Xuất báo cáo CSV (Đã khử injection)"
            >
              <ArrowDownToLine size={18} />
            </button>
            <Link to="/admin/don-hang">Xem tất cả <ChevronRight size={15} /></Link>
          </div>
        </header>
        <DataTable rows={recentRows} columns={columns} getKey={row => row.code} />
      </section>

      <p className="admin-demo-note">
        {isLive
          ? "Đã kết nối trực tiếp với REST API Soleva Backend"
          : "Dữ liệu minh họa · Tự động đồng bộ khi REST API Soleva Backend trực tuyến"}
      </p>
    </div>
  );
}

