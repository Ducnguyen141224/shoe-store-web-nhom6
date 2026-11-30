import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { exchangesApi, exchangeStatuses } from "@/services/exchanges";
import { type OrderDetail, type OrderItem } from "@/services/order-api";
import { OrderStatusBadge, ProcessingTimeline } from "@/components/store/order-presentation";

function ExchangeForm({ item, done }: { item: OrderItem; done: () => void }) {
  const query = useQuery({ queryKey: ["exchange-options", item.id], queryFn: () => exchangesApi.options(item.id), staleTime: 0 });
  const [variantId, setVariantId] = useState(""), [quantity, setQuantity] = useState(1), [reason, setReason] = useState("");
  const [requestKey] = useState(() => crypto.randomUUID());
  const replacement = query.data?.variants.find(v => v.id === variantId);
  const max = Math.min(query.data?.remainingQuantity ?? 0, replacement?.stock ?? 0);
  const save = useMutation({ mutationFn: () => exchangesApi.create({ requestKey, orderItemId: item.id, replacementVariantId: variantId, quantity, reason: reason.trim() }), onSuccess: done });
  return <form className="grid gap-3 border border-[var(--rule)] rounded-xl p-4" onSubmit={e => { e.preventDefault(); save.mutate(); }}>
    <h4 className="font-bold">Đổi {item.productName} · {item.colorName} · Size {item.sizeLabel}</h4>
    {query.isPending && <p role="status">Đang kiểm tra khả năng đổi và tồn kho…</p>}
    {query.error && <p role="alert">{query.error.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
    {query.data && <p>{query.data.message}</p>}
    {query.data?.eligible && <><label className="field">Size/màu muốn đổi<select required value={variantId} disabled={save.isPending} onChange={e => { setVariantId(e.target.value); setQuantity(1); }}>
      <option value="">Chọn size/màu khác</option>{query.data.variants.map(v => <option key={v.id} value={v.id}>{v.color} · Size {v.size} · Còn {v.stock}</option>)}</select></label>
      <label className="field">Số lượng đổi (còn được đổi {query.data.remainingQuantity})<input required type="number" min={1} max={max || 1} disabled={save.isPending || !replacement} value={quantity} onChange={e => setQuantity(Number(e.target.value))} /></label>
      <label className="field">Lý do và tình trạng sản phẩm<textarea required maxLength={1000} rows={3} disabled={save.isPending} value={reason} onChange={e => setReason(e.target.value)} placeholder="Ví dụ: size hơi chật, sản phẩm chưa sử dụng." /></label>
      <p className="text-sm">Gửi yêu cầu chưa giữ hàng thay thế. Cửa hàng sẽ duyệt và hướng dẫn gửi hàng; tồn kho được kiểm tra lại khi hoàn tất.</p>
      <Button type="submit" disabled={save.isPending || !replacement || !reason.trim() || !Number.isInteger(quantity) || quantity < 1 || quantity > max}>{save.isPending ? "Đang gửi…" : "Gửi yêu cầu đổi hàng"}</Button></>}
    {save.error && <p role="alert">{save.error.message}</p>}
    <Button variant="outline" disabled={save.isPending} onClick={done}>Đóng</Button>
  </form>;
}

export function OrderExchanges({ order }: { order: OrderDetail }) {
  const confirm = useConfirmation();
  const client = useQueryClient();
  const [item, setItem] = useState<OrderItem | null>(null), [page, setPage] = useState(0);
  const query = useQuery({ queryKey: ["exchanges", "mine", order.id, page], queryFn: () => exchangesApi.list(false, order.id, "", page) });
  const refresh = async () => { await client.invalidateQueries({ queryKey: ["exchanges"] }); await client.invalidateQueries({ queryKey: ["exchange-options"] }); };
  const cancel = useMutation({ mutationFn: exchangesApi.cancel, onSuccess: refresh, onError: refresh });
  if (order.status !== "COMPLETED" && query.data?.items.length === 0) return null;
  return <section className="order-detail-section grid gap-3" aria-label="Đổi hàng">
    <h3 className="font-bold text-xl">Yêu cầu đổi hàng</h3>
    {order.status === "COMPLETED" && <><p>Đổi size hoặc màu của cùng sản phẩm đã mua. Chọn dòng hàng cần đổi:</p><div className="flex flex-wrap gap-2">{order.items.map(line => <Button key={line.id} variant="outline" onClick={() => setItem(line)}>{line.productName} · Size {line.sizeLabel}</Button>)}</div></>}
    {item && <ExchangeForm key={item.id} item={item} done={() => { setItem(null); void refresh(); }} />}
    {query.isPending && <p role="status">Đang tải lịch sử đổi hàng…</p>}
    {(query.error || cancel.error) && <p role="alert">{(query.error || cancel.error)?.message}</p>}
    {query.isError && <Button variant="outline" onClick={() => void query.refetch()}>Tải lại yêu cầu</Button>}
    {query.data?.items.length === 0 && <p>Chưa có yêu cầu đổi hàng.</p>}
    {query.data?.items.map(exchange => <article key={exchange.id} className="border border-[var(--rule)] rounded-xl p-4 grid gap-2">
      <div className="ops-card-heading"><strong>Yêu cầu đổi hàng #{exchange.id}</strong><OrderStatusBadge status={exchange.status} label={exchangeStatuses[exchange.status]} /></div><p>{exchange.productName} × {exchange.quantity}: {exchange.originalColor} / {exchange.originalSize} → {exchange.replacementColor} / {exchange.replacementSize}</p>
      <p>Lý do: {exchange.reason}</p>{exchange.staffNote && <p>Cửa hàng: {exchange.staffNote}</p>}
      <details className="order-disclosure"><summary>Lịch sử xử lý · {exchange.history.length} cập nhật</summary><ProcessingTimeline events={exchange.history.map(event => ({ status: event.status, label: exchangeStatuses[event.status], time: event.occurredAt, note: event.note }))} /></details>
      {exchange.status === "REQUESTED" && <Button variant="outline" disabled={cancel.isPending} onClick={async () => { if (await confirm({ title: "Hủy yêu cầu đổi hàng?", description: `Yêu cầu đổi hàng #${exchange.id} của đơn ${order.orderCode} sẽ được rút lại. Đơn hàng gốc giữ nguyên.`, confirmLabel: "Hủy yêu cầu đổi" })) cancel.mutate(exchange); }}>Hủy yêu cầu</Button>}
    </article>)}
    {!!query.data && query.data.totalPages > 1 && <nav className="store-pagination" aria-label="Phân trang yêu cầu đổi hàng"><Button disabled={page === 0} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={page + 1 >= query.data.totalPages} onClick={() => setPage(page + 1)}>Sau</Button></nav>}
  </section>;
}
