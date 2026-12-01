import { useCallback, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { exchangesApi, exchangeStatuses, type Exchange } from "@/services/exchanges";
import { dateTime, type OrderDetail, type OrderItem } from "@/services/order-api";
import { OrderStatusBadge, ProcessingTimeline, ReturnShipmentBox } from "@/components/store/order-presentation";

function ExchangeForm({ item, done, notify }: { item: OrderItem; done: () => void; notify: (msg: string, type: "success" | "error") => void }) {
  const query = useQuery({ queryKey: ["exchange-options", item.id], queryFn: () => exchangesApi.options(item.id), staleTime: 0 });
  const [variantId, setVariantId] = useState(""), [quantity, setQuantity] = useState(1), [reason, setReason] = useState("");
  const [requestKey] = useState(() => crypto.randomUUID());
  const replacement = query.data?.variants.find(v => v.id === variantId);
  const max = Math.min(query.data?.remainingQuantity ?? 0, replacement?.stock ?? 0);
  const save = useMutation({
    mutationFn: () => exchangesApi.create({ requestKey, orderItemId: item.id, replacementVariantId: variantId, quantity, reason: reason.trim() }),
    onSuccess: () => { notify("Đã gửi yêu cầu đổi hàng. Cửa hàng sẽ xem xét và giữ size cho bạn.", "success"); done(); },
    onError: error => notify(error.message, "error")
  });
  return <form className="grid gap-3 border border-[var(--rule)] rounded-xl p-4" onSubmit={e => { e.preventDefault(); save.mutate(); }}>
    <h4 className="font-bold">Đổi {item.productName} · {item.colorName} · Size {item.sizeLabel}</h4>
    {query.isPending && <p role="status">Đang kiểm tra khả năng đổi và tồn kho…</p>}
    {query.error && <p role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data && <p>{query.data.message}</p>}
    {query.data?.eligible && <><label className="field">Size/màu muốn đổi<select required value={variantId} disabled={save.isPending} onChange={e => { setVariantId(e.target.value); setQuantity(1); }}>
      <option value="">Chọn size/màu khác</option>{query.data.variants.map(v => <option key={v.id} value={v.id}>{v.color} · Size {v.size} · Còn {v.stock}</option>)}</select></label>
      <label className="field">Số lượng đổi (còn được đổi {query.data.remainingQuantity})<input required type="number" min={1} max={max || 1} disabled={save.isPending || !replacement} value={quantity} onChange={e => setQuantity(Number(e.target.value))} /></label>
      <label className="field">Lý do và tình trạng sản phẩm<textarea required maxLength={1000} rows={3} disabled={save.isPending} value={reason} onChange={e => setReason(e.target.value)} placeholder="Ví dụ: size hơi chật, sản phẩm chưa sử dụng." /></label>
      <p className="text-sm">Sau khi cửa hàng duyệt, size thay thế sẽ được giữ chỗ trong 7 ngày để bạn gửi hàng đổi về.</p>
      <Button type="submit" disabled={save.isPending || !replacement || !reason.trim() || !Number.isInteger(quantity) || quantity < 1 || quantity > max}>{save.isPending ? "Đang gửi…" : "Gửi yêu cầu đổi hàng"}</Button></>}
    {save.error && <p role="alert">{save.error.message}</p>}
    <Button variant="outline" disabled={save.isPending} onClick={done}>Đóng</Button>
  </form>;
}

export function OrderExchanges({ order }: { order: OrderDetail }) {
  const client = useQueryClient();
  const [item, setItem] = useState<OrderItem | null>(null), [page, setPage] = useState(0);
  const [cancelTarget, setCancelTarget] = useState<Exchange | null>(null);
  const [shipmentError, setShipmentError] = useState<string | null>(null);
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify = (message: string, type: "success" | "error") => setNotice({ id: ++noticeId.current, message, type });
  const query = useQuery({ queryKey: ["exchanges", "mine", order.id, page], queryFn: () => exchangesApi.list(false, order.id, "", page), refetchInterval: 30000 });
  const refresh = async () => {
    await Promise.all(["exchanges", "exchange-options", "after-sales", "catalog"].map(queryKey => client.invalidateQueries({ queryKey: [queryKey] })));
  };
  const shipment = useMutation({
    mutationFn: ({ id, carrier, trackingCode, version }: { id: string; carrier: string; trackingCode: string; version: number }) =>
      exchangesApi.submitShipment(id, carrier, trackingCode, version),
    onSuccess: () => { setShipmentError(null); notify("Đã cập nhật mã vận đơn gửi hàng đổi và gia hạn giữ size.", "success"); void refresh(); },
    onError: error => setShipmentError(error.message),
  });
  const cancel = useMutation({
    mutationFn: exchangesApi.cancel,
    onSuccess: () => { setCancelTarget(null); notify("Đã hủy yêu cầu đổi hàng.", "success"); void refresh(); },
    onError: error => { setCancelTarget(null); notify(error.message, "error"); void refresh(); }
  });
  if (order.status !== "COMPLETED" && query.data?.items.length === 0) return null;
  return <section className="order-detail-section grid gap-3" aria-label="Đổi hàng">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <ConfirmActionDialog
      open={!!cancelTarget}
      onOpenChange={open => { if (!open) setCancelTarget(null); }}
      busy={cancel.isPending}
      eyebrow="HỦY YÊU CẦU ĐỔI HÀNG"
      title="Bạn muốn hủy yêu cầu đổi hàng này?"
      description="Yêu cầu đổi size/màu sẽ được đóng và số lượng sản phẩm được trả về hạn mức có thể yêu cầu lại."
      details={cancelTarget ? [
        { label: "Sản phẩm", value: `${cancelTarget.productName} × ${cancelTarget.quantity}` },
        { label: "Đổi sang", value: `${cancelTarget.replacementColor} · Size ${cancelTarget.replacementSize}` }
      ] : undefined}
      variant="danger"
      confirmLabel="Xác nhận hủy yêu cầu"
      onConfirm={() => { if (cancelTarget) cancel.mutate(cancelTarget); }}
    />
    <h3 className="font-bold text-xl">Yêu cầu đổi hàng</h3>
    {order.status === "COMPLETED" && <><p>Đổi size hoặc màu của cùng sản phẩm đã mua (trong vòng 14 ngày). Chọn dòng hàng cần đổi:</p><div className="flex flex-wrap gap-2">{order.items.map(line => <Button key={line.id} variant="outline" onClick={() => setItem(line)}>{line.productName} · Size {line.sizeLabel}</Button>)}</div></>}
    {item && <ExchangeForm key={item.id} item={item} notify={notify} done={() => { setItem(null); void refresh(); }} />}
    {query.isPending && <p role="status">Đang tải lịch sử đổi hàng…</p>}
    {(query.error || cancel.error) && <p role="alert">{(query.error || cancel.error)?.message}</p>}
    {query.isError && <Button variant="outline" onClick={() => void query.refetch()}>Tải lại yêu cầu</Button>}
    {query.data?.items.length === 0 && <p>Chưa có yêu cầu đổi hàng.</p>}
    {query.data?.items.map(exchange => <article key={exchange.id} className="border border-[var(--rule)] rounded-xl p-4 grid gap-2">
      <div className="ops-card-heading"><strong>Yêu cầu đổi hàng #{exchange.id}</strong><OrderStatusBadge status={exchange.status} label={exchangeStatuses[exchange.status]} /></div><p>{exchange.productName} × {exchange.quantity}: {exchange.originalColor} / {exchange.originalSize} → {exchange.replacementColor} / {exchange.replacementSize}</p>
      {exchange.status === "APPROVED" && exchange.reserveExpiresAt && <p className="order-guidance">Shop đang giữ size {exchange.replacementSize} cho bạn đến <strong>{dateTime(exchange.reserveExpiresAt)}</strong>. Vui lòng gửi hàng về trước hạn này.</p>}
      {exchange.status === "APPROVED" && <ReturnShipmentBox
        returnCarrier={exchange.returnCarrier}
        returnTrackingCode={exchange.returnTrackingCode}
        returnShippedAt={exchange.returnShippedAt}
        busy={shipment.isPending}
        error={shipmentError}
        onSubmitShipment={(carrier, trackingCode) => shipment.mutate({ id: exchange.id, carrier, trackingCode, version: exchange.version })}
      />}
      {exchange.status === "COMPLETED" && (exchange.outboundCarrier || exchange.outboundTrackingCode) && <p className="order-guidance">
        Đơn gửi size mới: <strong>{exchange.outboundCarrier || "Đơn vị vận chuyển"}</strong>{exchange.outboundTrackingCode ? <> · Mã vận đơn: <strong>{exchange.outboundTrackingCode}</strong></> : null}
      </p>}
      <p>Lý do: {exchange.reason}</p>{exchange.staffNote && <p>Cửa hàng: {exchange.staffNote}</p>}
      <details className="order-disclosure"><summary>Lịch sử xử lý · {exchange.history.length} cập nhật</summary><ProcessingTimeline events={exchange.history.map(event => ({ status: event.status, label: exchangeStatuses[event.status], time: event.occurredAt, note: event.note }))} /></details>
      {exchange.status === "REQUESTED" && <Button variant="outline" disabled={cancel.isPending} onClick={() => setCancelTarget(exchange)}>Hủy yêu cầu</Button>}
    </article>)}
    {!!query.data && query.data.totalPages > 1 && <nav className="store-pagination" aria-label="Phân trang yêu cầu đổi hàng"><Button disabled={page === 0} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={page + 1 >= query.data.totalPages} onClick={() => setPage(page + 1)}>Sau</Button></nav>}
  </section>;
}
