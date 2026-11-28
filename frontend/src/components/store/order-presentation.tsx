import { Check, CheckCircle2, Clock3, RotateCcw, Truck, XCircle } from "lucide-react";
import { Button } from "@/components/ui/button";
import { dateTime, paymentNames, statusNames, type OrderStatus, type OrderView } from "@/services/order-api";
import "./order-management.css";

export function OrderStatusBadge({ status, label, payment = false }: { status: string; label?: string; payment?: boolean }) {
  const tone = ["CANCELLED", "REJECTED", "FAILED"].includes(status) ? "danger"
    : ["COMPLETED", "PAID", "REFUNDED"].includes(status) ? "success"
    : ["PENDING_CONFIRMATION", "REQUESTED", "PENDING", "UNPAID", "REFUND_PENDING"].includes(status) ? "waiting" : "info";
  const Icon = tone === "danger" ? XCircle : tone === "success" ? CheckCircle2 : status === "SHIPPING" ? Truck : status.includes("REFUND") ? RotateCcw : Clock3;
  return <span className="order-state-badge" data-tone={tone}><Icon size={15} aria-hidden="true" />{label ?? (payment ? paymentNames[status] : statusNames[status as OrderStatus]) ?? status}</span>;
}

export function orderNextStep({ order, payment, allowedActions }: OrderView, admin: boolean) {
  if (order.status === "CANCELLED") return payment?.status === "REFUND_PENDING" ? "Đơn đã hủy · Đang chờ cửa hàng hoàn tiền" : "Đơn hàng đã hủy";
  if (order.status === "COMPLETED") return "Đơn hàng đã hoàn thành";
  if (admin) {
    if (order.paymentMethod === "BANK_QR" && payment?.status === "UNPAID") return "Cần đối soát thanh toán trước khi duyệt / giao hàng";
    if (order.status === "PENDING_CONFIRMATION") return "Cần kiểm tra thông tin và xác nhận đơn";
    if (order.status === "CONFIRMED") return "Chuẩn bị hàng và chuyển sang giao hàng";
    if (order.status === "SHIPPING" && !allowedActions.includes("COMPLETED")) return "Cần xác nhận đã thu tiền trước khi hoàn thành";
    return "Xác nhận hoàn thành sau khi khách đã nhận hàng";
  }
  if (order.status === "PENDING_CONFIRMATION") return "Cửa hàng đang chờ xác nhận đơn của bạn";
  if (order.status === "CONFIRMED") return "Cửa hàng đang chuẩn bị hàng";
  return "Đơn hàng đang trên đường giao đến bạn";
}

export function OrderProgress({ status }: { status: OrderStatus }) {
  const steps = ["PENDING_CONFIRMATION", "CONFIRMED", "SHIPPING", "COMPLETED"] as const;
  const current = steps.indexOf(status as typeof steps[number]);
  if (status === "CANCELLED") return <div className="order-guidance"><XCircle size={18} aria-hidden="true" /><span>Đơn đã hủy. Xem lý do và thời điểm trong lịch sử bên dưới.</span></div>;
  return <ol className="order-progress" aria-label="Tiến trình đơn hàng">{steps.map((step, index) => <li key={step} data-done={index < current} aria-current={index === current ? "step" : undefined}>
    <span>{index < current ? <Check size={14} aria-hidden="true" /> : index + 1}</span><strong>{statusNames[step]}</strong>
  </li>)}</ol>;
}

export function ProcessingTimeline({ events }: { events: { status: string; label: string; time: string; note?: string | null; actor?: string }[] }) {
  return <ol className="order-timeline">{events.map((event, index) => <li key={index}>
    <span className="order-timeline-dot" aria-hidden="true" /><div><div className="order-timeline-heading"><strong>{event.label}</strong><time>{dateTime(event.time)}</time></div>
      {event.note && <p>{event.note}</p>}{event.actor && <small>Người xử lý: {event.actor}</small>}</div>
  </li>)}</ol>;
}

export function QueueStatusFilter({ value, onChange, labels }: { value: string; onChange: (status: string) => void; labels: Record<string, string> }) {
  return <div className="order-status-filters" role="group" aria-label="Lọc theo trạng thái">
    {Object.entries({ "": "Tất cả", ...labels }).map(([key, label]) => <button type="button" key={key} aria-pressed={key === value} onClick={() => onChange(key)}>{label}</button>)}
  </div>;
}

export function QueuePagination({ page, totalPages, busy, onChange }: { page: number; totalPages: number; busy: boolean; onChange: (page: number) => void }) {
  if (totalPages <= 1) return null;
  return <nav className="store-pagination order-pagination" aria-label="Phân trang kết quả"><span>Trang <strong>{page + 1}</strong> / {totalPages}</span><div>
    <Button variant="outline" disabled={page === 0 || busy} onClick={() => onChange(page - 1)}>Trang trước</Button>
    <Button variant="outline" disabled={page + 1 >= totalPages || busy} onClick={() => onChange(page + 1)}>Trang sau</Button>
  </div></nav>;
}
