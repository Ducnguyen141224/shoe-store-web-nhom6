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
  if (order.status === "CANCELLED") {
    if (payment?.status === "REFUND_PENDING") return "Đơn đã hủy · Đang chờ cửa hàng hoàn tiền";
    if (payment?.status === "REFUNDED") return "Đơn đã hủy · Đã hoàn tiền cho khách";
    return "Đơn hàng đã hủy";
  }
  if (order.status === "COMPLETED") return "Đơn hàng đã hoàn thành";
  if (admin) {
    if (order.paymentMethod === "BANK_QR" && payment?.status === "UNPAID") return "Chờ khách chuyển khoản QR để đối soát trước khi duyệt giao hàng";
    if (order.status === "PENDING_CONFIRMATION") return "Kiểm tra thông tin và duyệt xác nhận đơn";
    if (order.status === "CONFIRMED") return "Đóng gói hàng và chuyển sang đang giao";
    if (order.status === "SHIPPING" && !allowedActions.includes("COMPLETED")) return "Đang giao COD · Xác nhận đã thu tiền để hoàn thành, hoặc xử lý giao thất bại";
    return "Xác nhận giao thành công hoặc ghi nhận giao thất bại nếu khách không nhận";
  }
  if (order.status === "PENDING_CONFIRMATION") {
    return order.paymentMethod === "BANK_QR" && payment?.status === "UNPAID"
      ? "Vui lòng chuyển khoản QR trong thời hạn để xác nhận đơn"
      : "Cửa hàng đang chờ xác nhận đơn của bạn";
  }
  if (order.status === "CONFIRMED") return "Cửa hàng đang chuẩn bị hàng";
  if (order.paymentMethod === "COD" && payment?.status === "UNPAID") return "Đang giao hàng · Chuẩn bị tiền mặt thanh toán khi nhận giày";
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

export function QueueStatusFilter({ value, onChange, labels, counts, attentionStatuses = [] }: {
  value: string;
  onChange: (status: string) => void;
  labels: Record<string, string>;
  counts?: Record<string, number>;
  attentionStatuses?: string[];
}) {
  return <div className="order-status-filters" role="group" aria-label="Lọc theo trạng thái">
    {Object.entries({ "": "Tất cả", ...labels }).map(([key, label]) => {
      const count = counts ? (counts[key] ?? 0) : undefined;
      const urgent = count !== undefined && count > 0 && attentionStatuses.includes(key);
      return <button type="button" key={key} aria-pressed={key === value} onClick={() => onChange(key)}>
        <span>{label}</span>
        {urgent ? <span className="ops-filter-badge">{count > 99 ? "99+" : count}</span>
          : count !== undefined && <small className="ops-filter-count">({count})</small>}
      </button>;
    })}
  </div>;
}

export function QueuePagination({ page, totalPages, busy, onChange }: { page: number; totalPages: number; busy: boolean; onChange: (page: number) => void }) {
  if (totalPages <= 1) return null;
  return <nav className="store-pagination order-pagination" aria-label="Phân trang kết quả"><span>Trang <strong>{page + 1}</strong> / {totalPages}</span><div>
    <Button variant="outline" disabled={page === 0 || busy} onClick={() => onChange(page - 1)}>Trang trước</Button>
    <Button variant="outline" disabled={page + 1 >= totalPages || busy} onClick={() => onChange(page + 1)}>Trang sau</Button>
  </div></nav>;
}
