import { useCallback, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { ArrowRight, Clock3, Info, RefreshCw, RotateCcw } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { OrderStatusBadge, ProcessingTimeline, QueuePagination, QueueStatusFilter, SHIPPING_CARRIERS } from "@/components/store/order-presentation";
import { exchangesApi, exchangeStatuses, type Exchange } from "@/services/exchanges";
import { dateTime } from "@/services/order-api";

type NotifyFn = (msg: string, type: "success" | "error") => void;

const APPROVE_CHIPS = [
  "Đã duyệt, giữ size mới 7 ngày. Vui lòng gửi hàng về shop.",
  "Hàng thay thế còn sẵn trong kho, mời bạn gửi lại sản phẩm cần đổi."
];
const REJECT_CHIPS = [
  "Sản phẩm đã qua sử dụng / mất tem hộp nên không đủ điều kiện đổi.",
  "Size/màu yêu cầu đổi tạm hết hàng.",
  "Đã quá thời hạn hỗ trợ đổi hàng 14 ngày."
];

function ProcessExchange({ exchange, done, notify }: { exchange: Exchange; done: () => void; notify: NotifyFn }) {
  const [open, setOpen] = useState(false);
  const [note, setNote] = useState("");
  const [received, setReceived] = useState(false);
  const [restock, setRestock] = useState(true);
  const [outboundCarrier, setOutboundCarrier] = useState(exchange.outboundCarrier ?? "");
  const [outboundTracking, setOutboundTracking] = useState(exchange.outboundTrackingCode ?? "");
  const [confirmMode, setConfirmMode] = useState<"ship" | null>(null);
  const mutation = useMutation({
    mutationFn: (status: string) => exchangesApi.process(exchange, status, note.trim(), restock, received, outboundCarrier, outboundTracking),
    onSuccess: (_data, status) => {
      setConfirmMode(null); setNote("");
      const label = status === "APPROVED" ? "Đã duyệt và giữ sản phẩm thay thế trong 7 ngày."
        : status === "SHIPPING" ? "Đã ghi nhận gửi hàng đổi. Chờ khách xác nhận đã nhận để hoàn tất."
        : status === "DELIVERY_FAILED" ? "Đã ghi nhận giao chưa thành công. Có thể cập nhật vận đơn và gửi lại."
        : "Đã từ chối yêu cầu đổi hàng.";
      notify(label, "success"); done();
    },
    onError: error => { setConfirmMode(null); notify(error.message, "error"); done(); },
  });
  const busy = mutation.isPending;
  const canAct = ["REQUESTED", "APPROVED", "SHIPPING", "DELIVERY_FAILED"].includes(exchange.status);
  const sending = exchange.status === "APPROVED" || exchange.status === "DELIVERY_FAILED";
  const shipmentReady = Boolean(outboundCarrier.trim() && outboundTracking.trim() && (exchange.status === "DELIVERY_FAILED" || received));
  const guidance = exchange.status === "REQUESTED" ? "Duyệt và giữ hàng thay thế, chờ khách gửi hàng cũ về"
    : exchange.status === "APPROVED" ? "Nhận và kiểm tra hàng cũ trước khi gửi sản phẩm thay thế"
    : exchange.status === "SHIPPING" ? "Hàng đổi đang giao · Chờ khách xác nhận nhận hàng"
    : exchange.status === "DELIVERY_FAILED" ? "Cập nhật vận đơn và gửi lại · Không trừ kho lần nữa"
    : exchange.status === "COMPLETED" ? "Khách đã nhận hàng đổi · Có thể yêu cầu đổi tiếp trong 14 ngày"
    : "Yêu cầu đã kết thúc";
  return <article className="ops-card" data-active={canAct}>
    <ConfirmActionDialog open={confirmMode !== null} onOpenChange={next => { if (!next) setConfirmMode(null); }} busy={busy}
      eyebrow="GIAO HÀNG THAY THẾ" title={exchange.status === "DELIVERY_FAILED" ? "Gửi lại hàng đổi?" : "Xác nhận gửi hàng đổi cho khách?"}
      description="Yêu cầu chuyển sang Đang giao hàng đổi. Hoàn tất khi khách xác nhận đã nhận hoặc hệ thống tự xác nhận sau 14 ngày kể từ lần gửi gần nhất."
      details={[{ label: "Mã đơn gốc", value: exchange.orderCode }, { label: "Sản phẩm thay thế", value: `${exchange.replacementColor} · Size ${exchange.replacementSize} × ${exchange.quantity}` },
        { label: "Giao hàng", value: `${outboundCarrier} · ${outboundTracking}` }]}
      effect={exchange.status === "DELIVERY_FAILED" ? "Cập nhật lần giao lại, giữ nguyên tồn kho đã xuất."
        : `Xuất ${exchange.quantity} sản phẩm thay thế${restock ? ` và nhập lại ${exchange.quantity} sản phẩm khách trả` : "; hàng cũ không nhập lại kho bán"}.`}
      confirmLabel="Xác nhận gửi hàng"
      onConfirm={() => mutation.mutate("SHIPPING")} />
    <header className="ops-card-heading"><h2>{exchange.orderCode}<small>Đổi hàng #{exchange.id}{exchange.sourceExchangeId ? ` · Tiếp từ #${exchange.sourceExchangeId}` : " · Từ đơn gốc"}</small></h2><OrderStatusBadge status={exchange.status} label={exchangeStatuses[exchange.status]} /></header>
    <div className="ops-card-meta"><strong>{exchange.customerName}</strong><span>{exchange.customerEmail}</span><time>{dateTime(exchange.createdAt)}</time></div>
    <div><strong>{exchange.productName} × {exchange.quantity}</strong><div className="ops-exchange-variants"><span>Khách gửi lại: {exchange.originalColor} · Size {exchange.originalSize}</span><ArrowRight size={17} aria-hidden="true" /><span>Gửi thay thế: {exchange.replacementColor} · Size {exchange.replacementSize}</span></div></div>
    <div className="ops-reason"><strong>LÝ DO VÀ TÌNH TRẠNG HÀNG</strong><p>{exchange.reason}</p></div>
    {exchange.returnTrackingCode && <p className="order-guidance">Hàng cũ gửi về: <strong>{exchange.returnCarrier} · {exchange.returnTrackingCode}</strong></p>}
    {exchange.status === "APPROVED" && exchange.reserveExpiresAt && <div className="payment-status-banner" data-tone="waiting"><Clock3 size={17} aria-hidden="true" /><div><strong>Giữ hàng đến {dateTime(exchange.reserveExpiresAt)}</strong><p>Quá hạn chờ nhận hàng cũ, hệ thống tự hủy và nhả lượng giữ.</p></div></div>}
    {exchange.outboundTrackingCode && <div className="payment-status-banner" data-tone={exchange.status === "DELIVERY_FAILED" ? "waiting" : "info"}><div><strong>Gửi hàng thay thế: {exchange.outboundCarrier} · {exchange.outboundTrackingCode}</strong>{exchange.outboundShippedAt && <p>Gửi lúc {dateTime(exchange.outboundShippedAt)}</p>}<p>{exchange.receivedAt ? `${exchange.receiptAutomatic ? "Hệ thống tự xác nhận nhận hàng" : "Khách xác nhận nhận hàng"}: ${dateTime(exchange.receivedAt)}` : exchange.status === "DELIVERY_FAILED" ? "Đang giao không thành công nên hệ thống chưa tự xác nhận. Gửi lại sẽ bắt đầu mốc 14 ngày mới." : "Hệ thống tự xác nhận sau 14 ngày kể từ lần gửi gần nhất nếu khách chưa bấm xác nhận và yêu cầu vẫn đang giao. Mã vận đơn chưa đồng bộ với hãng vận chuyển."}</p></div></div>}
    <div className="ops-card-actions"><span>{guidance}</span><Button variant={canAct ? "primary" : "outline"} aria-expanded={open} onClick={() => setOpen(!open)}>{open ? "Thu gọn" : canAct ? "Mở xử lý và theo dõi" : "Xem lịch sử"}<ArrowRight size={15} aria-hidden="true" /></Button></div>
    {open && <div className="ops-processing"><Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(exchange.orderCode)}`}>Xem đơn hàng gốc →</Link>
      {exchange.staffNote && <div className="order-guidance">Ghi chú gần nhất: {exchange.staffNote}</div>}
      {canAct && <div className="grid gap-3">
        <div className="order-reason-chips">{(exchange.status === "REQUESTED" ? [...APPROVE_CHIPS, ...REJECT_CHIPS] : REJECT_CHIPS).map(text => <button type="button" key={text} onClick={() => setNote(text)}>{text}</button>)}</div>
        <label className="field">Ghi chú cho khách <span>(bắt buộc khi từ chối hoặc giao không thành công)</span><textarea rows={2} maxLength={1000} value={note} disabled={busy} onChange={e => setNote(e.target.value)} /></label>
        {exchange.status === "APPROVED" && <><label><input type="checkbox" checked={received} disabled={busy} onChange={e => setReceived(e.target.checked)} /> Đã nhận và kiểm tra hàng khách gửi trả</label><label><input type="checkbox" checked={restock} disabled={busy || !received} onChange={e => setRestock(e.target.checked)} /> Hàng cũ đủ điều kiện nhập lại kho bán</label></>}
        {sending && <div className="grid gap-2 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3">
          <strong>Vận đơn gửi hàng thay thế cho khách</strong>
          <div className="order-reason-chips">{SHIPPING_CARRIERS.map(c => <button type="button" key={c} onClick={() => setOutboundCarrier(c)}>{c}</button>)}</div>
          <div className="grid gap-2 sm:grid-cols-2"><label className="field">Đơn vị vận chuyển<input required maxLength={80} value={outboundCarrier} disabled={busy} onChange={e => setOutboundCarrier(e.target.value)} /></label><label className="field">Mã vận đơn gửi hàng đổi<input required maxLength={80} value={outboundTracking} disabled={busy} onChange={e => setOutboundTracking(e.target.value)} /></label></div>
        </div>}
        <div className="order-action-buttons">
          {exchange.status === "REQUESTED" && <Button disabled={busy} onClick={() => mutation.mutate("APPROVED")}>Duyệt và giữ hàng 7 ngày</Button>}
          {sending && <Button disabled={busy || !shipmentReady} onClick={() => setConfirmMode("ship")}>{exchange.status === "DELIVERY_FAILED" ? "Gửi lại hàng đổi" : "Đã nhận hàng cũ · Gửi hàng thay thế"}</Button>}
          {["REQUESTED", "APPROVED"].includes(exchange.status) && <Button variant="danger" disabled={busy || !note.trim()} onClick={() => mutation.mutate("REJECTED")}>Từ chối và ghi lý do</Button>}
          {exchange.status === "SHIPPING" && <Button variant="outline" disabled={busy || !note.trim()} onClick={() => mutation.mutate("DELIVERY_FAILED")}>Ghi nhận giao không thành công</Button>}
        </div>
        {exchange.status === "SHIPPING" && <p className="order-guidance">Khách có thể bấm “Tôi đã nhận hàng đổi”. Nếu quên, hệ thống tự xác nhận sau 14 ngày gửi hàng. Hãy ghi nhận giao không thành công nếu hàng chưa giao được.</p>}
      </div>}
      {mutation.error && <p role="alert">{mutation.error.message}</p>}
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
  const query = useQuery({ queryKey: ["exchanges", "admin", orderId ?? "", status, page], queryFn: () => exchangesApi.list(true, orderId, status, page), refetchInterval: 30000 });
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
