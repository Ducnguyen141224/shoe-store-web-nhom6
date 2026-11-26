import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { exchangesApi, exchangeStatuses, type Exchange } from "@/services/exchanges";
import { dateTime } from "@/services/order-api";

function ProcessExchange({ exchange, done }: { exchange: Exchange; done: () => void }) {
  const [note, setNote] = useState(""), [received, setReceived] = useState(false), [restock, setRestock] = useState(false);
  const mutation = useMutation({ mutationFn: (status: string) => exchangesApi.process(exchange, status, note.trim(), restock, received), onSuccess: done });
  const canAct = (exchange.status === "REQUESTED" || exchange.status === "APPROVED");
  return <article className="admin-section p-5 grid gap-3">
    <header><h2 className="font-bold">Yêu cầu #{exchange.id} · {exchangeStatuses[exchange.status]}</h2><p>{exchange.orderCode} · {exchange.customerName} · {exchange.customerEmail}</p><p>{dateTime(exchange.createdAt)}</p></header>
    <p><strong>{exchange.productName} × {exchange.quantity}</strong></p><p>{exchange.originalColor} / Size {exchange.originalSize} → {exchange.replacementColor} / Size {exchange.replacementSize}</p>
    <p>Lý do và tình trạng hàng: {exchange.reason}</p>{exchange.staffNote && <p>Ghi chú gần nhất: {exchange.staffNote}</p>}
    <details><summary>Lịch sử xử lý</summary>{exchange.history.map((event, i) => <p key={i}>{dateTime(event.occurredAt)} · {event.actorName} · {exchangeStatuses[event.status]} · {event.note}</p>)}</details>
    {exchange.status === "COMPLETED" && <p>{exchange.restockReturned ? "Đã nhập lại hàng trả vào kho bán." : "Hàng trả không nhập lại kho bán."}</p>}
    {canAct && <div className="grid gap-3">
      <label className="field">Ghi chú xử lý (bắt buộc)<textarea rows={3} maxLength={1000} value={note} disabled={mutation.isPending} onChange={e => setNote(e.target.value)} placeholder="Ghi hướng dẫn gửi hàng, kết quả kiểm tra hoặc lý do từ chối." /></label>
      {exchange.status === "APPROVED" && <><label className="flex gap-2 items-center"><input type="checkbox" checked={received} disabled={mutation.isPending} onChange={e => setReceived(e.target.checked)} /> Đã nhận và kiểm tra hàng khách gửi trả</label>
        <label className="flex gap-2 items-center"><input type="checkbox" checked={restock} disabled={mutation.isPending || !received} onChange={e => setRestock(e.target.checked)} /> Hàng trả còn bán được, nhập lại tồn kho</label>
        <p>Hoàn tất sẽ trừ hàng thay thế và chỉ nhập lại hàng trả khi xác nhận ở trên. Đơn và thanh toán ban đầu giữ nguyên.</p></>}
      <div className="flex flex-wrap gap-3">
        {exchange.status === "REQUESTED" && <Button disabled={mutation.isPending || !note.trim()} onClick={() => mutation.mutate("APPROVED")}>Duyệt yêu cầu</Button>}
        {exchange.status === "APPROVED" && <Button disabled={mutation.isPending || !note.trim() || !received} onClick={() => { if (window.confirm("Xác nhận đã kiểm tra hàng trả và giao hàng thay thế? Tồn kho sẽ được cập nhật.")) mutation.mutate("COMPLETED"); }}>Hoàn tất đổi hàng</Button>}
        <Button variant="danger" disabled={mutation.isPending || !note.trim()} onClick={() => mutation.mutate("REJECTED")}>Từ chối</Button>
      </div>
    </div>}
    {mutation.error && <p role="alert">{mutation.error.message} <Button variant="outline" onClick={done}>Tải lại yêu cầu</Button></p>}
  </article>;
}

export default function ExchangesAdminPage() {
  const client = useQueryClient();
  const [status, setStatus] = useState(""), [page, setPage] = useState(0);
  const query = useQuery({ queryKey: ["exchanges", "admin", status, page], queryFn: () => exchangesApi.list(true, undefined, status, page) });
  const refresh = () => { void client.invalidateQueries({ queryKey: ["exchanges"] }); void client.invalidateQueries({ queryKey: ["catalog"] }); void client.invalidateQueries({ queryKey: ["cart"] }); };
  return <section className="admin-management-page grid gap-5">
    <div className="admin-section p-5"><p>Khách yêu cầu đổi size/màu cùng sản phẩm từ đơn đã hoàn thành và thanh toán. Duyệt chưa giữ tồn kho; chỉ hoàn tất sau khi nhận và kiểm tra hàng trả.</p></div>
    <label className="field">Trạng thái<select value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}><option value="">Tất cả</option>{Object.entries(exchangeStatuses).map(([key, label]) => <option key={key} value={key}>{label}</option>)}</select></label>
    {query.isPending && <p role="status">Đang tải yêu cầu đổi hàng…</p>}
    {query.error && <p role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data && <p>{query.data.totalElements} yêu cầu</p>}
    {query.data?.items.length === 0 && <p>Chưa có yêu cầu phù hợp.</p>}
    {query.data?.items.map(exchange => <ProcessExchange key={exchange.id + ":" + exchange.version} exchange={exchange} done={refresh} />)}
    <nav className="store-pagination" aria-label="Phân trang đổi hàng"><Button disabled={page === 0 || query.isFetching} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={!query.data || page + 1 >= query.data.totalPages || query.isFetching} onClick={() => setPage(page + 1)}>Sau</Button></nav>
  </section>;
}
