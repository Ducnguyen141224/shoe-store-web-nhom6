import { useCallback, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { ArrowRight, Clock3, Info, RefreshCw, RotateCcw, Truck } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { EvidenceImageGallery } from "@/components/store/evidence-images";
import {
  CopyTrackingButton,
  OrderStatusBadge,
  ProcessingTimeline,
  QueuePagination,
  QueueStatusFilter,
  ReturnShipmentInfoBanner,
  SHIPPING_CARRIERS,
  TrackingDirectionBadge,
  WorkflowProgress,
} from "@/components/store/order-presentation";
import { exchangesApi, exchangeStatuses, type Exchange } from "@/services/exchanges";
import { dateTime } from "@/services/order-api";

type NotifyFn = (msg: string, type: "success" | "error") => void;

const EXCHANGE_STEPS = [
  "Duyệt & giữ size",
  "Nhận & kiểm đôi cũ",
  "Tạo đơn gửi mới",
  "Chờ shipper lấy",
  "Đang giao đôi mới",
] as const;
const REJECT_CHIPS = [
  "Sản phẩm đã qua sử dụng / mất tem hộp nên không đủ điều kiện đổi.",
  "Size/màu yêu cầu đổi tạm hết hàng.",
  "Đã quá thời hạn hỗ trợ đổi hàng 14 ngày."
];
const DELIVERY_FAIL_CHIPS = [
  "Gọi nhiều lần khách không nghe máy, bưu tá hoàn kiện về kho.",
  "Khách đi vắng / hẹn giao lại vào ngày khác.",
  "Địa chỉ nhận hàng chưa chính xác, cần liên hệ khách xác nhận lại."
];

function ExchangeRejectDisclosure({
  summary,
  note,
  onNoteChange,
  busy,
  onReject,
}: {
  summary: string;
  note: string;
  onNoteChange: (value: string) => void;
  busy: boolean;
  onReject: () => void;
}) {
  return <details className="order-disclosure">
    <summary>{summary}</summary>
    <div className="grid gap-3 pt-2">
      <div className="order-reason-chips" aria-label="Gợi ý lý do từ chối">{REJECT_CHIPS.map(text => <button type="button" key={text} disabled={busy} onClick={() => onNoteChange(text)}>{text}</button>)}</div>
      <label className="field">Lý do từ chối (bắt buộc)
        <textarea rows={2} maxLength={1000} value={note} disabled={busy} onChange={e => onNoteChange(e.target.value)} placeholder="Chọn gợi ý trên hoặc nhập lý do gửi khách…" />
      </label>
      <div className="order-action-buttons">
        <Button variant="danger" disabled={busy || !note.trim()} title={!note.trim() ? "Nhập hoặc chọn lý do từ chối ở trên" : undefined} onClick={onReject}>Từ chối yêu cầu</Button>
      </div>
    </div>
  </details>;
}

function ProcessExchange({ exchange, done, notify }: { exchange: Exchange; done: () => void; notify: NotifyFn }) {
  const canAct = ["REQUESTED", "APPROVED", "SHIPPING", "DELIVERY_FAILED"].includes(exchange.status);
  const oldShoeReceived = exchange.returnDeliveryStatus === "DELIVERED_TO_SHOP";
  const [open, setOpen] = useState(canAct);
  const [note, setNote] = useState("");
  const [received, setReceived] = useState(false);
  const [restock, setRestock] = useState(true);
  const [outboundCarrier, setOutboundCarrier] = useState(exchange.outboundCarrier ?? "GHN");
  const [outboundTracking, setOutboundTracking] = useState(exchange.status === "DELIVERY_FAILED" ? "" : (exchange.outboundTrackingCode ?? ""));
  const [confirmMode, setConfirmMode] = useState<"ship" | null>(null);
  const mutation = useMutation({
    mutationFn: (status: string) => exchangesApi.process(exchange, status, note.trim(), restock, received || oldShoeReceived, outboundCarrier, outboundTracking),
    onSuccess: (_data, status) => {
      setConfirmMode(null); setNote("");
      const label = status === "APPROVED" ? "Đã duyệt và giữ sản phẩm thay thế trong 7 ngày."
        : status === "SHIPPING" ? "Đã tạo vận đơn chiều đi gửi hàng đổi. Chờ shipper lấy (Postman PICKED_UP hoặc bấm thủ công)."
        : status === "DELIVERY_FAILED" ? "Đã ghi nhận giao chưa thành công. Có thể cập nhật vận đơn chiều đi và gửi lại."
        : "Đã từ chối yêu cầu đổi hàng.";
      notify(label, "success"); done();
    },
    onError: error => { setConfirmMode(null); notify(error.message, "error"); done(); },
  });
  const confirmReturnMutation = useMutation({
    mutationFn: () => exchangesApi.confirmReturnReceived(exchange.id, received, restock, note, exchange.version),
    onSuccess: () => {
      setNote("");
      notify("Đã xác nhận nhận & kiểm tra đôi giày cũ tại kho. Bước tiếp theo: Tạo đơn gửi đôi mới.", "success");
      done();
    },
    onError: error => { notify(error.message, "error"); done(); },
  });
  const confirmPickupMutation = useMutation({
    mutationFn: () => exchangesApi.confirmOutboundPickup(exchange.id, exchange.version),
    onSuccess: () => {
      notify("Đã xác nhận shipper lấy hàng đổi. Chuyển sang Đang giao đôi mới.", "success");
      done();
    },
    onError: error => { notify(error.message, "error"); done(); },
  });
  const confirmDeliveredMutation = useMutation({
    mutationFn: () => exchangesApi.confirmOutboundDelivered(exchange.id, exchange.version),
    onSuccess: () => {
      notify("Đã xác nhận giao hàng đổi thành công.", "success");
      done();
    },
    onError: error => { notify(error.message, "error"); done(); },
  });
  const busy = mutation.isPending || confirmReturnMutation.isPending || confirmPickupMutation.isPending || confirmDeliveredMutation.isPending;
  const sending = (exchange.status === "APPROVED" && oldShoeReceived) || exchange.status === "DELIVERY_FAILED";
  const awaitingOutboundPickup = exchange.status === "SHIPPING" && exchange.outboundDeliveryStatus === "AWAITING_PICKUP";
  const outboundInTransit = exchange.status === "SHIPPING" && exchange.outboundDeliveryStatus !== "AWAITING_PICKUP";
  const shipmentReady = Boolean(outboundCarrier.trim());
  const exchangeTerminated = exchange.status === "REJECTED"
    ? "Yêu cầu đổi hàng đã bị từ chối."
    : exchange.status === "CANCELLED"
      ? "Yêu cầu đổi hàng đã bị hủy hoặc quá hạn giữ hàng."
      : null;
  const exchangeAllDone = exchange.status === "COMPLETED";
  const exchangeCurrentStep = exchange.status === "REQUESTED" ? 0
    : exchange.status === "APPROVED" && !oldShoeReceived ? 1
    : exchange.status === "APPROVED" || exchange.status === "DELIVERY_FAILED" ? 2
    : awaitingOutboundPickup ? 3
    : 4;
  const guidance = exchange.status === "REQUESTED" ? "Bước 1/5 · Xem ảnh minh chứng & duyệt giữ size"
    : exchange.status === "APPROVED" && !oldShoeReceived ? "Bước 2/5 · Chờ nhận & kiểm tra đôi giày cũ tại kho"
    : exchange.status === "APPROVED" ? "Bước 3/5 · Đã nhận đôi cũ — Tạo vận đơn chiều đi gửi đôi mới"
    : awaitingOutboundPickup ? "Bước 4/5 · Đã tạo vận đơn · Chờ shipper lấy hàng (bắn PICKED_UP hoặc bấm thủ công)"
    : outboundInTransit ? "Bước 5/5 · Shipper đang giao đôi mới · Bắn DELIVERED / bấm thủ công (hoặc ghi nhận thất bại)"
    : exchange.status === "DELIVERY_FAILED" ? "Bước 3/5 · Khách chưa nhận được hàng — Tạo vận đơn mới để giao lại"
    : exchange.status === "COMPLETED" ? (exchange.sourceExchangeId ? "Khách đã nhận hàng đổi (Lần 2/2 · Đã hết lượt đổi tiếp)" : "Khách đã nhận hàng đổi (Lần 1/2 · Còn 1 lượt đổi trong 14 ngày)")
    : "Yêu cầu đã kết thúc";
  const outboundBannerTitle = awaitingOutboundPickup
    ? `Đã tạo vận đơn gửi đôi mới: ${exchange.outboundCarrier} · ${exchange.outboundTrackingCode}`
    : outboundInTransit
      ? `Đang giao đôi mới: ${exchange.outboundCarrier} · ${exchange.outboundTrackingCode}`
      : exchange.status === "DELIVERY_FAILED"
        ? `Giao đôi mới chưa thành công: ${exchange.outboundCarrier} · ${exchange.outboundTrackingCode}`
        : `Đã giao đôi mới thành công: ${exchange.outboundCarrier} · ${exchange.outboundTrackingCode}`;
  const outboundHint = exchange.receivedAt
    ? `${exchange.receiptAutomatic ? "Hệ thống tự xác nhận nhận hàng" : "Đã xác nhận nhận hàng"}: ${dateTime(exchange.receivedAt)}`
    : exchange.status === "DELIVERY_FAILED"
      ? "Khách chưa nhận được hàng, kiện đã hoàn về shop. Tạo vận đơn chiều đi mới ở bên dưới để giao lại (không trừ kho lần 2)."
      : awaitingOutboundPickup
        ? "Đang chờ bưu tá tới shop lấy hàng — bắn Postman PICKED_UP theo mã chiều đi này, hoặc bấm xác nhận shipper đã lấy hàng thủ công bên dưới."
        : "Shipper đã lấy hàng và đang giao đến khách — bắn Postman DELIVERED / RETURNED_TO_SHOP (kèm note), chờ khách tự xác nhận hoặc thao tác thủ công bên dưới.";
  const handleReceivedChange = (next: boolean) => {
    setReceived(next);
    if (next) setRestock(true);
  };
  return <article className="ops-card" data-active={canAct}>
    <ConfirmActionDialog open={confirmMode !== null} onOpenChange={next => { if (!next) setConfirmMode(null); }} busy={busy}
      eyebrow="GIAO HÀNG THAY THẾ · CHIỀU ĐI" title={exchange.status === "DELIVERY_FAILED" ? "Tạo lại vận đơn chiều đi gửi hàng đổi?" : "Xác nhận tạo vận đơn gửi đôi mới cho khách?"}
      description="Yêu cầu sẽ tạo vận đơn ở trạng thái Chờ shipper lấy hàng. Sau đó bắn Postman PICKED_UP → DELIVERED, bấm xác nhận thủ công hoặc chờ khách xác nhận đã nhận để kết thúc."
      details={[{ label: "Mã đơn gốc", value: exchange.orderCode }, { label: "Sản phẩm thay thế", value: `${exchange.replacementColor} · Size ${exchange.replacementSize} × ${exchange.quantity}` },
        { label: "Vận đơn chiều đi (Shop → Khách)", value: `${outboundCarrier} · ${outboundTracking.trim() || "Hệ thống tự sinh mã mới"}` }]}
      effect={exchange.status === "DELIVERY_FAILED" ? "Cập nhật vận đơn chiều đi gửi lại, giữ nguyên tồn kho đã xuất."
        : `Xuất ${exchange.quantity} sản phẩm thay thế (${exchange.replacementColor} · Size ${exchange.replacementSize}) ra khỏi kho để giao cho khách.`}
      confirmLabel="Xác nhận tạo vận đơn"
      onConfirm={() => mutation.mutate("SHIPPING")} />
    <header className="ops-card-heading"><h2>{exchange.orderCode}<small>Đổi hàng #{exchange.id}{exchange.sourceExchangeId ? ` · Lần 2/2 (tiếp từ #${exchange.sourceExchangeId})` : " · Lần 1/2 (từ đơn gốc)"}</small></h2>{awaitingOutboundPickup
      ? <OrderStatusBadge status="AWAITING_PICKUP" label="Đã tạo đơn · Chờ shipper lấy" />
      : exchange.status === "APPROVED" && oldShoeReceived
        ? <OrderStatusBadge status="APPROVED" label="Đã nhận đôi cũ · Chờ gửi mới" />
        : <OrderStatusBadge status={exchange.status} label={exchangeStatuses[exchange.status]} />}</header>
    <div className="ops-card-meta"><strong>{exchange.customerName}</strong><span>{exchange.customerEmail}</span><time>{dateTime(exchange.createdAt)}</time></div>
    <div><strong>{exchange.productName} × {exchange.quantity}</strong><div className="ops-exchange-variants"><span>Khách gửi lại: {exchange.originalColor} · Size {exchange.originalSize}</span><ArrowRight size={17} aria-hidden="true" /><span>Gửi thay thế: {exchange.replacementColor} · Size {exchange.replacementSize}</span></div></div>
    <div className="ops-reason"><strong>LÝ DO VÀ TÌNH TRẠNG HÀNG</strong><p>{exchange.reason}</p></div>
    <EvidenceImageGallery keys={exchange.evidenceImages} />
    {(exchange.returnTrackingCode || oldShoeReceived) && <ReturnShipmentInfoBanner
      admin
      carrier={exchange.returnCarrier}
      trackingCode={exchange.returnTrackingCode}
      deliveryStatus={exchange.returnDeliveryStatus}
      shippedAt={exchange.returnShippedAt}
      deliveredAt={exchange.returnDeliveredAt}
    />}
    {exchange.status === "APPROVED" && !oldShoeReceived && exchange.reserveExpiresAt && <div className="payment-status-banner" data-tone="waiting"><Clock3 size={17} aria-hidden="true" /><div><strong>Giữ hàng đến {dateTime(exchange.reserveExpiresAt)}</strong><p>Quá hạn chờ nhận hàng cũ, hệ thống tự hủy và nhả lượng giữ.</p></div></div>}
    {exchange.outboundTrackingCode && <div className="payment-status-banner" data-tone={exchange.status === "COMPLETED" ? "success" : (exchange.status === "DELIVERY_FAILED" || awaitingOutboundPickup) ? "waiting" : "info"}>
      <Truck size={18} aria-hidden="true" />
      <div className="grid gap-1">
        <div className="payment-copy-row">
          <strong>{outboundBannerTitle}</strong>
          <TrackingDirectionBadge direction="OUTBOUND" />
          <CopyTrackingButton code={exchange.outboundTrackingCode} />
        </div>
        {exchange.outboundShippedAt && <p>Tạo vận đơn lúc {dateTime(exchange.outboundShippedAt)}</p>}
        <p>{outboundHint}</p>
      </div>
    </div>}
    <WorkflowProgress
      steps={EXCHANGE_STEPS}
      currentStep={exchangeCurrentStep}
      allDone={exchangeAllDone}
      terminatedMessage={exchangeTerminated}
      ariaLabel="Tiến trình xử lý đổi hàng"
    />
    <div className="ops-card-actions"><span>{guidance}</span><Button variant={canAct ? "primary" : "outline"} aria-expanded={open} onClick={() => setOpen(!open)}>{open ? "Thu gọn" : canAct ? "Mở xử lý và theo dõi" : "Xem lịch sử"}<ArrowRight size={15} aria-hidden="true" /></Button></div>
    {open && <div className="ops-processing"><Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(exchange.orderCode)}`}>Xem đơn hàng gốc →</Link>
      {exchange.staffNote && <div className="order-guidance">Ghi chú gần nhất: {exchange.staffNote}</div>}
      {canAct && <section className="order-action-panel" aria-label="Bước xử lý tiếp theo">
        {exchange.status === "REQUESTED" && <>
          <h3>Bước 1/5 · Xem ảnh minh chứng &amp; Duyệt giữ size mới</h3>
          <p>Kiểm tra ảnh khách chụp ở trên. Duyệt để giữ size thay thế trong 7 ngày và chờ nhận đôi cũ về kho.</p>
          <div className="order-action-buttons">
            <Button disabled={busy} onClick={() => mutation.mutate("APPROVED")}>{busy ? "Đang xử lý…" : "Duyệt và giữ hàng 7 ngày"}</Button>
          </div>
          <ExchangeRejectDisclosure summary="Từ chối yêu cầu đổi hàng" note={note} onNoteChange={setNote} busy={busy} onReject={() => mutation.mutate("REJECTED")} />
        </>}
        {exchange.status === "APPROVED" && !oldShoeReceived && <>
          <h3>Bước 2/5 · Nhận &amp; kiểm tra đôi giày cũ tại kho</h3>
          <p>Khi đôi cũ về tới kho (không cần bắn Postman chiều về), mở hộp đối chiếu với ảnh khách gửi rồi xác nhận. Sau bước này mới hiện form tạo đơn gửi đôi mới.</p>
          <div className="grid gap-2">
            <label className="flex items-start gap-2 text-sm cursor-pointer"><input type="checkbox" checked={received} disabled={busy} onChange={e => handleReceivedChange(e.target.checked)} /> Đã nhận đôi giày cũ tại kho và kiểm tra đạt điều kiện đổi</label>
            <label className="flex items-start gap-2 text-sm cursor-pointer"><input type="checkbox" checked={restock} disabled={busy || !received} onChange={e => setRestock(e.target.checked)} /> Đôi cũ còn nguyên vẹn, nhập lại kho bán</label>
          </div>
          <div className="order-action-buttons">
            <Button disabled={busy || !received} onClick={() => confirmReturnMutation.mutate()}>{confirmReturnMutation.isPending ? "Đang xác nhận…" : "Xác nhận đã nhận & kiểm tra đôi cũ"}</Button>
          </div>
          <ExchangeRejectDisclosure summary="Đôi cũ không đạt điều kiện đổi (Từ chối yêu cầu)" note={note} onNoteChange={setNote} busy={busy} onReject={() => mutation.mutate("REJECTED")} />
        </>}
        {sending && <>
          <h3>{exchange.status === "DELIVERY_FAILED" ? "Bước 3/5 · Tạo vận đơn chiều đi mới để giao lại" : "Bước 3/5 · Tạo vận đơn chiều đi gửi đôi mới"}</h3>
          <p>{exchange.status === "DELIVERY_FAILED"
            ? "Kiện đôi mới đã hoàn về kho do giao chưa thành công (đã tạm dừng tự động hoàn tất 14 ngày). Liên hệ lại khách rồi tạo mã vận đơn chiều đi mới bên dưới để giao lại — hệ thống giữ nguyên tồn kho, không xuất trừ kho lần 2."
            : "Đôi cũ đã kiểm tra xong tại kho. Chọn ĐVVC (để trống mã để tự sinh) để xuất kho và tạo vận đơn gửi đôi mới cho khách."}</p>
          <div className="grid gap-2 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3">
            <div className="order-reason-chips" aria-label="Chọn nhanh đơn vị vận chuyển chiều đi">{SHIPPING_CARRIERS.map(c => <button type="button" key={c} disabled={busy} onClick={() => setOutboundCarrier(c)}>{c}</button>)}</div>
            <div className="grid gap-2 sm:grid-cols-2">
              <label className="field">Đơn vị vận chuyển chiều đi<input required maxLength={80} value={outboundCarrier} disabled={busy} onChange={e => setOutboundCarrier(e.target.value)} /></label>
              <label className="field">Mã vận đơn chiều đi (Shop → Khách · để trống tự sinh)<input maxLength={80} placeholder="Để trống hệ thống tự sinh (VD: GHN12345678)" value={outboundTracking} disabled={busy} onChange={e => setOutboundTracking(e.target.value)} /></label>
            </div>
          </div>
          <div className="order-action-buttons">
            <Button disabled={busy || !shipmentReady} onClick={() => setConfirmMode("ship")}>{exchange.status === "DELIVERY_FAILED" ? "Tạo vận đơn chiều đi gửi lại hàng đổi" : "Tạo vận đơn chiều đi & Gửi đôi mới"}</Button>
          </div>
        </>}
        {awaitingOutboundPickup && <>
          <h3>Bước 4/5 · Đang chờ shipper tới shop lấy đôi mới</h3>
          <p>Sao chép mã vận đơn gắn nhãn <strong>Chiều đi · Shop → Khách</strong> ở trên rồi bắn Postman sự kiện <code>PICKED_UP</code>, hoặc bấm xác nhận thủ công bên dưới để chuyển sang <strong>Bước 5/5 · Đang giao đôi mới</strong>.</p>
          <div className="order-action-buttons">
            <Button variant="outline" disabled={busy} onClick={() => confirmPickupMutation.mutate()}>{confirmPickupMutation.isPending ? "Đang xử lý…" : "Xác nhận shipper đã lấy hàng (thủ công)"}</Button>
          </div>
        </>}
        {outboundInTransit && <>
          <h3>Bước 5/5 · Shipper đang giao đôi mới cho khách</h3>
          <p>Bắn Postman sự kiện <code>DELIVERED</code> (hoặc khách tự bấm “Tôi đã nhận hàng đổi”, hoặc bấm xác nhận thủ công bên dưới). Nếu khách không nhận được hàng, bắn Postman <code>RETURNED_TO_SHOP</code> kèm <code>note</code> hoặc mở mục bên dưới.</p>
          <div className="order-action-buttons">
            <Button disabled={busy} onClick={() => confirmDeliveredMutation.mutate()}>{confirmDeliveredMutation.isPending ? "Đang xử lý…" : "Xác nhận giao thành công (thủ công)"}</Button>
          </div>
          <details className="order-disclosure">
            <summary>Khách không nhận được hàng / Ghi nhận giao không thành công</summary>
            <div className="grid gap-3 pt-2">
              <div className="order-reason-chips" aria-label="Gợi ý lý do giao thất bại">{DELIVERY_FAIL_CHIPS.map(text => <button type="button" key={text} disabled={busy} onClick={() => setNote(text)}>{text}</button>)}</div>
              <label className="field">Lý do giao thất bại (bắt buộc)
                <textarea rows={2} maxLength={1000} value={note} disabled={busy} onChange={e => setNote(e.target.value)} placeholder="Nhập lý do khách không nhận được hàng hoặc bưu tá hoàn về…" />
              </label>
              <div className="order-action-buttons">
                <Button variant="outline" disabled={busy || !note.trim()} onClick={() => mutation.mutate("DELIVERY_FAILED")}>Ghi nhận giao không thành công</Button>
              </div>
            </div>
          </details>
        </>}
      </section>}
      {(mutation.error || confirmReturnMutation.error || confirmPickupMutation.error || confirmDeliveredMutation.error) && (
        <p role="alert">{(mutation.error || confirmReturnMutation.error || confirmPickupMutation.error || confirmDeliveredMutation.error)?.message}</p>
      )}
      <details className="order-disclosure" open={!canAct}><summary>Lịch sử xử lý · {exchange.history.length} cập nhật</summary><ProcessingTimeline events={exchange.history.map(event => ({ status: event.status, label: exchangeStatuses[event.status], time: event.occurredAt, note: event.note, actor: event.actorName }))} /></details>
    </div>}
  </article>;
}

export default function ExchangesAdminPage({ statusCounts }: { statusCounts?: Record<string, number> }) {
  const client = useQueryClient();
  const [params] = useSearchParams();
  const orderId = params.get("orderId") ?? undefined;
  const initialStatus = orderId ? "" : (params.get("status") ?? "REQUESTED");
  const [selectedStatus, setStatus] = useState(initialStatus), [page, setPage] = useState(0);
  const [manualFilter, setManualFilter] = useState(Boolean(orderId || params.get("status")));
  const status = !manualFilter && statusCounts
    ? ["REQUESTED", "APPROVED", "SHIPPING", "DELIVERY_FAILED"].find(value => (statusCounts[value] ?? 0) > 0) ?? selectedStatus
    : selectedStatus;
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify: NotifyFn = useCallback((message, type) => setNotice({ id: ++noticeId.current, message, type }), []);
  const query = useQuery({ queryKey: ["exchanges", "admin", orderId ?? "", status, page], queryFn: () => exchangesApi.list(true, orderId, status, page), refetchInterval: 5000, refetchIntervalInBackground: true });
  const refresh = () => {
    void client.invalidateQueries({ queryKey: ["exchanges"] });
    void client.invalidateQueries({ queryKey: ["exchange-holdings"] });
    void client.invalidateQueries({ queryKey: ["after-sales"] });
    void client.invalidateQueries({ queryKey: ["catalog"] });
    void client.invalidateQueries({ queryKey: ["cart"] });
    void client.invalidateQueries({ queryKey: ["orders"] });
  };
  return <section className="ops-page">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <div className="ops-intro"><Info size={20} aria-hidden="true" /><div><h2>Duyệt và tiếp nhận đổi hàng</h2><p>Duyệt giữ hàng → Nhận và kiểm tra hàng cũ → Gửi hàng thay thế → Khách xác nhận đã nhận. Có thể theo dõi vận đơn và xử lý giao lại ngay tại đây.</p></div></div>
    <QueueStatusFilter value={status} onChange={value => { setManualFilter(true); setStatus(value); setPage(0); }} labels={exchangeStatuses} counts={statusCounts} attentionStatuses={["REQUESTED", "APPROVED", "SHIPPING", "DELIVERY_FAILED"]} />
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> yêu cầu đổi hàng {status ? `· ${exchangeStatuses[status as keyof typeof exchangeStatuses] ?? status}` : ""}</> : "Đang tải yêu cầu đổi hàng…"}</span><Button variant="ghost" size="sm" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button></div>
    {query.error && <p role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data?.items.length === 0 && <div className="order-empty"><RotateCcw size={30} aria-hidden="true" /><strong>Không có yêu cầu đổi hàng ở trạng thái này</strong><p>Chọn trạng thái khác để xem các yêu cầu đã xử lý.</p></div>}
    {query.data?.items.map(exchange => <ProcessExchange key={exchange.id + ":" + exchange.version} exchange={exchange} done={refresh} notify={notify} />)}
    {query.data && <QueuePagination page={page} totalPages={query.data.totalPages} busy={query.isFetching} onChange={setPage} />}
  </section>;
}
