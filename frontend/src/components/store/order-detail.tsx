import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { ProductMedia } from "@/components/store/product-media";
import { OrderPayment } from "@/components/store/order-payment";
import { useAuth } from "@/components/store/auth-provider";
import { OrderExchanges } from "@/components/store/order-exchanges";
import { OrderAfterSales } from "@/components/store/order-after-sales";
import { apiResourceUrl } from "@/services/http";
import { money, dateTime, send, statusNames, paymentNames, type OrderView, type OrderItem, type ReorderPreview } from "@/services/order-api";

function QuantityEditor({ item, version, orderId, changed }: { item: OrderItem; version: number; orderId: string; changed: () => void }) {
  const [quantity, setQuantity] = useState(item.quantity);
  const mutation = useMutation({
    mutationFn: () => send("/admin/orders/" + orderId + "/items/" + item.id, { quantity, version }, "PATCH"),
    onSuccess: changed
  });
  return <form onSubmit={e => { e.preventDefault(); mutation.mutate(); }} className="flex flex-wrap items-center gap-2">
    <label className="field">Số lượng {item.sku}<input aria-label={"Số lượng " + item.sku} type="number" min={1} max={999}
      value={quantity} onChange={e => setQuantity(Number(e.target.value))} className="w-24" /></label>
    <Button type="submit" size="sm" disabled={mutation.isPending || quantity === item.quantity || !Number.isInteger(quantity) || quantity < 1}>Lưu số lượng</Button>
    {mutation.error && <p role="alert">{mutation.error.message}</p>}
  </form>;
}

export function OrderDetail({ view, admin = false, standalone = false }: { view: OrderView; admin?: boolean; standalone?: boolean }) {
  const { user } = useAuth();
  const Heading = standalone ? "h2" : "h3";
  const { order, payment, allowedActions } = view;
  const client = useQueryClient();
  const [reason, setReason] = useState("");
  const [preview, setPreview] = useState<ReorderPreview>();
  const [reordered, setReordered] = useState(false);
  const changed = () => { void client.invalidateQueries({ queryKey: ["orders"] }); void client.invalidateQueries({ queryKey: ["payment", order.id] }); void client.invalidateQueries({ queryKey: ["refunds"] }); };
  const action = useMutation({
    mutationFn: ({ path, body }: { path: string; body: unknown }) => send(path, body),
    onSuccess: changed,
    onError: changed
  });
  const previewMutation = useMutation({
    mutationFn: () => send<ReorderPreview>("/me/orders/" + order.id + "/reorder-preview", {}),
    onSuccess: value => { setPreview(value); setReordered(false); }
  });
  const reorder = useMutation({
    mutationFn: () => send("/me/orders/" + order.id + "/reorder", { previewToken: preview?.previewToken, cartVersion: preview?.cartVersion }),
    onSuccess: () => { setPreview(undefined); setReordered(true); void client.invalidateQueries({ queryKey: ["cart"] }); }
  });
  const path = (admin ? "/admin/orders/" : "/me/orders/") + order.id;
  return <section className="order-detail grid gap-5 border-t border-[var(--rule)] pt-5" aria-label={"Chi tiết " + order.orderCode}>
    <div className="grid gap-3">
      {order.items.map(item => <div key={item.id} className="flex flex-wrap items-center gap-4 border-b border-[var(--rule)] pb-3">
        <div className="size-20 shrink-0">
          <ProductMedia alt={item.productName} index={(item.imageSpriteIndex ?? 0) as 0 | 1 | 2 | 3}
            src={item.imageMediaKind === "FILE" && item.imageStorageKey ? apiResourceUrl("/media/" + encodeURIComponent(item.imageStorageKey)) : undefined} />
        </div>
        <div className="order-item-copy"><strong>{item.productName}</strong><p>{item.sku} · {item.colorName} · Size {item.sizeLabel}</p>
          <p>{item.quantity} × {money(item.unitPrice)} = {money(item.lineTotal)}</p>
          {admin && allowedActions.includes("EDIT_ITEMS") && <QuantityEditor key={order.version + ":" + item.id}
            item={item} orderId={order.id} version={order.version} changed={changed} />}
        </div>
      </div>)}
    </div>
    <div className="grid gap-5 md:grid-cols-2">
      <div><Heading className="font-bold">Người nhận</Heading><p>{order.recipientName} · {order.recipientPhone}</p><p>{order.recipientEmail}</p>
        <p>{order.shippingAddress}</p>{order.customerNote && <p>Ghi chú: {order.customerNote}</p>}</div>
      <dl><div className="flex justify-between"><dt>Tiền hàng</dt><dd>{money(order.subtotal)}</dd></div>
        <div className="flex justify-between"><dt>Giảm giá {order.couponCode}</dt><dd>{money(order.discountAmount)}</dd></div>
        <div className="flex justify-between"><dt>Vận chuyển</dt><dd>{money(order.shippingFee)}</dd></div>
        <div className="flex justify-between font-bold"><dt>Tổng cộng</dt><dd>{money(order.totalAmount)}</dd></div></dl>
    </div>
    <p>Đặt lúc {dateTime(order.orderedAt)} · {order.paymentMethod === "COD" ? "Thanh toán khi nhận hàng" : "Chuyển khoản QR"}
      · {payment ? paymentNames[payment.status] ?? payment.status : "Chưa có thông tin thanh toán"}</p>
    {order.paymentMethod === "BANK_QR" && payment && <p>Mã tham chiếu: {payment.reference}. Số tiền: {money(payment.amount)}.
      {payment.due_at && <> Hạn thanh toán: {dateTime(payment.due_at)}.</>} Theo dõi hướng dẫn từ bộ phận thanh toán; đơn chỉ được xác nhận sau khi đối soát.</p>}
    {view.history.length > 0 && <details><summary>Lịch sử đơn hàng</summary><ol>{view.history.map((event, i) =>
      <li key={i}>{dateTime(event.occurred_at)} · {statusNames[event.to_status]} · {event.reason}</li>)}</ol></details>}
    <OrderPayment orderId={order.id} admin={admin && user?.role === "ADMIN"} cancelled={order.status === "CANCELLED"} />
    {!admin && user?.role === "CUSTOMER" && <OrderExchanges order={order} />}
    {!admin && user?.role === "CUSTOMER" && <OrderAfterSales order={order} />}
    {admin && allowedActions.includes("CANCEL") && <form onSubmit={e => {
      e.preventDefault(); action.mutate({ path: path + "/cancel", body: { reason, version: order.version } });
    }} className="order-action-form">
      <label className="field flex-1">Lý do hủy<input required maxLength={1000} value={reason} onChange={e => setReason(e.target.value)} /></label>
      <Button type="submit" variant="danger" disabled={action.isPending || !reason.trim()}>Hủy đơn hàng</Button>
    </form>}
    {admin && <div className="flex flex-wrap gap-3">{allowedActions.filter(a => a in statusNames).map(status =>
      <Button key={status} disabled={action.isPending} onClick={() => action.mutate({
        path: path + "/transitions", body: { status, version: order.version, reason: "" }
      })}>{statusNames[status as keyof typeof statusNames]}</Button>)}</div>}
    {!admin && allowedActions.includes("REORDER") && <Button variant="outline" disabled={previewMutation.isPending}
      onClick={() => previewMutation.mutate()}>Xem giá và tồn để mua lại</Button>}
    {preview && <section aria-label="Xác nhận mua lại"><Heading className="font-bold">Giá và khả dụng hiện tại</Heading>
      <ul>{preview.lines.map(line => <li key={line.variantId}>{line.name} × {line.quantity}: {line.available ? money(line.unitPrice!) : line.reason}</li>)}</ul>
      <Button disabled={reorder.isPending || preview.lines.some(line => !line.available)} onClick={() => reorder.mutate()}>Xác nhận thêm vào giỏ</Button>
    </section>}
    {reordered && <p role="status">Đã thêm vào giỏ hàng. <Link to="/thanh-toan?source=reorder">Tiến hành thanh toán</Link></p>}
    {[action.error, previewMutation.error, reorder.error].filter(Boolean).map((error, i) => <p role="alert" key={i}>{error!.message}</p>)}
  </section>;
}
