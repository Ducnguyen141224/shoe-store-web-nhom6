import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/components/store/auth-provider";
import { RefundReceipt } from "@/components/store/order-payment";
import { OrderWorkspace } from "@/components/store/order-workspace";
import { afterSalesApi, requestStatuses, type AfterSalesRequest, type RequestType } from "@/services/after-sales";
import { dateTime, money } from "@/services/order-api";
import ExchangesAdminPage from "@/pages/admin/ExchangesAdminPage";

function RequestCard({ request, refresh }: { request: AfterSalesRequest; refresh: () => void }) {
  const [note, setNote] = useState(""), [received, setReceived] = useState(false), [restock, setRestock] = useState(false);
  const process = useMutation({ mutationFn: (status: string) => afterSalesApi.process(request, status, note.trim(), received, restock), onSuccess: refresh });
  const active = request.status === "REQUESTED" || request.status === "APPROVED";
  return <article className="admin-section p-5 grid gap-3">
    <header><h2 className="font-bold">#{request.id} · {request.orderCode} · {requestStatuses[request.status]}</h2><p>{request.customerName} · {request.customerEmail} · {dateTime(request.createdAt)}</p></header>
    {request.type === "RETURN" && <p><strong>{request.productName} × {request.quantity}</strong> · {request.color} / Size {request.size}</p>}
    <p>Khách gửi: {request.reason}</p>{request.staffNote && <p>Ghi chú xử lý: {request.staffNote}</p>}
    <p>Tiền hoàn {request.refundId ? "đã lập" : "dự kiến"}: <strong>{money(request.refundAmount)}</strong>{request.refundId && <> · {request.refundStatus === "COMPLETED" ? "Đã hoàn tiền" : "Chờ hoàn tiền"}</>}</p>
    <Link className="underline" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(request.orderCode)}`}>Xem đơn hàng</Link>
    <details><summary>Lịch sử xử lý</summary>{request.history.map((event, i) => <p key={i}>{dateTime(event.occurredAt)} · {event.actorName} · {requestStatuses[event.status]} · {event.note}</p>)}</details>
    {active && <div className="grid gap-3">
      <label className="field">Ghi chú xử lý (bắt buộc)<textarea rows={3} maxLength={1000} value={note} disabled={process.isPending} onChange={e => setNote(e.target.value)} /></label>
      {request.type === "RETURN" && request.status === "APPROVED" && <>
        <label className="flex items-center gap-2"><input type="checkbox" checked={received} disabled={process.isPending} onChange={e => { setReceived(e.target.checked); if (!e.target.checked) setRestock(false); }} /> Đã nhận và kiểm tra hàng khách gửi trả</label>
        <label className="flex items-center gap-2"><input type="checkbox" checked={restock} disabled={process.isPending || !received} onChange={e => setRestock(e.target.checked)} /> Hàng còn bán được, nhập lại tồn kho</label>
        <p>Hoàn tất tiếp nhận sẽ tạo khoản chờ hoàn tiền. Quản lý xác nhận tại mục Hoàn tiền sau khi chuyển tiền thực tế.</p>
      </>}
      <div className="flex flex-wrap gap-3">
        {request.status === "REQUESTED" && <Button disabled={process.isPending || !note.trim()} onClick={() => { if (request.type !== "CANCEL" || window.confirm("Duyệt hủy sẽ hủy đơn, hoàn tồn kho và lập khoản hoàn tiền nếu đã thu. Tiếp tục?")) process.mutate("APPROVED"); }}>{request.type === "CANCEL" ? "Duyệt hủy đơn" : "Duyệt nhận hàng trả"}</Button>}
        {request.status === "APPROVED" && <Button disabled={process.isPending || !received || !note.trim()} onClick={() => { if (window.confirm("Xác nhận đã kiểm tra hàng trả và lập khoản hoàn tiền?")) process.mutate("COMPLETED"); }}>Hoàn tất tiếp nhận hàng</Button>}
        <Button variant="danger" disabled={process.isPending || !note.trim()} onClick={() => process.mutate("REJECTED")}>Từ chối yêu cầu</Button>
      </div>
    </div>}
    {process.error && <p role="alert">{process.error.message} <Button variant="outline" onClick={refresh}>Tải lại yêu cầu</Button></p>}
  </article>;
}

function RequestQueue({ type }: { type: RequestType }) {
  const client = useQueryClient();
  const [status, setStatus] = useState("REQUESTED"), [page, setPage] = useState(0);
  const query = useQuery({ queryKey: ["after-sales", "queue", type, status, page], queryFn: () => afterSalesApi.list(true, undefined, type, status, page), refetchInterval: 30000 });
  const refresh = () => { for (const key of ["after-sales", "orders", "payment", "refunds", "catalog", "exchanges", "exchange-options"]) void client.invalidateQueries({ queryKey: [key] }); };
  return <section className="grid gap-4">
    <p>{type === "CANCEL" ? "Khách gửi yêu cầu trước khi giao hàng. Duyệt sẽ hủy đơn; từ chối giữ nguyên đơn. Xử lý yêu cầu trước khi chuyển trạng thái đơn." : "Trả từng sản phẩm và số lượng đã mua. Tiền hoàn phân bổ theo giá thực trả sau giảm giá; không hoàn phí vận chuyển."}</p>
    <label className="field">Trạng thái<select value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}><option value="">Tất cả</option>{Object.entries(requestStatuses).filter(([key]) => type === "RETURN" || key !== "APPROVED").map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></label>
    {query.isPending && <p role="status">Đang tải yêu cầu…</p>}
    {query.error && <p role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data && <p>{query.data.totalElements} yêu cầu phù hợp</p>}
    {query.data?.items.length === 0 && <p>Chưa có yêu cầu phù hợp.</p>}
    {query.data?.items.map(request => <RequestCard key={`${request.id}:${request.version}`} request={request} refresh={refresh} />)}
    <nav className="store-pagination" aria-label="Phân trang xử lý yêu cầu"><Button disabled={page === 0 || query.isFetching} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={!query.data || page + 1 >= query.data.totalPages || query.isFetching} onClick={() => setPage(page + 1)}>Sau</Button></nav>
  </section>;
}

function RefundQueue() {
  const { user } = useAuth();
  const client = useQueryClient();
  const [status, setStatus] = useState("PENDING"), [page, setPage] = useState(0);
  const query = useQuery({ queryKey: ["after-sales", "refunds", status, page], queryFn: () => afterSalesApi.refunds(status, page), refetchInterval: 30000 });
  const refresh = () => { for (const key of ["after-sales", "orders", "payment", "refunds"]) void client.invalidateQueries({ queryKey: [key] }); };
  return <section className="grid gap-4">
    <p>Khoản hoàn phát sinh từ đơn hủy đã thanh toán hoặc hàng trả đã được nhận. Chỉ quản lý xác nhận sau khi đã chuyển tiền cho khách.</p>
    <label className="field">Trạng thái<select value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}><option value="">Tất cả</option><option value="PENDING">Chờ hoàn</option><option value="COMPLETED">Đã hoàn</option><option value="FAILED">Thất bại</option></select></label>
    {query.isPending && <p role="status">Đang tải khoản hoàn…</p>}
    {query.error && <p role="alert">{query.error.message} <Button onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data?.items.length === 0 && <p>Chưa có khoản hoàn phù hợp.</p>}
    {query.data?.items.map(refund => <article key={refund.id} className="admin-section p-5 grid gap-3">
      <h2 className="font-bold">{refund.orderCode} · {money(refund.amount)} · {refund.status === "PENDING" ? "Chờ hoàn" : refund.status === "COMPLETED" ? "Đã hoàn" : "Thất bại"}</h2>
      <p>{refund.customerName} · {refund.customerEmail}</p><p>{refund.reason} · {dateTime(refund.createdAt)}</p>
      <Link className="underline" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(refund.orderCode)}`}>Xem chi tiết đơn</Link>
      {refund.reference && <p>Chứng từ hoàn tiền: {refund.reference}</p>}
      {refund.status === "PENDING" && (user?.role === "ADMIN" ? <RefundReceipt refund={refund} refresh={refresh} /> : <p>Đang chờ quản lý xác nhận hoàn tiền.</p>)}
    </article>)}
    <nav className="store-pagination" aria-label="Phân trang hoàn tiền"><Button disabled={page === 0 || query.isFetching} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={!query.data || page + 1 >= query.data.totalPages || query.isFetching} onClick={() => setPage(page + 1)}>Sau</Button></nav>
  </section>;
}

const tabs = { orders: "Đơn cần duyệt", cancel: "Yêu cầu hủy", exchange: "Đổi hàng", return: "Trả hàng", refunds: "Hoàn tiền" };
export default function AfterSalesAdminPage() {
  const [params, setParams] = useSearchParams();
  const value = params.get("tab") ?? "orders";
  const tab = value in tabs ? value : "orders";
  return <section className="admin-management-page grid gap-5">
    <nav className="flex flex-wrap gap-2" aria-label="Nhóm xử lý đơn và yêu cầu khách hàng">{Object.entries(tabs).map(([key, label]) => <Button key={key} aria-pressed={tab === key} variant={tab === key ? "primary" : "outline"} onClick={() => setParams({ tab: key })}>{label}</Button>)}</nav>
    {tab === "orders" && <OrderWorkspace key={params.toString()} admin initialStatus="PENDING_CONFIRMATION" />}
    {tab === "cancel" && <RequestQueue key="cancel" type="CANCEL" />}
    {tab === "exchange" && <ExchangesAdminPage />}
    {tab === "return" && <RequestQueue key="return" type="RETURN" />}
    {tab === "refunds" && <RefundQueue />}
  </section>;
}
