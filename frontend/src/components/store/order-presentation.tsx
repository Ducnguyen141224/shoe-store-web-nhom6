import { useState, type ReactNode } from "react";
import { Check, CheckCircle2, Clock3, Copy, MapPin, RotateCcw, Truck, XCircle } from "lucide-react";
import { Button } from "@/components/ui/button";
import { dateTime, paymentNames, statusNames, type OrderStatus, type OrderView } from "@/services/order-api";
import "./order-management.css";

export const SHIPPING_CARRIERS = ["GHN", "GHTK", "Viettel Post", "J&T Express"] as const;

export function CopyTrackingButton({ code, label = "Sao chép mã vận đơn" }: { code: string; label?: string }) {
  const [copied, setCopied] = useState(false);
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(code);
    } catch {
      const textarea = document.createElement("textarea");
      textarea.value = code;
      textarea.style.position = "fixed";
      textarea.style.opacity = "0";
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand("copy");
      document.body.removeChild(textarea);
    }
    setCopied(true);
    window.setTimeout(() => setCopied(false), 2000);
  };
  return <button type="button" className="payment-copy-btn" onClick={() => void copy()}>
    {copied ? <><Check size={13} aria-hidden="true" />Đã chép</> : <><Copy size={13} aria-hidden="true" />{label}</>}
  </button>;
}

export function TrackingDirectionBadge({ direction }: { direction: "OUTBOUND" | "RETURN" }) {
  const outbound = direction === "OUTBOUND";
  return <span
    className={`inline-flex items-center gap-1 rounded-md border px-2 py-0.5 text-[11px] font-bold tracking-tight ${
      outbound
        ? "border-[color-mix(in_srgb,var(--cobalt)_35%,transparent)] bg-[color-mix(in_srgb,var(--cobalt)_10%,var(--order-panel))] text-[var(--cobalt)]"
        : "border-[color-mix(in_srgb,var(--order-warning)_40%,transparent)] bg-[color-mix(in_srgb,var(--order-warning)_11%,var(--order-panel))] text-[var(--order-warning)]"
    }`}
  >
    {outbound ? "Chiều đi · Shop → Khách" : "Chiều về · Khách → Shop"}
  </span>;
}

export function ReturnShipmentInfoBanner({
  carrier,
  trackingCode,
  deliveryStatus,
  shippedAt,
  deliveredAt,
  admin = false,
}: {
  carrier?: string | null;
  trackingCode?: string | null;
  deliveryStatus?: string | null;
  shippedAt?: string | null;
  deliveredAt?: string | null;
  admin?: boolean;
}) {
  const delivered = deliveryStatus === "DELIVERED_TO_SHOP";
  if (!trackingCode && !delivered) return null;
  const tone = delivered ? "success" : "info";
  const headline = delivered
    ? `Đã nhận & kiểm tra hàng tại kho${trackingCode ? ` (${carrier || "ĐVVC"} · ${trackingCode})` : ""}`
    : `Khách gửi hàng về: ${carrier || "ĐVVC"} · ${trackingCode}`;
  const hint = delivered
    ? `Cửa hàng đã xác nhận nhận hàng hoàn/đổi${deliveredAt ? ` lúc ${dateTime(deliveredAt)}` : ""}.`
    : (admin
      ? `Khách đã báo gửi hàng${shippedAt ? ` lúc ${dateTime(shippedAt)}` : ""}. Khi nhận được kiện tại kho, bấm xác nhận ở khung xử lý bên dưới (không dùng Postman chiều về).`
      : `Bạn đã báo gửi hàng về kho SOLEVA${shippedAt ? ` lúc ${dateTime(shippedAt)}` : ""}.`);
  return <div className="payment-status-banner" data-tone={tone} role="status">
    <Truck size={18} aria-hidden="true" />
    <div className="grid gap-1">
      <div className="payment-copy-row">
        <strong>{headline}</strong>
        {trackingCode && <TrackingDirectionBadge direction="RETURN" />}
        {admin && trackingCode && <CopyTrackingButton code={trackingCode} />}
      </div>
      <p>{hint}</p>
    </div>
  </div>;
}

export const DEFAULT_RETURN_WAREHOUSE = {
  name: "Kho Hậu Mãi SOLEVA",
  phone: "0983823558",
  address: "Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh",
};

export function ReturnWarehouseHeader({
  warehouseName,
  warehousePhone,
  warehouseAddress,
}: {
  warehouseName?: string | null;
  warehousePhone?: string | null;
  warehouseAddress?: string | null;
}) {
  const name = warehouseName || DEFAULT_RETURN_WAREHOUSE.name;
  const phone = warehousePhone || DEFAULT_RETURN_WAREHOUSE.phone;
  const address = warehouseAddress || DEFAULT_RETURN_WAREHOUSE.address;
  return <div className="flex items-start gap-2 text-sm">
    <MapPin size={16} className="mt-0.5 shrink-0 text-[var(--cobalt)]" aria-hidden="true" />
    <div className="grid gap-1">
      <strong>Địa chỉ kho nhận hàng hoàn / đổi</strong>
      <p className="text-xs leading-relaxed">{name} · SĐT: <strong>{phone}</strong><br />{address}</p>
      <p className="text-xs text-[var(--order-text)]">Đóng gói nguyên hộp giày + ghi chú mã đơn hàng trên kiện trước khi gửi.</p>
    </div>
  </div>;
}

export function ReturnShipmentBox({
  warehouseName,
  warehousePhone,
  warehouseAddress,
  returnCarrier,
  returnTrackingCode,
  returnShippedAt,
  onSubmitShipment,
  busy,
  error,
  children,
  submitLabel,
  submitDisabled,
}: {
  warehouseName?: string | null;
  warehousePhone?: string | null;
  warehouseAddress?: string | null;
  returnCarrier?: string | null;
  returnTrackingCode?: string | null;
  returnShippedAt?: string | null;
  onSubmitShipment: (carrier: string, trackingCode: string) => void;
  busy?: boolean;
  error?: string | null;
  children?: ReactNode;
  submitLabel?: string;
  submitDisabled?: boolean;
}) {
  const [carrier, setCarrier] = useState(returnCarrier ?? "");
  const [tracking, setTracking] = useState(returnTrackingCode ?? "");
  return <div className="grid gap-3 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3">
    <ReturnWarehouseHeader warehouseName={warehouseName} warehousePhone={warehousePhone} warehouseAddress={warehouseAddress} />
    {returnTrackingCode ? <div className="flex flex-wrap items-center gap-2 text-xs font-medium text-[var(--order-success)]">
      <TrackingDirectionBadge direction="RETURN" />
      <span>
        Đã báo gửi hàng qua <strong>{returnCarrier}</strong> · Mã vận đơn: <strong>{returnTrackingCode}</strong>
        {returnShippedAt ? ` (${dateTime(returnShippedAt)})` : ""}
      </span>
    </div> : <form className="grid gap-2 border-t border-[var(--order-border)] pt-2" onSubmit={e => {
      e.preventDefault();
      if (submitDisabled || !carrier.trim() || !tracking.trim()) return;
      onSubmitShipment(carrier, tracking);
    }}>
      <strong className="text-xs font-bold">Báo đã gửi hàng (nhập mã vận đơn để cửa hàng theo dõi &amp; gia hạn giữ size)</strong>
      {children}
      <div className="order-reason-chips" aria-label="Chọn nhanh đơn vị vận chuyển">
        {SHIPPING_CARRIERS.map(c => <button type="button" key={c} onClick={() => setCarrier(c)}>{c}</button>)}
      </div>
      <div className="grid gap-2 sm:grid-cols-2">
        <label className="field">Đơn vị vận chuyển<input required maxLength={80} placeholder="VD: GHN, GHTK…" value={carrier} disabled={busy} onChange={e => setCarrier(e.target.value)} /></label>
        <label className="field">Mã vận đơn gửi trả<input required maxLength={80} placeholder="VD: GHTK889900" value={tracking} disabled={busy} onChange={e => setTracking(e.target.value)} /></label>
      </div>
      <div><Button type="submit" size="sm" variant="outline" disabled={busy || submitDisabled || !carrier.trim() || !tracking.trim()}>{busy ? "Đang gửi…" : (submitLabel ?? "Xác nhận đã gửi hàng")}</Button></div>
      {error && <p className="text-xs text-[var(--danger)]" role="alert">{error}</p>}
    </form>}
  </div>;
}

export function OrderStatusBadge({ status, label, payment = false }: { status: string; label?: string; payment?: boolean }) {
  const tone = ["CANCELLED", "REJECTED", "FAILED", "DELIVERY_FAILED"].includes(status) ? "danger"
    : ["COMPLETED", "PAID", "REFUNDED"].includes(status) ? "success"
    : ["PENDING_CONFIRMATION", "REQUESTED", "PENDING", "UNPAID", "REFUND_PENDING", "CLAIM_REPORTED", "AWAITING_PICKUP"].includes(status) ? "waiting" : "info";
  const Icon = tone === "danger" ? XCircle : tone === "success" ? CheckCircle2 : status === "SHIPPING" ? Truck : status.includes("REFUND") ? RotateCcw : Clock3;
  return <span className="order-state-badge" data-tone={tone}><Icon size={15} aria-hidden="true" />{label ?? (payment ? paymentNames[status] : statusNames[status as OrderStatus]) ?? status}</span>;
}

export function orderNextStep({ order, payment, allowedActions }: OrderView, admin: boolean) {
  if (order.status === "CANCELLED") {
    if (payment?.status === "REFUND_PENDING") {
      if (payment.missing_refund_bank) {
        return admin
          ? "Chờ khách bổ sung STK nhận hoàn (hoặc nhập hộ khách trong đơn)"
          : "Cần bổ sung số tài khoản ngân hàng để nhận tiền hoàn";
      }
      return "Đơn đã hủy · Đang chờ cửa hàng hoàn tiền";
    }
    if (payment?.status === "REFUNDED") return "Đơn đã hủy · Đã hoàn tiền cho khách";
    return "Đơn hàng đã hủy";
  }
  if (order.status === "COMPLETED") return "Đơn hàng đã hoàn thành";
  if (admin) {
    if (order.paymentMethod === "BANK_QR" && payment?.status === "UNPAID") {
      return payment.claim_status === "REPORTED"
        ? "Khách báo đã chuyển khoản · Mở đơn để kiểm tra ngân hàng"
        : "Đang giữ đơn chờ khách thanh toán QR (chưa cần duyệt trước)";
    }
    if (order.status === "PENDING_CONFIRMATION") return "Kiểm tra thông tin và duyệt xác nhận đơn";
    if (order.status === "CONFIRMED") {
      return order.trackingCode
        ? `Đã tạo vận đơn ${order.shippingCarrier ? `${order.shippingCarrier} · ` : ""}${order.trackingCode} · Chờ shipper lấy hàng`
        : "Đóng gói hàng và bấm Tạo vận đơn gọi shipper lấy hàng";
    }
    if (order.status === "SHIPPING" && !allowedActions.includes("COMPLETED")) return "Đang giao COD · Xác nhận đã thu tiền để hoàn thành, hoặc xử lý giao thất bại";
    return "Xác nhận giao thành công hoặc ghi nhận giao thất bại nếu khách không nhận";
  }
  if (order.status === "PENDING_CONFIRMATION") {
    if (order.paymentMethod === "BANK_QR" && payment?.status === "UNPAID") {
      return payment.claim_status === "REPORTED"
        ? "Đã gửi khiếu nại thanh toán · Đang chờ cửa hàng kiểm tra sao kê"
        : "Vui lòng chuyển khoản QR hoặc đổi sang COD trong hạn giữ đơn";
    }
    return "Cửa hàng đang chờ xác nhận đơn của bạn";
  }
  if (order.status === "CONFIRMED") {
    return order.trackingCode
      ? `Đã lên vận đơn (${order.trackingCode}) · Chờ đơn vị vận chuyển lấy hàng`
      : "Cửa hàng đang chuẩn bị hàng";
  }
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

export function WorkflowProgress({
  steps,
  currentStep,
  allDone = false,
  terminatedMessage,
  ariaLabel,
}: {
  steps: readonly string[];
  currentStep: number;
  allDone?: boolean;
  terminatedMessage?: string | null;
  ariaLabel: string;
}) {
  if (terminatedMessage) {
    return <div className="order-guidance"><XCircle size={18} aria-hidden="true" /><span>{terminatedMessage}</span></div>;
  }
  return <ol className="order-progress" aria-label={ariaLabel} style={{ gridTemplateColumns: `repeat(${steps.length}, minmax(0, 1fr))` }}>{steps.map((label, index) => {
    const done = allDone || index < currentStep;
    const active = !allDone && index === currentStep;
    return <li key={label} data-done={done} aria-current={active ? "step" : undefined}>
      <span>{done ? <Check size={14} aria-hidden="true" /> : index + 1}</span>
      <strong>{label}</strong>
    </li>;
  })}</ol>;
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
