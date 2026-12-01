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
  const [confirmMode, setConfirmMode] = useState<"quick" | "complete" | null>(null);
  const mutation = useMutation({
    mutationFn: (status: string) => exchangesApi.process(exchange, status, note.trim(), restock, received, outboundCarrier, outboundTracking),
    onSuccess: (_data, status) => {
      setConfirmMode(null);
      const label = status === "APPROVED"
        ? `Đã duyệt đổi hàng #${exchange.id} và giữ size ${exchange.replacementSize} trong 7 ngày.`
        : status === "COMPLETED"
          ? `Đã hoàn tất đổi hàng #${exchange.id} và cập nhật tồn kho.`
          : `Đã từ chối yêu cầu đổi hàng #${exchange.id}.`;
      setNote("");
      notify(label, "success");
      done();
    },
    onError: error => { setConfirmMode(null); notify(error.message, "error"); done(); }
  });
  const quickComplete = useMutation({
    mutationFn: () => exchangesApi.quickComplete(exchange, note.trim(), restock, true, outboundCarrier, outboundTracking),
    onSuccess: () => {
      setConfirmMode(null);
      setNote("");
      notify(`Đã kiểm tra hàng tại quầy và hoàn tất đổi hàng #${exchange.id}.`, "success");
      done();
    },
    onError: error => { setConfirmMode(null); notify(error.message, "error"); done(); }
  });
  const busy = mutation.isPending || quickComplete.isPending;
  const canAct = exchange.status === "REQUESTED" || exchange.status === "APPROVED";
  const presets = exchange.status === "REQUESTED" ? [...APPROVE_CHIPS, ...REJECT_CHIPS] : REJECT_CHIPS;
  return <article className="ops-card" data-active={canAct}>
    <ConfirmActionDialog
      open={confirmMode !== null}
      onOpenChange={next => { if (!next) setConfirmMode(null); }}
      busy={busy}
      eyebrow="XÁC NHẬN ĐỔI HÀNG"
      title={confirmMode === "quick" ? "Hoàn tất đổi hàng ngay tại quầy?" : "Xác nhận hoàn tất đổi hàng?"}
      description="Kiểm tra kỹ sản phẩm khách gửi trả trước khi xuất size thay thế và cập nhật tồn kho."
      details={[
        { label: "Mã đơn", value: exchange.orderCode },
        { label: "Đổi sang", value: `${exchange.replacementColor} · Size ${exchange.replacementSize} × ${exchange.quantity}` },
        { label: "Hàng trả về", value: restock ? "Nhập lại tồn kho bán" : "Không nhập lại kho bán" }
      ]}
      effect={`Hệ thống sẽ trừ ${exchange.quantity} sản phẩm size ${exchange.replacementSize}${restock ? ` và cộng lại ${exchange.quantity} sản phẩm size ${exchange.originalSize} vào kho` : ""}.`}
      confirmLabel={confirmMode === "quick" ? "Hoàn tất ngay" : "Hoàn tất đổi hàng"}
      onConfirm={() => {
        if (confirmMode === "quick") quickComplete.mutate();
        else if (confirmMode === "complete") mutation.mutate("COMPLETED");
      }}
    />
    <header className="ops-card-heading"><h2>{exchange.orderCode}<small>Yêu cầu đổi hàng #{exchange.id}</small></h2><OrderStatusBadge status={exchange.status} label={exchangeStatuses[exchange.status]} /></header>
    <div className="ops-card-meta"><strong>{exchange.customerName}</strong><span>{exchange.customerEmail}</span><time>{dateTime(exchange.createdAt)}</time></div>
    <div><strong>{exchange.productName} × {exchange.quantity}</strong><div className="ops-exchange-variants"><span>Đã mua: {exchange.originalColor} · Size {exchange.originalSize}</span><ArrowRight size={17} aria-hidden="true" /><span>Muốn đổi: {exchange.replacementColor} · Size {exchange.replacementSize}</span></div></div>
    <div className="ops-reason"><strong>LÝ DO VÀ TÌNH TRẠNG HÀNG</strong><p>{exchange.reason}</p></div>
    {exchange.returnTrackingCode && <p className="order-guidance">Khách đã gửi hàng đổi qua <strong>{exchange.returnCarrier}</strong> · Mã vận đơn: <strong>{exchange.returnTrackingCode}</strong></p>}
    {exchange.status === "APPROVED" && exchange.reserveExpiresAt && <div className="payment-status-banner" data-tone="waiting" role="status">
      <Clock3 size={17} aria-hidden="true" />
      <div><strong>Đang giữ size {exchange.replacementSize} đến {dateTime(exchange.reserveExpiresAt)}</strong><p>Nếu quá hạn chưa nhận được hàng trả về, hệ thống tự động hủy và nhả kho.</p></div>
    </div>}
    {exchange.status === "COMPLETED" && <p>{exchange.restockReturned ? "Đã nhập lại hàng trả vào kho bán." : "Hàng trả không nhập lại kho bán."}
      {(exchange.outboundCarrier || exchange.outboundTrackingCode) ? <> · Gửi bù: <strong>{exchange.outboundCarrier || "ĐVVC"}</strong>{exchange.outboundTrackingCode ? ` (${exchange.outboundTrackingCode})` : ""}</> : null}
    </p>}
    <div className="ops-card-actions"><span>{exchange.status === "REQUESTED" ? "Duyệt giữ size 7 ngày hoặc hoàn tất ngay tại quầy" : exchange.status === "APPROVED" ? "Chờ nhận hàng gửi về để hoàn tất" : "Yêu cầu đã kết thúc"}</span><Button variant={canAct ? "primary" : "outline"} aria-expanded={open} onClick={() => setOpen(!open)}>{open ? "Thu gọn" : canAct ? "Mở xử lý đổi hàng" : "Xem lịch sử"}<ArrowRight size={15} aria-hidden="true" /></Button></div>
    {open && <div className="ops-processing"><Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(exchange.orderCode)}`}>Xem đơn hàng gốc →</Link>
    {exchange.staffNote && <div className="order-guidance">Ghi chú gần nhất: {exchange.staffNote}</div>}
    {canAct && <div className="grid gap-3">
      <div className="order-reason-chips" aria-label="Gợi ý ghi chú xử lý">{presets.map(text => <button type="button" key={text} onClick={() => setNote(text)}>{text}</button>)}</div>
      <label className="field">Ghi chú cho khách <span>(tùy chọn khi Duyệt/Hoàn tất, bắt buộc khi Từ chối)</span><textarea rows={2} maxLength={1000} value={note} disabled={busy} onChange={e => setNote(e.target.value)} placeholder="Để trống nếu dùng nội dung mặc định, hoặc nhập lý do cụ thể khi từ chối…" /></label>
      {exchange.status === "REQUESTED" && <label><input type="checkbox" checked={restock} disabled={busy} onChange={e => setRestock(e.target.checked)} /> Nhập lại đôi cũ vào kho bán (nếu hoàn tất ngay tại quầy)</label>}
      {exchange.status === "APPROVED" && <><label><input type="checkbox" checked={received} disabled={busy} onChange={e => { setReceived(e.target.checked); if (e.target.checked) setRestock(true); }} /> Đã nhận và kiểm tra hàng khách gửi trả</label>
        <label><input type="checkbox" checked={restock} disabled={busy || !received} onChange={e => setRestock(e.target.checked)} /> Hàng trả còn nguyên vẹn, nhập lại tồn kho</label></>}
      <div className="grid gap-2 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3">
        <strong className="text-xs font-bold">Vận đơn gửi hàng đổi mới cho khách (tùy chọn khi hoàn tất)</strong>
        <div className="order-reason-chips" aria-label="Chọn nhanh ĐVVC">{SHIPPING_CARRIERS.map(c => <button type="button" key={c} onClick={() => setOutboundCarrier(c)}>{c}</button>)}</div>
        <div className="grid gap-2 sm:grid-cols-2">
          <label className="field">ĐVVC gửi bù<input maxLength={80} placeholder="VD: GHN" value={outboundCarrier} disabled={busy} onChange={e => setOutboundCarrier(e.target.value)} /></label>
          <label className="field">Mã vận đơn gửi bù<input maxLength={80} placeholder="VD: GHN-EX-99" value={outboundTracking} disabled={busy} onChange={e => setOutboundTracking(e.target.value)} /></label>
        </div>
      </div>
      <div className="order-action-buttons">
        {exchange.status === "REQUESTED" && <>
          <Button disabled={busy} onClick={() => mutation.mutate("APPROVED")}>Duyệt &amp; giữ size 7 ngày</Button>
          <Button variant="outline" disabled={busy} onClick={() => setConfirmMode("quick")}>Hoàn tất ngay tại quầy</Button>
        </>}
        {exchange.status === "APPROVED" && <Button disabled={busy || !received} onClick={() => setConfirmMode("complete")}>Hoàn tất đổi hàng</Button>}
        <Button variant="danger" disabled={busy || !note.trim()} title={!note.trim() ? "Nhập hoặc chọn lý do từ chối ở trên" : undefined} onClick={() => mutation.mutate("REJECTED")}>Từ chối</Button>
      </div>
      {!note.trim() && <small>Mẹo: Bấm Duyệt / Hoàn tất ngay không cần gõ ghi chú; chỉ cần nhập hoặc chọn gợi ý khi Từ chối.</small>}
    </div>}
    {(mutation.error || quickComplete.error) && <p role="alert">{(mutation.error || quickComplete.error)?.message} <Button variant="outline" onClick={done}>Tải lại yêu cầu</Button></p>}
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
  const status = !manualFilter && selectedStatus === "REQUESTED" && statusCounts
    && (statusCounts.REQUESTED ?? 0) === 0 && (statusCounts.APPROVED ?? 0) > 0 ? "APPROVED" : selectedStatus;
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify: NotifyFn = useCallback((message, type) => setNotice({ id: ++noticeId.current, message, type }), []);
  const query = useQuery({ queryKey: ["exchanges", "admin", orderId ?? "", status, page], queryFn: () => exchangesApi.list(true, orderId, status, page), refetchInterval: 30000 });
  const refresh = () => {
    void client.invalidateQueries({ queryKey: ["exchanges"] });
    void client.invalidateQueries({ queryKey: ["after-sales"] });
    void client.invalidateQueries({ queryKey: ["catalog"] });
    void client.invalidateQueries({ queryKey: ["cart"] });
    void client.invalidateQueries({ queryKey: ["orders"] });
  };
  return <section className="ops-page">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <div className="ops-intro"><Info size={20} aria-hidden="true" /><div><h2>Duyệt và tiếp nhận đổi hàng</h2><p>Duyệt giữ size mới trong 7 ngày (hoặc bấm Hoàn tất ngay tại quầy nếu hàng đã ở shop). Chỉ bắt buộc lý do khi Từ chối.</p></div></div>
    <QueueStatusFilter value={status} onChange={value => { setManualFilter(true); setStatus(value); setPage(0); }} labels={exchangeStatuses} counts={statusCounts} attentionStatuses={["REQUESTED", "APPROVED"]} />
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> yêu cầu đổi hàng {status ? `· ${exchangeStatuses[status as keyof typeof exchangeStatuses] ?? status}` : ""}</> : "Đang tải yêu cầu đổi hàng…"}</span><Button variant="ghost" size="sm" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button></div>
    {query.error && <p role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data?.items.length === 0 && <div className="order-empty"><RotateCcw size={30} aria-hidden="true" /><strong>Không có yêu cầu đổi hàng ở trạng thái này</strong><p>Chọn trạng thái khác để xem các yêu cầu đã xử lý.</p></div>}
    {query.data?.items.map(exchange => <ProcessExchange key={exchange.id + ":" + exchange.version} exchange={exchange} done={refresh} notify={notify} />)}
    {query.data && <QueuePagination page={page} totalPages={query.data.totalPages} busy={query.isFetching} onChange={setPage} />}
  </section>;
}
