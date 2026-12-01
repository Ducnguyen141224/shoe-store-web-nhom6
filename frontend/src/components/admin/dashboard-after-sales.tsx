import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { ArrowRight, ClipboardList, RotateCcw, Undo2, Wallet, XCircle } from "lucide-react";
import type { ReactNode } from "react";
import { formatPrice } from "@/lib/format";
import { getAfterSalesDashboard } from "@/services/dashboard-after-sales";

const number = (value: number) => new Intl.NumberFormat("vi-VN").format(value);
const types = { CANCEL: "Hủy đơn", EXCHANGE: "Đổi hàng", RETURN: "Trả hàng", REFUND: "Hoàn tiền" };
const statuses: Record<string,string> = {
  REQUESTED: "Chờ duyệt", APPROVED: "Chờ nhận hàng", SHIPPING: "Đang giao hàng đổi", DELIVERY_FAILED: "Giao hàng đổi chưa thành công", COMPLETED: "Đã xử lý",
  REJECTED: "Đã từ chối", CANCELLED: "Đã rút yêu cầu", PENDING: "Chờ hoàn tiền", FAILED: "Hoàn tiền thất bại",
};
function requestLabel(type: keyof typeof types, status: string) {
  if (status === "COMPLETED") return { REFUND: "Đã hoàn tiền", EXCHANGE: "Đã đổi hàng", RETURN: "Đã nhận hàng trả", CANCEL: "Đã hủy đơn" }[type];
  if (status === "CANCELLED") return type === "EXCHANGE" ? "Đã hủy / Quá hạn" : "Khách đã rút";
  return statuses[status] ?? status;
}
function requestTone(type: keyof typeof types, status: string): "success" | "warning" | "info" | "danger" | "muted" {
  if (status === "REJECTED" || status === "FAILED" || status === "DELIVERY_FAILED" || (type === "CANCEL" && status === "COMPLETED")) return "danger";
  if (status === "COMPLETED") return "success";
  if (status === "REQUESTED" || status === "PENDING") return "warning";
  if (status === "APPROVED" || status === "SHIPPING") return "info";
  return "muted";
}
const date = (value: string) => new Intl.DateTimeFormat("vi-VN", {
  day: "2-digit", month: "2-digit", year: "numeric", timeZone: "Asia/Ho_Chi_Minh",
}).format(new Date(value));

export function DashboardAfterSales({ startDate, endDate, children }: { startDate: string; endDate: string; children: ReactNode }) {
  const query = useQuery({ queryKey: ["dashboard", "after-sales", startDate, endDate],
    queryFn: () => getAfterSalesDashboard(startDate,endDate) });
  const data = query.data;
  const queues = data ? [
    { key: "cancellations" as const, label: "hủy đơn", tab: "cancel" },
    { key: "exchanges" as const, label: "đổi hàng", tab: "exchange" },
    { key: "returns" as const, label: "trả hàng", tab: "return" },
    { key: "refunds" as const, label: "khoản hoàn", tab: "refunds" },
  ] : [];
  return <><section className="sales-panel sales-after-sales" aria-labelledby="sales-after-sales-title">
    <div className="sales-panel-heading">
      <div className="sales-section-title"><span className="sales-icon"><RotateCcw size={19} aria-hidden="true" /></span>
        <div><h3 id="sales-after-sales-title">Hủy, đổi trả & hoàn tiền</h3></div>
      </div>
      <Link className="sales-inline-link" to="/admin/hau-mai?tab=cancel">Quản lý yêu cầu <ArrowRight size={14} aria-hidden="true" /></Link>
    </div>
    {query.isPending && <p className="sales-after-message" role="status">Đang tải số liệu hủy, đổi trả…</p>}
    {query.error && <div className="sales-after-message" role="alert"><p>{query.error.message}</p><button type="button" className="sales-inline-link" onClick={() => void query.refetch()}>Thử lại</button></div>}
    {data && <>
      <dl className="sales-after-metrics">
        <div data-tone="danger"><Link className="sales-after-card-link" to="/admin/hau-mai?tab=orders&status=CANCELLED" aria-label="Xem danh sách đơn đã hủy" /><dt>Đơn đã hủy<span className="sales-after-metric-icon"><XCircle size={16} aria-hidden="true" /></span></dt><dd>{number(data.cancelledOrders)}</dd><small>Theo ngày hủy đơn</small></div>
        <div data-tone="info"><Link className="sales-after-card-link" to="/admin/hau-mai?tab=exchange&status=" aria-label="Xem danh sách yêu cầu đổi hàng" /><dt>Yêu cầu đổi hàng<span className="sales-after-metric-icon"><RotateCcw size={16} aria-hidden="true" /></span></dt><dd>{number(data.exchanges.total)}</dd><small>{number(data.exchanges.waiting)} chờ xử lý · {number(data.exchanges.completed)} hoàn tất</small></div>
        <div data-tone="warning"><Link className="sales-after-card-link" to="/admin/hau-mai?tab=return&status=" aria-label="Xem danh sách yêu cầu trả hàng" /><dt>Yêu cầu trả hàng<span className="sales-after-metric-icon"><Undo2 size={16} aria-hidden="true" /></span></dt><dd>{number(data.returns.total)}</dd><small>{number(data.returns.waiting)} chờ xử lý · {number(data.returns.completed)} hoàn tất</small></div>
        <div data-tone="success"><Link className="sales-after-card-link" to="/admin/hau-mai?tab=refunds&status=COMPLETED" aria-label="Xem các khoản đã hoàn tiền" /><dt>Tiền đã hoàn<span className="sales-after-metric-icon"><Wallet size={16} aria-hidden="true" /></span></dt><dd>{formatPrice(data.refundedAmount)}</dd><small>Theo ngày xác nhận hoàn tiền</small></div>
      </dl>
      <div className="sales-after-queue">
        <div className="sales-after-queue-label"><strong>Cần xử lý hiện tại</strong>{data.pending.refunds > 0 && <span className="sales-after-pending-amount">Tiền chờ hoàn: <b>{formatPrice(data.pendingRefundAmount)}</b></span>}</div>
        <div className="sales-after-queue-links">{queues.map(item => <Link key={item.key} to={"/admin/hau-mai?" + new URLSearchParams({ tab: item.tab, status: item.tab === "refunds" ? "PENDING" : item.tab === "cancel" ? "REQUESTED" : "" })}
          data-pending={data.pending[item.key] > 0} title={item.key === "refunds" ? "Chờ hoàn: " + formatPrice(data.pendingRefundAmount) : "Chờ duyệt hoặc tiếp nhận hàng"}>
          <strong>{number(data.pending[item.key])}</strong> {item.label}<ArrowRight size={12} aria-hidden="true" />
        </Link>)}</div>
      </div>
    </>}
  </section>
  <div className="sales-bottom-grid sales-after-bottom-grid">
    <section className="sales-panel sales-request-panel" aria-labelledby="sales-recent-requests-title">
      <div className="sales-panel-heading"><div className="sales-section-title"><ClipboardList size={20} aria-hidden="true" /><h3 id="sales-recent-requests-title">Yêu cầu gần đây</h3></div><span className="sales-request-limit">Tối đa 5 mục trong kỳ</span></div>
      {data ? data.recentRequests.length ? <ul className="sales-request-list">{data.recentRequests.map(row => <li key={row.type + row.id}><Link className="sales-request-link" to={"/admin/hau-mai?" + new URLSearchParams({ tab: "orders", status: "", q: row.orderCode })} aria-label={"Xem đơn " + row.orderCode + " · " + types[row.type]}>
        <div className="sales-request-row-heading">
          <strong>{row.orderCode}</strong>
          <span className="sales-after-status" data-status={row.status} data-tone={requestTone(row.type, row.status)}>{requestLabel(row.type, row.status)}</span>
        </div>
        <p className="sales-request-reason" title={row.reason}>{row.reason}</p>
        <div className="sales-request-row-footer"><span>{types[row.type]} · <time dateTime={row.createdAt}>{date(row.createdAt)}</time></span>
          {row.amount && Number(row.amount) > 0 && <strong title={row.type === "REFUND" ? "Số tiền của khoản hoàn" : row.status === "COMPLETED" ? "Khoản hoàn đã lập" : "Số tiền hoàn dự kiến"}>{formatPrice(row.amount)}{row.type !== "REFUND" && row.status !== "COMPLETED" && <small> dự kiến</small>}</strong>}
        </div>
      </Link></li>)}</ul> : <p className="sales-after-message">Không có yêu cầu trong khoảng ngày này.</p>
        : <p className="sales-after-message">{query.isPending ? "Đang tải yêu cầu…" : "Chưa tải được yêu cầu."}</p>}
      <p className="sales-after-footnote">Một đơn có thể có nhiều yêu cầu hoặc khoản hoàn.</p>
    </section>
    {children}
  </div></>;
}
