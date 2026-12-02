import { useCallback, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowRight, ClipboardCheck, Info, PackageCheck, RefreshCw, RotateCcw, Undo2, Wallet, XCircle } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { EvidenceImageGallery } from "@/components/store/evidence-images";
import { RefundReceipt } from "@/components/store/order-payment";
import { OrderWorkspace } from "@/components/store/order-workspace";
import {
  OrderStatusBadge,
  ProcessingTimeline,
  QueuePagination,
  QueueStatusFilter,
  ReturnShipmentInfoBanner,
  WorkflowProgress,
} from "@/components/store/order-presentation";
import { afterSalesApi, afterSalesStatusLabel, cancelRequestStatuses, refundFilterStatuses, returnRequestStatuses, type AfterSalesRequest, type RequestType } from "@/services/after-sales";
import { apiRequest } from "@/services/http";
import type { RefundSummary } from "@/services/refunds";
import { dateTime, money } from "@/services/order-api";
import ExchangesAdminPage from "@/pages/admin/ExchangesAdminPage";

type NotifyFn = (msg: string, type: "success" | "error") => void;

const RETURN_STEPS = ["Duyệt yêu cầu", "Nhận & kiểm hàng trả", "Hoàn tiền"] as const;
const CANCEL_PRESETS = [
  "Đã duyệt hủy đơn theo yêu cầu của khách hàng.",
  "Đơn hàng đã bàn giao đơn vị vận chuyển nên không thể hủy trực tiếp."
];
const RETURN_REJECT_CHIPS = [
  "Sản phẩm đã qua sử dụng / mất tem hộp nên không đủ điều kiện trả.",
  "Đã quá thời hạn hỗ trợ trả hàng 14 ngày."
];

function RejectDisclosure({
  summary,
  presets,
  note,
  onNoteChange,
  busy,
  onReject,
}: {
  summary: string;
  presets: string[];
  note: string;
  onNoteChange: (value: string) => void;
  busy: boolean;
  onReject: () => void;
}) {
  return <details className="order-disclosure">
    <summary>{summary}</summary>
    <div className="grid gap-3 pt-2">
      <div className="order-reason-chips" aria-label="Gợi ý lý do từ chối">{presets.map(text => <button type="button" key={text} disabled={busy} onClick={() => onNoteChange(text)}>{text}</button>)}</div>
      <label className="field">Lý do từ chối (bắt buộc)
        <textarea rows={2} maxLength={1000} value={note} disabled={busy} onChange={e => onNoteChange(e.target.value)} placeholder="Chọn gợi ý trên hoặc nhập lý do gửi khách…" />
      </label>
      <div className="order-action-buttons">
        <Button variant="danger" disabled={busy || !note.trim()} title={!note.trim() ? "Nhập hoặc chọn lý do từ chối ở trên" : undefined} onClick={onReject}>Từ chối yêu cầu</Button>
      </div>
    </div>
  </details>;
}

function InlineRefundReceipt({ request, refresh, notify }: { request: AfterSalesRequest; refresh: () => void; notify: NotifyFn }) {
  const query = useQuery({ queryKey: ["refunds", "request", request.refundId],
    queryFn: async () => {
      const payment = await apiRequest<{ id: string }>(`/payments/order/${request.orderId}`);
      const refunds = await apiRequest<RefundSummary[]>(`/payments/${payment.id}/refunds`);
      return refunds.find(refund => String(refund.id) === request.refundId) ?? null;
    } });
  if (query.isPending) return <p role="status">Đang tải thông tin khoản hoàn…</p>;
  if (query.error) return <p role="alert">{query.error.message}<Button onClick={() => void query.refetch()}>Thử lại</Button></p>;
  return query.data ? <RefundReceipt refund={query.data} refresh={refresh} onNotify={notify} /> : <p>Không tìm thấy khoản hoàn.</p>;
}

function RequestCard({ request, refresh, notify }: { request: AfterSalesRequest; refresh: () => void; notify: NotifyFn }) {
  const active = request.status === "REQUESTED" || request.status === "APPROVED";
  const inlineRefund = Boolean((request.type === "RETURN" || request.type === "CANCEL") && request.refundId && request.refundStatus === "PENDING");
  const isActionable = active || inlineRefund;
  const [open, setOpen] = useState(isActionable);
  const [note, setNote] = useState("");
  const [received, setReceived] = useState(false);
  const [restock, setRestock] = useState(true);
  const [confirmMode, setConfirmMode] = useState<"approve-cancel" | "quick-return" | "complete-return" | null>(null);
  const process = useMutation({
    mutationFn: (status: string) => afterSalesApi.process(request, status, note.trim(), received, restock),
    onSuccess: (updated, status) => {
      setConfirmMode(null);
      const actionText = status === "REJECTED"
        ? `Đã từ chối yêu cầu #${request.id}.`
        : request.type === "CANCEL"
          ? `Đã duyệt hủy đơn ${request.orderCode}${updated.refundId ? " và lập khoản chờ hoàn tiền." : "."}`
          : status === "APPROVED"
            ? `Đã duyệt trả hàng #${request.id}, chờ nhận hàng gửi về.`
            : `Đã tiếp nhận hàng trả #${request.id} và lập khoản chờ hoàn ${money(request.refundAmount)}.`;
      setNote("");
      notify(actionText, "success");
      refresh();
    },
    onError: error => { setConfirmMode(null); notify(error.message, "error"); refresh(); }
  });
  const quickComplete = useMutation({
    mutationFn: () => afterSalesApi.quickComplete(request, note.trim(), true, restock),
    onSuccess: () => {
      setConfirmMode(null);
      setNote("");
      notify(`Đã hoàn tất nhận hàng trả tại quầy #${request.id} và lập khoản chờ hoàn ${money(request.refundAmount)}.`, "success");
      refresh();
    },
    onError: error => { setConfirmMode(null); notify(error.message, "error"); refresh(); }
  });
  const busy = process.isPending || quickComplete.isPending;
  const returnTerminated = request.status === "REJECTED"
    ? "Yêu cầu trả hàng đã bị từ chối."
    : request.status === "CANCELLED"
      ? "Khách đã rút yêu cầu trả hàng."
      : null;
  const returnAllDone = request.status === "COMPLETED" && request.refundStatus === "COMPLETED";
  const returnCurrentStep = request.status === "REQUESTED" ? 0 : request.status === "APPROVED" ? 1 : 2;
  const nextStep = request.status === "REQUESTED"
    ? (request.type === "CANCEL" ? "Cần duyệt hủy đơn" : "Bước 1/3 · Xem ảnh minh chứng & duyệt yêu cầu")
    : request.status === "APPROVED"
      ? "Bước 2/3 · Nhận & kiểm hàng trả để lập khoản hoàn"
      : inlineRefund ? (request.type === "RETURN" ? "Bước 3/3 · Chờ chuyển khoản hoàn tiền cho khách" : "Chờ chuyển khoản hoàn tiền cho khách") : "Yêu cầu đã kết thúc";
  const handleReceivedChange = (next: boolean) => {
    setReceived(next);
    if (next) setRestock(true);
  };
  return <article className="ops-card" data-active={isActionable}>
    <ConfirmActionDialog
      open={confirmMode !== null}
      onOpenChange={next => { if (!next) setConfirmMode(null); }}
      busy={busy}
      eyebrow={confirmMode === "approve-cancel" ? "XÁC NHẬN HỦY ĐƠN" : "XÁC NHẬN NHẬN HÀNG TRẢ"}
      title={confirmMode === "approve-cancel"
        ? `Duyệt hủy đơn hàng ${request.orderCode}?`
        : confirmMode === "quick-return"
          ? "Hoàn tất nhận hàng trả tại quầy?"
          : "Xác nhận đã kiểm tra hàng trả?"}
      description={confirmMode === "approve-cancel"
        ? "Đơn hàng sẽ chuyển sang đã hủy và hoàn lại toàn bộ tồn kho."
        : "Hệ thống sẽ lập khoản chờ hoàn tiền sau khi xác nhận nhận hàng trả."}
      details={confirmMode === "approve-cancel"
        ? [{ label: "Mã đơn", value: request.orderCode }, ...(Number(request.refundAmount) > 0 ? [{ label: "Tiền hoàn", value: money(request.refundAmount) }] : [])]
        : [
            { label: "Sản phẩm", value: `${request.productName ?? ""} × ${request.quantity ?? 1}` },
            { label: "Tiền hoàn", value: money(request.refundAmount) },
            { label: "Kho hàng", value: restock ? "Nhập lại tồn kho bán" : "Không nhập lại kho bán" }
          ]}
      effect={confirmMode === "approve-cancel"
        ? (Number(request.refundAmount) > 0 ? `Khoản tiền ${money(request.refundAmount)} sẽ được chuyển sang hàng đợi hoàn tiền.` : "Không phát sinh hoàn tiền vì đơn chưa thu tiền.")
        : `Hệ thống sẽ lập khoản chờ hoàn ${money(request.refundAmount)} để Quản trị viên xác nhận chuyển trả.`}
      variant={confirmMode === "approve-cancel" ? "danger" : "primary"}
      confirmLabel={confirmMode === "approve-cancel" ? "Duyệt hủy đơn" : confirmMode === "quick-return" ? "Hoàn tất nhận hàng ngay" : "Hoàn tất nhận hàng trả"}
      onConfirm={() => {
        if (confirmMode === "approve-cancel") process.mutate("APPROVED");
        else if (confirmMode === "quick-return") quickComplete.mutate();
        else if (confirmMode === "complete-return") process.mutate("COMPLETED");
      }}
    />
    <header className="ops-card-heading"><h2>{request.orderCode}<small>{request.type === "CANCEL" ? "Yêu cầu hủy" : "Yêu cầu trả hàng"} #{request.id}</small></h2><OrderStatusBadge status={request.status} label={afterSalesStatusLabel(request.type, request.status)} /></header>
    <div className="ops-card-meta"><strong>{request.customerName}</strong><span>{request.customerEmail}</span><time>{dateTime(request.createdAt)}</time></div>
    {request.type === "RETURN" && <div className="ops-card-facts"><div><strong>{request.productName} × {request.quantity}</strong><p>{request.color} · Size {request.size}</p></div><div className="ops-card-money"><small>{request.refundId ? "Khoản hoàn đã lập" : "Tiền hoàn dự kiến"}</small><strong>{money(request.refundAmount)}</strong></div></div>}
    <div className="ops-reason"><strong>LÝ DO KHÁCH GỬI</strong><p>{request.reason}</p></div>
    {request.type === "RETURN" && <EvidenceImageGallery keys={request.evidenceImages} />}
    {request.type === "RETURN" && (request.returnTrackingCode || request.returnDeliveryStatus === "DELIVERED_TO_SHOP") && <ReturnShipmentInfoBanner
      admin
      carrier={request.returnCarrier}
      trackingCode={request.returnTrackingCode}
      deliveryStatus={request.returnDeliveryStatus}
      shippedAt={request.returnShippedAt}
      deliveredAt={request.returnDeliveredAt}
    />}
    {request.type === "CANCEL" && Number(request.refundAmount) > 0 && <p>Tiền hoàn {request.refundId ? "đã lập" : "dự kiến"}: <strong>{money(request.refundAmount)}</strong></p>}
    {request.refundId && <OrderStatusBadge status={request.refundStatus ?? "PENDING"} label={request.refundStatus === "COMPLETED" ? "Đã hoàn tiền" : request.refundStatus === "FAILED" ? "Hoàn tiền thất bại" : "Chờ quản lý hoàn tiền"} />}
    {request.type === "RETURN" && <WorkflowProgress
      steps={RETURN_STEPS}
      currentStep={returnCurrentStep}
      allDone={returnAllDone}
      terminatedMessage={returnTerminated}
      ariaLabel="Tiến trình xử lý trả hàng"
    />}
    <div className="ops-card-actions"><span>{nextStep}</span><Button variant={isActionable ? "primary" : "outline"} aria-expanded={open} onClick={() => setOpen(!open)}>{open ? "Thu gọn" : isActionable ? "Mở xử lý yêu cầu" : "Xem lịch sử"}<ArrowRight size={15} aria-hidden="true" /></Button></div>
    {open && <div className="ops-processing">
      <Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(request.orderCode)}`}>Xem đơn hàng gốc →</Link>
      {request.staffNote && <div className="order-guidance">Ghi chú gần nhất: {request.staffNote}</div>}
      {isActionable && <section className="order-action-panel" aria-label="Bước xử lý tiếp theo">
        {request.type === "CANCEL" && request.status === "REQUESTED" && <>
          <h3>Bước xử lý tiếp theo · Duyệt yêu cầu hủy đơn</h3>
          <p>Đơn chưa giao cho đơn vị vận chuyển. Duyệt sẽ hủy đơn và hoàn tồn kho ngay.</p>
          <div className="order-action-buttons">
            <Button disabled={busy} onClick={() => setConfirmMode("approve-cancel")}>{busy ? "Đang xử lý…" : "Duyệt hủy đơn"}</Button>
          </div>
          <RejectDisclosure summary="Từ chối yêu cầu hủy" presets={CANCEL_PRESETS} note={note} onNoteChange={setNote} busy={busy} onReject={() => process.mutate("REJECTED")} />
        </>}
        {request.type === "CANCEL" && inlineRefund && <>
          <h3>Bước xử lý tiếp theo · Hoàn tiền đơn đã hủy ({money(request.refundAmount)})</h3>
          <p>Chuyển khoản theo số tài khoản bên dưới rồi nhập mã giao dịch để hoàn tất.</p>
          <InlineRefundReceipt request={request} refresh={refresh} notify={notify} />
        </>}
        {request.type === "RETURN" && request.status === "REQUESTED" && <>
          <h3>Bước 1/3 · Xem ảnh minh chứng &amp; Duyệt yêu cầu trả hàng</h3>
          <p>Kiểm tra ảnh khách chụp ở trên. Nếu hợp lệ, bấm duyệt để chuyển sang bước nhận và kiểm tra hàng trả.</p>
          <div className="order-action-buttons">
            <Button disabled={busy} onClick={() => process.mutate("APPROVED")}>{busy ? "Đang xử lý…" : "Duyệt yêu cầu trả hàng"}</Button>
          </div>
          <details className="order-disclosure">
            <summary>Khách mang giày trả trực tiếp tại quầy (hoàn tất ngay)</summary>
            <div className="grid gap-3 pt-2">
              <label className="flex items-start gap-2 text-sm cursor-pointer"><input type="checkbox" checked={restock} disabled={busy} onChange={e => setRestock(e.target.checked)} /> Nhập lại hàng trả vào tồn kho</label>
              <div className="order-action-buttons">
                <Button variant="outline" disabled={busy} onClick={() => setConfirmMode("quick-return")}>Hoàn tất nhận hàng ngay</Button>
              </div>
            </div>
          </details>
          <RejectDisclosure summary="Từ chối yêu cầu trả hàng" presets={RETURN_REJECT_CHIPS} note={note} onNoteChange={setNote} busy={busy} onReject={() => process.mutate("REJECTED")} />
        </>}
        {request.type === "RETURN" && request.status === "APPROVED" && <>
          <h3>Bước 2/3 · Nhận &amp; kiểm tra hàng trả tại kho</h3>
          <p>Mở kiện hàng khách gửi về (không cần bắn Postman), đối chiếu với ảnh minh chứng, tích kiểm tra rồi bấm lập khoản hoàn tiền.</p>
          <div className="grid gap-2">
            <label className="flex items-start gap-2 text-sm cursor-pointer"><input type="checkbox" checked={received} disabled={busy} onChange={e => handleReceivedChange(e.target.checked)} /> Đã nhận và kiểm tra hàng khách gửi trả</label>
            <label className="flex items-start gap-2 text-sm cursor-pointer"><input type="checkbox" checked={restock} disabled={busy || !received} onChange={e => setRestock(e.target.checked)} /> Hàng còn bán được, nhập lại tồn kho</label>
          </div>
          <div className="order-action-buttons">
            <Button disabled={busy || !received} onClick={() => setConfirmMode("complete-return")}>Xác nhận đã nhận hàng trả &amp; Lập khoản hoàn</Button>
          </div>
          <RejectDisclosure summary="Hàng gửi về không đạt điều kiện (Từ chối trả hàng)" presets={RETURN_REJECT_CHIPS} note={note} onNoteChange={setNote} busy={busy} onReject={() => process.mutate("REJECTED")} />
        </>}
        {request.type === "RETURN" && inlineRefund && <>
          <h3>Bước 3/3 · Chuyển khoản hoàn tiền cho khách ({money(request.refundAmount)})</h3>
          <p>Chuyển khoản theo số tài khoản bên dưới rồi nhập mã giao dịch để hoàn tất yêu cầu trả hàng.</p>
          <InlineRefundReceipt request={request} refresh={refresh} notify={notify} />
        </>}
      </section>}
      {(process.error || quickComplete.error) && <p role="alert">{(process.error || quickComplete.error)?.message} <Button variant="outline" onClick={refresh}>Tải lại yêu cầu</Button></p>}
      <details className="order-disclosure" open={!isActionable}><summary>Lịch sử xử lý · {request.history.length} cập nhật</summary><ProcessingTimeline events={request.history.map(event => ({ status: event.status, label: afterSalesStatusLabel(request.type, event.status), time: event.occurredAt, note: event.note, actor: event.actorName }))} /></details>
    </div>}
  </article>;
}

function RequestQueue({ type, statusCounts }: { type: RequestType; statusCounts?: Record<string, number> }) {
  const client = useQueryClient();
  const [params] = useSearchParams();
  const orderId = params.get("orderId") ?? undefined;
  const [selectedStatus, setStatus] = useState(orderId ? "" : (params.get("status") ?? "REQUESTED")), [page, setPage] = useState(0);
  const [manualFilter, setManualFilter] = useState(Boolean(orderId || params.get("status")));
  const status = !manualFilter && type === "RETURN" && selectedStatus === "REQUESTED" && statusCounts
    && (statusCounts.REQUESTED ?? 0) === 0 && (statusCounts.APPROVED ?? 0) > 0 ? "APPROVED" : selectedStatus;
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify: NotifyFn = useCallback((message, typeNotice) => setNotice({ id: ++noticeId.current, message, type: typeNotice }), []);
  const query = useQuery({ queryKey: ["after-sales", "queue", type, orderId ?? "", status, page], queryFn: () => afterSalesApi.list(true, orderId, type, status, page), refetchInterval: 5000, refetchIntervalInBackground: true });
  const refresh = () => { for (const key of ["after-sales", "orders", "payment", "refunds", "catalog", "exchanges", "exchange-options"]) void client.invalidateQueries({ queryKey: [key] }); };
  const labels: Record<string, string> = type === "CANCEL"
    ? { REQUESTED: cancelRequestStatuses.REQUESTED, COMPLETED: cancelRequestStatuses.COMPLETED, REJECTED: cancelRequestStatuses.REJECTED }
    : { REQUESTED: returnRequestStatuses.REQUESTED, APPROVED: returnRequestStatuses.APPROVED, COMPLETED: returnRequestStatuses.COMPLETED, REJECTED: returnRequestStatuses.REJECTED };
  const attention = type === "CANCEL" ? ["REQUESTED"] : ["REQUESTED", "APPROVED"];
  return <section className="ops-page">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <div className="ops-intro"><Info size={20} aria-hidden="true" /><div><h2>{type === "CANCEL" ? "Duyệt yêu cầu hủy đơn" : "Tiếp nhận và xử lý hàng trả"}</h2><p>{type === "CANCEL" ? "Đơn đã xác nhận cần cửa hàng duyệt hủy (1 click). Chỉ bắt buộc ghi chú khi từ chối." : "Duyệt chờ khách gửi trả hoặc bấm Hoàn tất nhận hàng ngay tại quầy; Quản trị viên có thể xác nhận hoàn tiền ngay trên thẻ."}</p></div></div>
    <QueueStatusFilter value={status} onChange={value => { setManualFilter(true); setStatus(value); setPage(0); }} labels={labels} counts={statusCounts} attentionStatuses={attention} />
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> yêu cầu {status ? `· ${labels[status]}` : ""}</> : "Đang tải yêu cầu…"}</span><Button variant="ghost" size="sm" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button></div>
    {query.error && <p className="order-feedback" role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data?.items.length === 0 && <div className="order-empty"><ClipboardCheck size={30} aria-hidden="true" /><strong>Không có yêu cầu ở trạng thái này</strong><p>Chọn trạng thái khác để xem các yêu cầu đã xử lý.</p></div>}
    {query.data?.items.map(request => <RequestCard key={`${request.id}:${request.version}`} request={request} refresh={refresh} notify={notify} />)}
    {query.data && <QueuePagination page={page} totalPages={query.data.totalPages} busy={query.isFetching} onChange={setPage} />}
  </section>;
}

function RefundQueue({ statusCounts }: { statusCounts?: Record<string, number> }) {
  const client = useQueryClient();
  const [status, setStatus] = useState("PENDING"), [page, setPage] = useState(0);
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify: NotifyFn = useCallback((message, typeNotice) => setNotice({ id: ++noticeId.current, message, type: typeNotice }), []);
  const query = useQuery({ queryKey: ["after-sales", "refunds", status, page], queryFn: () => afterSalesApi.refunds(status, page), refetchInterval: 5000, refetchIntervalInBackground: true });
  const refresh = () => { for (const key of ["after-sales", "orders", "payment", "refunds"]) void client.invalidateQueries({ queryKey: [key] }); };
  const badgeLabels: Record<string, string> = { ...refundFilterStatuses, FAILED: "Thất bại" };
  return <section className="ops-page">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <div className="ops-intro"><Wallet size={20} aria-hidden="true" /><div><h2>Đối soát và xác nhận hoàn tiền</h2><p>Chỉ xác nhận sau khi đã chuyển tiền hoàn thực tế cho khách hàng.</p></div></div>
    <QueueStatusFilter value={status} onChange={value => { setStatus(value); setPage(0); }} labels={refundFilterStatuses} counts={statusCounts} attentionStatuses={["PENDING"]} />
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> khoản hoàn {status ? `· ${badgeLabels[status] ?? status}` : ""}</> : "Đang tải khoản hoàn…"}</span><Button variant="ghost" size="sm" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button></div>
    {query.error && <p className="order-feedback" role="alert">{query.error.message} <Button onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data?.items.length === 0 && <div className="order-empty"><Wallet size={30} aria-hidden="true" /><strong>Không có khoản hoàn phù hợp</strong></div>}
    {query.data?.items.map(refund => <article key={refund.id} className="ops-card" data-active={refund.status === "PENDING"}>
      <header className="ops-card-heading"><h2>{refund.orderCode}<small>Khoản hoàn #{refund.id}</small></h2><OrderStatusBadge status={refund.status} label={badgeLabels[refund.status] ?? refund.status} /></header>
      <div className="ops-card-facts"><div><strong>{refund.customerName}</strong><p>{refund.customerEmail}</p><p>{dateTime(refund.createdAt)}</p></div><div className="ops-card-money"><small>Số tiền cần hoàn</small><strong>{money(refund.amount)}</strong></div></div>
      <div className="ops-reason"><strong>NỘI DUNG HOÀN TIỀN</strong><p>{refund.reason}</p></div>
      {refund.status === "PENDING" && <p className="order-guidance">{refund.bankAccount
        ? <>Tài khoản nhận hoàn: <strong>{refund.bankAccount.bankName} · {refund.bankAccount.accountNumber} · {refund.bankAccount.accountHolder}</strong></>
        : "Chờ khách cung cấp tài khoản nhận hoàn."}</p>}
      <Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(refund.orderCode)}`}>Xem đơn hàng gốc →</Link>
      {refund.reference && <p>Chứng từ hoàn tiền: <strong>{refund.reference}</strong></p>}
      {refund.status === "PENDING" && <details className="order-disclosure ops-processing" open={Boolean(refund.bankAccount)}><summary>Xác nhận khoản tiền đã hoàn</summary><RefundReceipt refund={refund} refresh={refresh} onNotify={notify} showBankDetails={!refund.bankAccount} /></details>}
    </article>)}
    {query.data && <QueuePagination page={page} totalPages={query.data.totalPages} busy={query.isFetching} onChange={setPage} />}
  </section>;
}

const tabs = {
  orders: { label: "Đơn hàng", hint: "Duyệt & giao hàng", Icon: PackageCheck },
  cancel: { label: "Yêu cầu hủy", hint: "Duyệt hủy đơn", Icon: XCircle },
  exchange: { label: "Đổi hàng", hint: "Đổi size / màu", Icon: RotateCcw },
  return: { label: "Trả hàng", hint: "Nhận & kiểm tra hàng", Icon: Undo2 },
  refunds: { label: "Hoàn tiền", hint: "Đối soát khoản hoàn", Icon: Wallet },
};
export default function AfterSalesAdminPage() {
  const [params, setParams] = useSearchParams();
  const value = params.get("tab") ?? "orders";
  const tab = Object.hasOwn(tabs, value) ? value : "orders";
  const countsQuery = useQuery({ queryKey: ["after-sales", "pending-counts"], queryFn: () => afterSalesApi.pendingCounts(), refetchInterval: 3000, refetchIntervalInBackground: true });
  const counts = countsQuery.data;
  const tabCount: Record<keyof typeof tabs, number> = {
    orders: (counts?.orders ?? 0) + (counts?.paymentClaims ?? 0),
    cancel: counts?.cancel ?? 0,
    exchange: counts?.exchange ?? 0,
    return: counts?.returns ?? 0,
    refunds: counts?.refunds ?? 0,
  };
  return <section className="ops-page">
    <nav className="ops-tabs" aria-label="Nhóm xử lý đơn và yêu cầu khách hàng">
      {(Object.entries(tabs) as [keyof typeof tabs, typeof tabs[keyof typeof tabs]][]).map(([key, { label, hint, Icon }]) => {
        const count = tabCount[key];
        return <button type="button" key={key} aria-pressed={tab === key} onClick={() => setParams({ tab: key })}>
          <Icon size={21} aria-hidden="true" />
          <span><strong>{label}</strong><small>{hint}</small></span>
          {count > 0 && <span className="ops-tab-badge" aria-label={`${count} mục chờ xử lý`}>{count > 99 ? "99+" : count}</span>}
        </button>;
      })}
    </nav>
    {tab === "orders" && <OrderWorkspace key={params.toString()} admin initialStatus="" statusCounts={counts?.statusCounts?.orders} claimCount={counts?.paymentClaims ?? 0} />}
    {tab === "cancel" && <RequestQueue key="cancel" type="CANCEL" statusCounts={counts?.statusCounts?.cancel} />}
    {tab === "exchange" && <ExchangesAdminPage statusCounts={counts?.statusCounts?.exchange} />}
    {tab === "return" && <RequestQueue key="return" type="RETURN" statusCounts={counts?.statusCounts?.return} />}
    {tab === "refunds" && <RefundQueue statusCounts={counts?.statusCounts?.refunds} />}
  </section>;
}
