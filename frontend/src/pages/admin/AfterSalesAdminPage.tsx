import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowRight, ClipboardCheck, Info, PackageCheck, RefreshCw, RotateCcw, Undo2, Wallet, XCircle } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { useAuth } from "@/components/store/auth-provider";
import { RefundReceipt } from "@/components/store/order-payment";
import { RefundBankDetails } from "@/components/store/refund-bank-account";
import { OrderWorkspace } from "@/components/store/order-workspace";
import { OrderStatusBadge, ProcessingTimeline, QueuePagination, QueueStatusFilter } from "@/components/store/order-presentation";
import { afterSalesApi, requestStatuses, type AfterSalesRequest, type RequestType } from "@/services/after-sales";
import { dateTime, money } from "@/services/order-api";
import ExchangesAdminPage from "@/pages/admin/ExchangesAdminPage";

function RequestCard({ request, refresh }: { request: AfterSalesRequest; refresh: () => void }) {
  const confirm = useConfirmation();
  const [open, setOpen] = useState(false), [note, setNote] = useState(""), [received, setReceived] = useState(false), [restock, setRestock] = useState(false);
  const process = useMutation({ mutationFn: (status: string) => afterSalesApi.process(request, status, note.trim(), received, restock), onSuccess: refresh });
  const active = request.status === "REQUESTED" || request.status === "APPROVED";
  const nextStep = request.status === "REQUESTED" ? "Cần duyệt hoặc từ chối yêu cầu" : request.status === "APPROVED" ? "Chờ nhận và kiểm tra hàng khách trả" : "Yêu cầu đã kết thúc";
  return <article className="ops-card" data-active={active}>
    <header className="ops-card-heading"><h2>{request.orderCode}<small>{request.type === "CANCEL" ? "Yêu cầu hủy" : "Yêu cầu trả hàng"} #{request.id}</small></h2><OrderStatusBadge status={request.status} label={requestStatuses[request.status]} /></header>
    <div className="ops-card-meta"><strong>{request.customerName}</strong><span>{request.customerEmail}</span><time>{dateTime(request.createdAt)}</time></div>
    {request.type === "RETURN" && <div className="ops-card-facts"><div><strong>{request.productName} × {request.quantity}</strong><p>{request.color} · Size {request.size}</p></div><div className="ops-card-money"><small>{request.refundId ? "Khoản hoàn đã lập" : "Tiền hoàn dự kiến"}</small><strong>{money(request.refundAmount)}</strong></div></div>}
    <div className="ops-reason"><strong>LÝ DO KHÁCH GỬI</strong><p>{request.reason}</p></div>
    {request.type === "CANCEL" && Number(request.refundAmount) > 0 && <p>Tiền hoàn {request.refundId ? "đã lập" : "dự kiến"}: <strong>{money(request.refundAmount)}</strong></p>}
    {request.refundId && <OrderStatusBadge status={request.refundStatus ?? "PENDING"} label={request.refundStatus === "COMPLETED" ? "Đã hoàn tiền" : request.refundStatus === "FAILED" ? "Hoàn tiền thất bại" : "Chờ quản lý hoàn tiền"} />}
    <div className="ops-card-actions"><span>{nextStep}</span><Button variant={active ? "primary" : "outline"} aria-expanded={open} onClick={() => setOpen(!open)}>{open ? "Thu gọn" : active ? "Mở xử lý yêu cầu" : "Xem lịch sử"}<ArrowRight size={15} aria-hidden="true" /></Button></div>
    {open && <div className="ops-processing">
      <Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(request.orderCode)}`}>Xem đơn hàng gốc →</Link>
      {request.staffNote && <div className="order-guidance">Ghi chú gần nhất: {request.staffNote}</div>}
      {active && <>
        <label className="field">Ghi chú xử lý <span>(bắt buộc)</span><textarea rows={3} maxLength={1000} value={note} disabled={process.isPending} onChange={e => setNote(e.target.value)} placeholder="Ghi lý do quyết định hoặc hướng dẫn tiếp theo cho khách…" /></label>
        {request.type === "RETURN" && request.status === "APPROVED" && <>
          <label><input type="checkbox" checked={received} disabled={process.isPending} onChange={e => { setReceived(e.target.checked); if (!e.target.checked) setRestock(false); }} /> Đã nhận và kiểm tra hàng khách gửi trả</label>
          <label><input type="checkbox" checked={restock} disabled={process.isPending || !received} onChange={e => setRestock(e.target.checked)} /> Hàng còn bán được, nhập lại tồn kho</label>
          <p className="order-guidance">Hoàn tất tiếp nhận sẽ tạo khoản chờ hoàn tiền. Quản lý xác nhận sau khi đã chuyển tiền thực tế.</p>
        </>}
        {!note.trim() && <small>Nhập ghi chú để mở các nút duyệt / từ chối bên dưới.</small>}
        <div className="order-action-buttons">
          {request.status === "REQUESTED" && <Button disabled={process.isPending || !note.trim()} onClick={async () => { if (request.type !== "CANCEL" || await confirm({ title: "Duyệt hủy đơn " + request.orderCode + "?", description: "Đơn hàng sẽ được hủy, hoàn lại tồn kho và lập khoản chờ hoàn tiền nếu cửa hàng đã thu tiền.", confirmLabel: "Duyệt hủy đơn" })) process.mutate("APPROVED"); }}>{process.isPending ? "Đang xử lý…" : request.type === "CANCEL" ? "Duyệt hủy đơn" : "Duyệt yêu cầu trả hàng"}</Button>}
          {request.status === "APPROVED" && <Button disabled={process.isPending || !received || !note.trim()} onClick={async () => { if (await confirm({ title: "Hoàn tất nhận hàng trả?", description: `Xác nhận đã nhận và kiểm tra hàng trả của đơn ${request.orderCode}. Hệ thống sẽ lập khoản chờ hoàn tiền; quản lý xác nhận hoàn tiền sau khi chuyển khoản thực tế.`, confirmLabel: "Hoàn tất nhận hàng", variant: "primary" })) process.mutate("COMPLETED"); }}>Hoàn tất nhận hàng trả</Button>}
          <Button variant="danger" disabled={process.isPending || !note.trim()} onClick={() => process.mutate("REJECTED")}>Từ chối yêu cầu</Button>
        </div>
      </>}
      {process.error && <p role="alert">{process.error.message} <Button variant="outline" onClick={refresh}>Tải lại yêu cầu</Button></p>}
      <details className="order-disclosure" open={!active}><summary>Lịch sử xử lý · {request.history.length} cập nhật</summary><ProcessingTimeline events={request.history.map(event => ({ status: event.status, label: requestStatuses[event.status], time: event.occurredAt, note: event.note, actor: event.actorName }))} /></details>
    </div>}
  </article>;
}

function RequestQueue({ type }: { type: RequestType }) {
  const client = useQueryClient();
  const [status, setStatus] = useState("REQUESTED"), [page, setPage] = useState(0);
  const query = useQuery({ queryKey: ["after-sales", "queue", type, status, page], queryFn: () => afterSalesApi.list(true, undefined, type, status, page), refetchInterval: 30000 });
  const refresh = () => { for (const key of ["after-sales", "orders", "payment", "refunds", "catalog", "exchanges", "exchange-options"]) void client.invalidateQueries({ queryKey: [key] }); };
  const labels = Object.fromEntries(Object.entries(requestStatuses).filter(([key]) => type === "RETURN" || key !== "APPROVED"));
  return <section className="ops-page">
    <div className="ops-intro"><Info size={20} aria-hidden="true" /><div><h2>{type === "CANCEL" ? "Duyệt yêu cầu hủy đơn" : "Tiếp nhận và xử lý hàng trả"}</h2><p>{type === "CANCEL" ? "Đơn đã xác nhận cần cửa hàng duyệt hủy. Đơn chưa xác nhận được khách tự hủy và lưu trong mục Đã xử lý." : "Duyệt yêu cầu → Nhận và kiểm tra hàng → Hoàn tất tiếp nhận → Chuyển quản lý hoàn tiền."}</p></div></div>
    <QueueStatusFilter value={status} onChange={value => { setStatus(value); setPage(0); }} labels={labels} />
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> yêu cầu {status ? `· ${labels[status]}` : ""}</> : "Đang tải yêu cầu…"}</span><Button variant="ghost" size="sm" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button></div>
    {query.error && <p className="order-feedback" role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data?.items.length === 0 && <div className="order-empty"><ClipboardCheck size={30} aria-hidden="true" /><strong>Không có yêu cầu ở trạng thái này</strong><p>Chọn trạng thái khác để xem các yêu cầu đã xử lý.</p></div>}
    {query.data?.items.map(request => <RequestCard key={`${request.id}:${request.version}`} request={request} refresh={refresh} />)}
    {query.data && <QueuePagination page={page} totalPages={query.data.totalPages} busy={query.isFetching} onChange={setPage} />}
  </section>;
}

function RefundQueue() {
  const { user } = useAuth();
  const client = useQueryClient();
  const [status, setStatus] = useState("PENDING"), [page, setPage] = useState(0);
  const query = useQuery({ queryKey: ["after-sales", "refunds", status, page], queryFn: () => afterSalesApi.refunds(status, page), refetchInterval: 30000 });
  const refresh = () => { for (const key of ["after-sales", "orders", "payment", "refunds"]) void client.invalidateQueries({ queryKey: [key] }); };
  const labels = { PENDING: "Chờ hoàn tiền", COMPLETED: "Đã hoàn tiền", FAILED: "Thất bại" };
  return <section className="ops-page">
    <div className="ops-intro"><Wallet size={20} aria-hidden="true" /><div><h2>Đối soát và xác nhận hoàn tiền</h2><p>Chỉ quản lý xác nhận sau khi đã chuyển tiền thực tế. Nhân viên được theo dõi tiến độ tại đây.</p></div></div>
    <QueueStatusFilter value={status} onChange={value => { setStatus(value); setPage(0); }} labels={labels} />
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> khoản hoàn</> : "Đang tải khoản hoàn…"}</span><Button variant="ghost" size="sm" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button></div>
    {query.error && <p className="order-feedback" role="alert">{query.error.message} <Button onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data?.items.length === 0 && <div className="order-empty"><Wallet size={30} aria-hidden="true" /><strong>Không có khoản hoàn phù hợp</strong></div>}
    {query.data?.items.map(refund => <article key={refund.id} className="ops-card" data-active={refund.status === "PENDING"}>
      <header className="ops-card-heading"><h2>{refund.orderCode}<small>Khoản hoàn #{refund.id}</small></h2><OrderStatusBadge status={refund.status} label={labels[refund.status]} /></header>
      <div className="ops-card-facts"><div><strong>{refund.customerName}</strong><p>{refund.customerEmail}</p><p>{dateTime(refund.createdAt)}</p></div><div className="ops-card-money"><small>Số tiền cần hoàn</small><strong>{money(refund.amount)}</strong></div></div>
      <div className="ops-reason"><strong>NỘI DUNG HOÀN TIỀN</strong><p>{refund.reason}</p></div>
      <RefundBankDetails refund={refund} />
      <Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(refund.orderCode)}`}>Xem đơn hàng gốc →</Link>
      {refund.reference && <p>Chứng từ hoàn tiền: <strong>{refund.reference}</strong></p>}
      {refund.status === "PENDING" && (user?.role === "ADMIN" ? <details className="order-disclosure ops-processing"><summary>Xác nhận khoản tiền đã hoàn</summary><RefundReceipt refund={refund} refresh={refresh} showBankDetails={false} /></details> : <p className="order-guidance">Đang chờ quản lý xác nhận hoàn tiền.</p>)}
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
  return <section className="ops-page">
    <nav className="ops-tabs" aria-label="Nhóm xử lý đơn và yêu cầu khách hàng">{Object.entries(tabs).map(([key, { label, hint, Icon }]) => <button type="button" key={key} aria-pressed={tab === key} onClick={() => setParams({ tab: key })}><Icon size={21} aria-hidden="true" /><span><strong>{label}</strong><small>{hint}</small></span></button>)}</nav>
    {tab === "orders" && <OrderWorkspace key={params.toString()} admin initialStatus="PENDING_CONFIRMATION" />}
    {tab === "cancel" && <RequestQueue key="cancel" type="CANCEL" />}
    {tab === "exchange" && <ExchangesAdminPage />}
    {tab === "return" && <RequestQueue key="return" type="RETURN" />}
    {tab === "refunds" && <RefundQueue />}
  </section>;
}
