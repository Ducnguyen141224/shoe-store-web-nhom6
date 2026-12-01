import { useCallback, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowRight, ClipboardCheck, Info, PackageCheck, RefreshCw, RotateCcw, Undo2, Wallet, XCircle } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { useAuth } from "@/components/store/auth-provider";
import { RefundReceipt } from "@/components/store/order-payment";
import { OrderWorkspace } from "@/components/store/order-workspace";
import { OrderStatusBadge, ProcessingTimeline, QueuePagination, QueueStatusFilter } from "@/components/store/order-presentation";
import { afterSalesApi, afterSalesStatusLabel, cancelRequestStatuses, refundFilterStatuses, returnRequestStatuses, type AfterSalesRequest, type RequestType } from "@/services/after-sales";
import { apiRequest } from "@/services/http";
import type { RefundSummary } from "@/services/refunds";
import { dateTime, money } from "@/services/order-api";
import ExchangesAdminPage from "@/pages/admin/ExchangesAdminPage";

type NotifyFn = (msg: string, type: "success" | "error") => void;

const CANCEL_PRESETS = [
  "Đã duyệt hủy đơn theo yêu cầu của khách hàng.",
  "Đơn hàng đã bàn giao đơn vị vận chuyển nên không thể hủy trực tiếp."
];
const RETURN_APPROVE_CHIPS = [
  "Đã duyệt yêu cầu trả hàng, mời khách gửi sản phẩm về cửa hàng để kiểm tra.",
  "Đã kiểm tra hàng nguyên vẹn và hoàn tất tiếp nhận trả hàng."
];
const RETURN_REJECT_CHIPS = [
  "Sản phẩm đã qua sử dụng / mất tem hộp nên không đủ điều kiện trả.",
  "Đã quá thời hạn hỗ trợ trả hàng 14 ngày."
];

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
  const { user } = useAuth();
  const [open, setOpen] = useState(false);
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
  const active = request.status === "REQUESTED" || request.status === "APPROVED";
  const inlineRefund = (request.type === "RETURN" || request.type === "CANCEL") && request.refundId && request.refundStatus === "PENDING";
  const nextStep = request.status === "REQUESTED"
    ? (request.type === "CANCEL" ? "Cần duyệt hủy hoặc từ chối" : "Duyệt chờ gửi hàng hoặc hoàn tất ngay tại quầy")
    : request.status === "APPROVED" ? "Chờ nhận và kiểm tra hàng khách trả"
    : inlineRefund ? "Chờ hoàn tiền cho khách" : "Yêu cầu đã kết thúc";
  const presets = request.type === "CANCEL"
    ? CANCEL_PRESETS
    : request.status === "REQUESTED" ? [...RETURN_APPROVE_CHIPS, ...RETURN_REJECT_CHIPS] : RETURN_REJECT_CHIPS;
  return <article className="ops-card" data-active={active || !!inlineRefund}>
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
    {request.type === "RETURN" && request.returnTrackingCode && <p className="order-guidance">Khách đã gửi hàng trả qua <strong>{request.returnCarrier}</strong> · Mã vận đơn: <strong>{request.returnTrackingCode}</strong></p>}
    {request.type === "CANCEL" && Number(request.refundAmount) > 0 && <p>Tiền hoàn {request.refundId ? "đã lập" : "dự kiến"}: <strong>{money(request.refundAmount)}</strong></p>}
    {request.refundId && <OrderStatusBadge status={request.refundStatus ?? "PENDING"} label={request.refundStatus === "COMPLETED" ? "Đã hoàn tiền" : request.refundStatus === "FAILED" ? "Hoàn tiền thất bại" : "Chờ quản lý hoàn tiền"} />}
    {inlineRefund && user?.role === "ADMIN" && <div className="ops-processing">
      <p className="order-guidance">Xác nhận hoàn tiền ngay tại đây sau khi đã chuyển trả {money(request.refundAmount)} cho khách (không cần chuyển sang tab Hoàn tiền):</p>
      <InlineRefundReceipt request={request} refresh={refresh} notify={notify} />
    </div>}
    <div className="ops-card-actions"><span>{nextStep}</span><Button variant={active ? "primary" : "outline"} aria-expanded={open} onClick={() => setOpen(!open)}>{open ? "Thu gọn" : active ? "Mở xử lý yêu cầu" : "Xem lịch sử"}<ArrowRight size={15} aria-hidden="true" /></Button></div>
    {open && <div className="ops-processing">
      <Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(request.orderCode)}`}>Xem đơn hàng gốc →</Link>
      {request.staffNote && <div className="order-guidance">Ghi chú gần nhất: {request.staffNote}</div>}
      {active && <>
        <div className="order-reason-chips" aria-label="Gợi ý ghi chú xử lý">{presets.map(text => <button type="button" key={text} onClick={() => setNote(text)}>{text}</button>)}</div>
        <label className="field">Ghi chú cho khách <span>(tùy chọn khi Duyệt/Hoàn tất, bắt buộc khi Từ chối)</span><textarea rows={2} maxLength={1000} value={note} disabled={busy} onChange={e => setNote(e.target.value)} placeholder="Để trống nếu dùng thông báo mặc định, hoặc nhập lý do khi từ chối…" /></label>
        {request.type === "RETURN" && request.status === "REQUESTED" && <label><input type="checkbox" checked={restock} disabled={busy} onChange={e => setRestock(e.target.checked)} /> Nhập lại hàng trả vào tồn kho (nếu hoàn tất ngay tại quầy)</label>}
        {request.type === "RETURN" && request.status === "APPROVED" && <>
          <label><input type="checkbox" checked={received} disabled={busy} onChange={e => { setReceived(e.target.checked); if (e.target.checked) setRestock(true); }} /> Đã nhận và kiểm tra hàng khách gửi trả</label>
          <label><input type="checkbox" checked={restock} disabled={busy || !received} onChange={e => setRestock(e.target.checked)} /> Hàng còn bán được, nhập lại tồn kho</label>
          <p className="order-guidance">Hoàn tất tiếp nhận sẽ tạo khoản chờ hoàn tiền. Quản trị viên có thể xác nhận hoàn tiền ngay trên thẻ này.</p>
        </>}
        <div className="order-action-buttons">
          {request.status === "REQUESTED" && request.type === "CANCEL" && <Button disabled={busy} onClick={() => setConfirmMode("approve-cancel")}>{busy ? "Đang xử lý…" : "Duyệt hủy đơn"}</Button>}
          {request.status === "REQUESTED" && request.type === "RETURN" && <>
            <Button disabled={busy} onClick={() => process.mutate("APPROVED")}>Duyệt chờ gửi hàng</Button>
            <Button variant="outline" disabled={busy} onClick={() => setConfirmMode("quick-return")}>Hoàn tất nhận hàng ngay</Button>
          </>}
          {request.status === "APPROVED" && <Button disabled={busy || !received} onClick={() => setConfirmMode("complete-return")}>Hoàn tất nhận hàng trả</Button>}
          <Button variant="danger" disabled={busy || !note.trim()} title={!note.trim() ? "Nhập hoặc chọn lý do từ chối ở trên" : undefined} onClick={() => process.mutate("REJECTED")}>Từ chối yêu cầu</Button>
        </div>
        {!note.trim() && <small>Mẹo: Bấm Duyệt / Hoàn tất không cần gõ ghi chú; chỉ cần nhập hoặc chọn gợi ý khi Từ chối.</small>}
      </>}
      {(process.error || quickComplete.error) && <p role="alert">{(process.error || quickComplete.error)?.message} <Button variant="outline" onClick={refresh}>Tải lại yêu cầu</Button></p>}
      <details className="order-disclosure" open={!active}><summary>Lịch sử xử lý · {request.history.length} cập nhật</summary><ProcessingTimeline events={request.history.map(event => ({ status: event.status, label: afterSalesStatusLabel(request.type, event.status), time: event.occurredAt, note: event.note, actor: event.actorName }))} /></details>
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
  const query = useQuery({ queryKey: ["after-sales", "queue", type, orderId ?? "", status, page], queryFn: () => afterSalesApi.list(true, orderId, type, status, page), refetchInterval: 30000 });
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
  const { user } = useAuth();
  const client = useQueryClient();
  const [status, setStatus] = useState("PENDING"), [page, setPage] = useState(0);
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify: NotifyFn = useCallback((message, typeNotice) => setNotice({ id: ++noticeId.current, message, type: typeNotice }), []);
  const query = useQuery({ queryKey: ["after-sales", "refunds", status, page], queryFn: () => afterSalesApi.refunds(status, page), refetchInterval: 30000 });
  const refresh = () => { for (const key of ["after-sales", "orders", "payment", "refunds"]) void client.invalidateQueries({ queryKey: [key] }); };
  const badgeLabels: Record<string, string> = { ...refundFilterStatuses, FAILED: "Thất bại" };
  return <section className="ops-page">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <div className="ops-intro"><Wallet size={20} aria-hidden="true" /><div><h2>Đối soát và xác nhận hoàn tiền</h2><p>Chỉ quản lý xác nhận sau khi đã chuyển tiền thực tế. Nhân viên được theo dõi tiến độ tại đây.</p></div></div>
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
        : refund.bankAccountProvided
          ? "Đã có tài khoản nhận hoàn (chỉ Quản trị viên xem chi tiết để chuyển tiền)."
          : "Chờ khách cung cấp tài khoản nhận hoàn."}</p>}
      <Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(refund.orderCode)}`}>Xem đơn hàng gốc →</Link>
      {refund.reference && <p>Chứng từ hoàn tiền: <strong>{refund.reference}</strong></p>}
      {refund.status === "PENDING" && (user?.role === "ADMIN" ? <details className="order-disclosure ops-processing" open={Boolean(refund.bankAccount)}><summary>Xác nhận khoản tiền đã hoàn</summary><RefundReceipt refund={refund} refresh={refresh} onNotify={notify} showBankDetails={!refund.bankAccount} /></details> : <p className="order-guidance">Đang chờ quản lý xác nhận hoàn tiền.</p>)}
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
  const countsQuery = useQuery({ queryKey: ["after-sales", "pending-counts"], queryFn: () => afterSalesApi.pendingCounts(), refetchInterval: 15000 });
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
