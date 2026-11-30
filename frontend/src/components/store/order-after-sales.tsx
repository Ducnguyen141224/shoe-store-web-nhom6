import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { afterSalesApi, requestStatuses, type RequestType } from "@/services/after-sales";
import { money, type OrderDetail } from "@/services/order-api";
import { OrderStatusBadge, ProcessingTimeline } from "@/components/store/order-presentation";

export function OrderAfterSales({ order }: { order: OrderDetail }) {
  const confirm = useConfirmation();
  const client = useQueryClient();
  const [type, setType] = useState<RequestType | null>(null), [itemId, setItemId] = useState(""), [quantity, setQuantity] = useState(1);
  const [reason, setReason] = useState(""), [key, setKey] = useState(""), [message, setMessage] = useState(""), [page, setPage] = useState(0);
  const options = useQuery({ queryKey: ["after-sales", "options", order.id, order.version], queryFn: () => afterSalesApi.options(order.id), refetchInterval: 30000 });
  const history = useQuery({ queryKey: ["after-sales", "mine", order.id, page], queryFn: () => afterSalesApi.list(false, order.id, "", "", page), refetchInterval: 30000 });
  const refresh = async () => {
    await Promise.all(["after-sales", "exchange-options", "orders", "payment", "refunds", "catalog"].map(queryKey => client.invalidateQueries({ queryKey: [queryKey] })));
  };
  const save = useMutation({ mutationFn: () => afterSalesApi.create({ requestKey: key, type: type!, orderId: order.id, reason: reason.trim(), ...(type === "RETURN" ? { orderItemId: itemId, quantity } : {}) }),
    onSuccess: async result => {
      setType(null); setReason("");
      setMessage(result.type === "CANCEL" && result.status === "COMPLETED"
        ? "Đã hủy đơn hàng." + (result.refundId ? " Khoản tiền đã thanh toán đang chờ cửa hàng hoàn lại. Vui lòng cung cấp tài khoản nhận hoàn trong mục Thanh toán và hoàn tiền của đơn này." : "")
        : "Đã gửi yêu cầu. Cửa hàng sẽ xem xét và phản hồi tại đây.");
      await refresh();
    }, onError: refresh });
  const withdraw = useMutation({ mutationFn: afterSalesApi.withdraw, onSuccess: refresh, onError: refresh });
  const line = options.data?.lines.find(item => item.id === itemId);
  const cancelImmediately = options.data?.cancellationEligible && !options.data.cancellationRequiresApproval;
  const start = (next: RequestType) => { save.reset(); setMessage(""); setType(next); setReason(""); setItemId(""); setQuantity(1); setKey(crypto.randomUUID()); };
  return <section className="order-detail-section grid gap-4" aria-label="Yêu cầu hủy và trả hàng">
    <h3 className="font-bold text-xl">Hủy đơn / Trả hàng và hoàn tiền</h3>
    {options.isPending && <p role="status">Đang kiểm tra điều kiện gửi yêu cầu…</p>}
    {options.error && <p role="alert">{options.error.message} <Button variant="outline" onClick={() => void options.refetch()}>Thử lại</Button></p>}
    <div className="flex flex-wrap gap-3">
      {options.data?.cancellationEligible && <Button variant="outline" disabled={save.isPending} onClick={() => start("CANCEL")}>{cancelImmediately ? "Hủy đơn hàng" : "Gửi yêu cầu hủy"}</Button>}
      {options.data?.returnEligible && <Button variant="outline" disabled={save.isPending} onClick={() => start("RETURN")}>Trả sản phẩm / Hoàn tiền</Button>}
    </div>
    {options.data && !options.data.cancellationEligible && ["PENDING_CONFIRMATION", "CONFIRMED"].includes(order.status) && <p>{options.data.cancellationMessage}</p>}
    {type && <form className="grid gap-3 border border-[var(--rule)] rounded-xl p-4" onSubmit={e => { e.preventDefault(); save.mutate(); }}>
      <h4 className="font-bold">{type === "CANCEL" ? cancelImmediately ? "Hủy toàn bộ đơn hàng" : "Gửi yêu cầu hủy toàn bộ đơn" : "Chọn sản phẩm cần trả"}</h4>
      <p>{type === "CANCEL" ? options.data?.cancellationMessage : options.data?.returnMessage}</p>
      <fieldset className="grid gap-3" disabled={save.isPending}>
        {type === "RETURN" && <><label className="field">Sản phẩm<select required value={itemId} onChange={e => { setItemId(e.target.value); setQuantity(1); }}>
          <option value="">Chọn sản phẩm trong đơn</option>{options.data?.lines.filter(item => item.remainingQuantity > 0).map(item => <option key={item.id} value={item.id}>{item.productName} · {item.color} · Size {item.size} · Còn được trả {item.remainingQuantity}</option>)}</select></label>
          <label className="field">Số lượng trả<input required type="number" min={1} max={line?.remainingQuantity ?? 1} value={quantity} onChange={e => setQuantity(Number(e.target.value))} /></label></>}
        <label className="field">{type === "CANCEL" ? "Lý do hủy đơn" : "Lý do và tình trạng sản phẩm"}<textarea required maxLength={1000} rows={3} value={reason} onChange={e => setReason(e.target.value)} /></label>
        <div className="flex flex-wrap gap-3"><Button type="submit" disabled={!reason.trim() || type === "CANCEL" && !options.data?.cancellationEligible || type === "RETURN" && (!line || !Number.isInteger(quantity) || quantity < 1 || quantity > line.remainingQuantity)}>{type === "CANCEL" && cancelImmediately ? "Xác nhận hủy đơn" : "Gửi yêu cầu"}</Button><Button variant="outline" onClick={() => setType(null)}>Đóng</Button></div>
      </fieldset>
      {save.error && <p role="alert">{save.error.message}</p>}
    </form>}
    {message && <p className="order-guidance" role="status">{message}</p>}
    {history.isPending && <p role="status">Đang tải lịch sử yêu cầu…</p>}
    {(history.error || withdraw.error) && <p role="alert">{(history.error || withdraw.error)?.message} <Button variant="outline" onClick={() => void refresh()}>Tải lại</Button></p>}
    {history.data?.items.length === 0 && <p>Chưa có yêu cầu hủy hoặc trả hàng.</p>}
    {history.data?.items.map(request => <article key={request.id} className="border border-[var(--rule)] rounded-xl p-4 grid gap-2">
      <div className="ops-card-heading"><strong>#{request.id} · {request.type === "CANCEL" ? "Hủy đơn" : "Trả hàng"}</strong><OrderStatusBadge status={request.status} label={requestStatuses[request.status]} /></div>
      {request.type === "RETURN" && <p>{request.productName} · {request.color} / Size {request.size} × {request.quantity}</p>}
      <p>Lý do: {request.reason}</p>{request.staffNote && <p>Ghi chú xử lý: {request.staffNote}</p>}
      {Number(request.refundAmount) > 0 && <p>Khoản hoàn: {money(request.refundAmount)} · {request.refundStatus === "COMPLETED" ? "Đã xác nhận hoàn tiền" : request.refundId ? "Chờ cửa hàng hoàn tiền" : "Dự kiến, chờ duyệt và kiểm tra"}</p>}
      {request.refundId && request.refundStatus === "PENDING" && <a className="order-export-link" href={`#order-payment-${order.id}`}>Xem hoặc cung cấp tài khoản nhận hoàn →</a>}
      <details className="order-disclosure"><summary>Lịch sử xử lý · {request.history.length} cập nhật</summary><ProcessingTimeline events={request.history.map(event => ({ status: event.status, label: requestStatuses[event.status], time: event.occurredAt, note: event.note }))} /></details>
      {request.status === "REQUESTED" && <Button variant="outline" disabled={withdraw.isPending} onClick={async () => { if (await confirm({ title: "Rút yêu cầu đang chờ duyệt?", description: `Yêu cầu #${request.id} của đơn ${order.orderCode} sẽ được rút lại. Cửa hàng sẽ không tiếp tục xét duyệt yêu cầu này.`, confirmLabel: "Rút yêu cầu" })) withdraw.mutate(request); }}>Rút yêu cầu</Button>}
    </article>)}
    {!!history.data && history.data.totalPages > 1 && <nav className="store-pagination" aria-label="Phân trang yêu cầu hủy và trả hàng"><Button disabled={page === 0} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={page + 1 >= history.data.totalPages} onClick={() => setPage(page + 1)}>Sau</Button></nav>}
  </section>;
}
