import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { Link } from "react-router-dom";
import { ArrowRight, Info, RefreshCw, RotateCcw } from "lucide-react";
import { OrderStatusBadge, ProcessingTimeline, QueuePagination, QueueStatusFilter } from "@/components/store/order-presentation";
import { exchangesApi, exchangeStatuses, type Exchange } from "@/services/exchanges";
import { dateTime } from "@/services/order-api";

function ProcessExchange({ exchange, done }: { exchange: Exchange; done: () => void }) {
  const confirm = useConfirmation();
  const [open, setOpen] = useState(false);
  const [note, setNote] = useState(""), [received, setReceived] = useState(false), [restock, setRestock] = useState(false);
  const mutation = useMutation({ mutationFn: (status: string) => exchangesApi.process(exchange, status, note.trim(), restock, received), onSuccess: done });
  const canAct = (exchange.status === "REQUESTED" || exchange.status === "APPROVED");
  return <article className="ops-card" data-active={canAct}>
    <header className="ops-card-heading"><h2>{exchange.orderCode}<small>Yêu cầu đổi hàng #{exchange.id}</small></h2><OrderStatusBadge status={exchange.status} label={exchangeStatuses[exchange.status]} /></header>
    <div className="ops-card-meta"><strong>{exchange.customerName}</strong><span>{exchange.customerEmail}</span><time>{dateTime(exchange.createdAt)}</time></div>
    <div><strong>{exchange.productName} × {exchange.quantity}</strong><div className="ops-exchange-variants"><span>Đã mua: {exchange.originalColor} · Size {exchange.originalSize}</span><ArrowRight size={17} aria-hidden="true" /><span>Muốn đổi: {exchange.replacementColor} · Size {exchange.replacementSize}</span></div></div>
    <div className="ops-reason"><strong>LÝ DO VÀ TÌNH TRẠNG HÀNG</strong><p>{exchange.reason}</p></div>
    {exchange.status === "COMPLETED" && <p>{exchange.restockReturned ? "Đã nhập lại hàng trả vào kho bán." : "Hàng trả không nhập lại kho bán."}</p>}
    <div className="ops-card-actions"><span>{exchange.status === "REQUESTED" ? "Cần duyệt hoặc từ chối yêu cầu" : exchange.status === "APPROVED" ? "Chờ nhận hàng và giao sản phẩm thay thế" : "Yêu cầu đã kết thúc"}</span><Button variant={canAct ? "primary" : "outline"} aria-expanded={open} onClick={() => setOpen(!open)}>{open ? "Thu gọn" : canAct ? "Mở xử lý đổi hàng" : "Xem lịch sử"}<ArrowRight size={15} aria-hidden="true" /></Button></div>
    {open && <div className="ops-processing"><Link className="order-export-link" to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(exchange.orderCode)}`}>Xem đơn hàng gốc →</Link>
    {exchange.staffNote && <div className="order-guidance">Ghi chú gần nhất: {exchange.staffNote}</div>}
    {canAct && <div className="grid gap-3">
      <label className="field">Ghi chú xử lý (bắt buộc)<textarea rows={3} maxLength={1000} value={note} disabled={mutation.isPending} onChange={e => setNote(e.target.value)} placeholder="Ghi hướng dẫn gửi hàng, kết quả kiểm tra hoặc lý do từ chối." /></label>
      {exchange.status === "APPROVED" && <><label className="flex gap-2 items-center"><input type="checkbox" checked={received} disabled={mutation.isPending} onChange={e => { setReceived(e.target.checked); if (!e.target.checked) setRestock(false); }} /> Đã nhận và kiểm tra hàng khách gửi trả</label>
        <label className="flex gap-2 items-center"><input type="checkbox" checked={restock} disabled={mutation.isPending || !received} onChange={e => setRestock(e.target.checked)} /> Hàng trả còn bán được, nhập lại tồn kho</label>
        <p>Hoàn tất sẽ trừ hàng thay thế và chỉ nhập lại hàng trả khi xác nhận ở trên. Đơn và thanh toán ban đầu giữ nguyên.</p></>}
      {!note.trim() && <small>Nhập ghi chú để mở các nút duyệt / từ chối bên dưới.</small>}
      <div className="order-action-buttons">
        {exchange.status === "REQUESTED" && <Button disabled={mutation.isPending || !note.trim()} onClick={() => mutation.mutate("APPROVED")}>Duyệt yêu cầu đổi hàng</Button>}
        {exchange.status === "APPROVED" && <Button disabled={mutation.isPending || !note.trim() || !received} onClick={async () => { if (await confirm({ title: "Hoàn tất đổi hàng?", description: `Xác nhận đã kiểm tra hàng trả và giao hàng thay thế cho đơn ${exchange.orderCode}. Tồn kho sẽ được cập nhật theo lựa chọn nhập lại hàng trả.`, confirmLabel: "Hoàn tất đổi hàng", variant: "primary" })) mutation.mutate("COMPLETED"); }}>Hoàn tất đổi hàng</Button>}
        <Button variant="danger" disabled={mutation.isPending || !note.trim()} onClick={() => mutation.mutate("REJECTED")}>Từ chối</Button>
      </div>
    </div>}
    {mutation.error && <p role="alert">{mutation.error.message} <Button variant="outline" onClick={done}>Tải lại yêu cầu</Button></p>}
    <details className="order-disclosure" open={!canAct}><summary>Lịch sử xử lý · {exchange.history.length} cập nhật</summary><ProcessingTimeline events={exchange.history.map(event => ({ status: event.status, label: exchangeStatuses[event.status], time: event.occurredAt, note: event.note, actor: event.actorName }))} /></details>
    </div>}
  </article>;
}

export default function ExchangesAdminPage() {
  const client = useQueryClient();
  const [status, setStatus] = useState("REQUESTED"), [page, setPage] = useState(0);
  const query = useQuery({ queryKey: ["exchanges", "admin", status, page], queryFn: () => exchangesApi.list(true, undefined, status, page), refetchInterval: 30000 });
  const refresh = () => { void client.invalidateQueries({ queryKey: ["exchanges"] }); void client.invalidateQueries({ queryKey: ["catalog"] }); void client.invalidateQueries({ queryKey: ["cart"] }); };
  return <section className="ops-page">
    <div className="ops-intro"><Info size={20} aria-hidden="true" /><div><h2>Duyệt và tiếp nhận đổi hàng</h2><p>Duyệt yêu cầu → Nhận và kiểm tra hàng → Giao size / màu thay thế. Duyệt chưa giữ tồn kho; chỉ hoàn tất khi đã kiểm tra hàng.</p></div></div>
    <QueueStatusFilter value={status} onChange={value => { setStatus(value); setPage(0); }} labels={exchangeStatuses} />
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> yêu cầu đổi hàng</> : "Đang tải yêu cầu đổi hàng…"}</span><Button variant="ghost" size="sm" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button></div>
    {query.error && <p role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data?.items.length === 0 && <div className="order-empty"><RotateCcw size={30} aria-hidden="true" /><strong>Không có yêu cầu đổi hàng ở trạng thái này</strong><p>Chọn trạng thái khác để xem các yêu cầu đã xử lý.</p></div>}
    {query.data?.items.map(exchange => <ProcessExchange key={exchange.id + ":" + exchange.version} exchange={exchange} done={refresh} />)}
    {query.data && <QueuePagination page={page} totalPages={query.data.totalPages} busy={query.isFetching} onChange={setPage} />}
  </section>;
}
