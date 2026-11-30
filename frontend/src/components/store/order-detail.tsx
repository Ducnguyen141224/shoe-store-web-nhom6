import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { ProductMedia } from "@/components/store/product-media";
import { OrderPayment } from "@/components/store/order-payment";
import { useAuth } from "@/components/store/auth-provider";
import { OrderExchanges } from "@/components/store/order-exchanges";
import { OrderAfterSales } from "@/components/store/order-after-sales";
import { OrderProgress, OrderStatusBadge, orderNextStep, ProcessingTimeline } from "@/components/store/order-presentation";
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

export function OrderDetail({ view, admin = false, standalone = false, refreshing = false }: { view: OrderView; admin?: boolean; standalone?: boolean; refreshing?: boolean }) {
  const confirm = useConfirmation();
  const { user } = useAuth();
  const Heading = standalone ? "h2" : "h3";
  const { order, payment, allowedActions } = view;
  const client = useQueryClient();
  const [reason, setReason] = useState("");
  const [preview, setPreview] = useState<ReorderPreview>();
  const [reordered, setReordered] = useState(false);
  const changed = async () => { await Promise.all([
    client.invalidateQueries({ queryKey: ["orders"] }),
    client.invalidateQueries({ queryKey: ["payment", order.id] }),
    client.invalidateQueries({ queryKey: ["refunds"] }),
  ]); };
  const action = useMutation({
    mutationFn: ({ path, body }: { path: string; body: unknown }) => send<OrderView>(path, body),
    onSuccess: async next => {
      if (admin) {
        await client.cancelQueries({ queryKey: ["orders", "detail", true, order.id], exact: true });
        client.setQueryData(["orders", "detail", true, order.id], next);
      }
      await changed();
    },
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
  const actionLabels: Record<string, string> = { CONFIRMED: "Duyệt và xác nhận đơn", SHIPPING: "Bắt đầu giao hàng", COMPLETED: "Xác nhận giao thành công" };
  return <section className="order-detail grid gap-5 border-t border-[var(--rule)] pt-5" aria-label={"Chi tiết " + order.orderCode}>
    <OrderProgress status={order.status} />
    {admin && <section className="order-action-panel" aria-label="Thao tác xử lý đơn">
      <h3>Bước xử lý tiếp theo</h3><p>{orderNextStep(view, true)}</p>
      <div className="order-action-buttons">{allowedActions.filter(value => value in actionLabels).map(status => <Button key={status} disabled={action.isPending || refreshing} onClick={() => action.mutate({ path: path + "/transitions", body: { status, version: order.version, reason: "" } })}>{action.isPending ? "Đang xử lý…" : actionLabels[status]}</Button>)}
        <a className="order-export-link" href={`#order-payment-${order.id}`}>Xem thanh toán / hoàn tiền</a></div>
      {allowedActions.includes("CANCEL") && <details className="order-disclosure"><summary>Hủy đơn hàng này</summary><form onSubmit={async e => {
        e.preventDefault(); if (await confirm({ title: "Hủy đơn hàng " + order.orderCode + "?", description: "Đơn hàng sẽ được hủy và hoàn lại tồn kho. Nếu đã thu tiền, hệ thống sẽ lập khoản chờ hoàn cho khách.", confirmLabel: "Hủy đơn hàng" })) action.mutate({ path: path + "/cancel", body: { reason, version: order.version } });
      }} className="order-action-form">
        <label className="field flex-1">Lý do hủy<input required maxLength={1000} value={reason} onChange={e => setReason(e.target.value)} /></label>
        <Button type="submit" variant="danger" disabled={action.isPending || refreshing || !reason.trim()}>Xác nhận hủy đơn</Button>
      </form></details>}
      {action.error && <p role="alert">{action.error.message}</p>}
      {action.isSuccess && <p role="status">Đã cập nhật đơn {order.orderCode}. Trạng thái hiện tại: {statusNames[order.status]}.</p>}
    </section>}
    <div className="order-detail-section grid gap-3">
      <Heading>Sản phẩm trong đơn</Heading>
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
    <div className="order-detail-columns">
      <div className="order-detail-section"><Heading className="font-bold">Thông tin nhận hàng</Heading><strong>{order.recipientName}</strong><p>{order.recipientPhone}</p><p>{order.recipientEmail}</p>
        <p>{order.shippingAddress}</p>{order.customerNote && <p>Ghi chú: {order.customerNote}</p>}</div>
      <dl className="order-detail-section order-price-summary"><div className="flex justify-between"><dt>Tiền hàng</dt><dd>{money(order.subtotal)}</dd></div>
        <div className="flex justify-between"><dt>Giảm giá {order.couponCode}</dt><dd>{money(order.discountAmount)}</dd></div>
        <div className="flex justify-between"><dt>Vận chuyển</dt><dd>{money(order.shippingFee)}</dd></div>
        <div className="flex justify-between font-bold"><dt>Tổng cộng</dt><dd>{money(order.totalAmount)}</dd></div></dl>
    </div>
    <div className="order-guidance"><span>Đặt lúc {dateTime(order.orderedAt)} · {order.paymentMethod === "COD" ? "Thanh toán khi nhận hàng" : "Chuyển khoản QR"}</span>
      {payment && <OrderStatusBadge status={payment.status} label={paymentNames[payment.status] ?? payment.status} />}</div>
    {order.paymentMethod === "BANK_QR" && payment && <p>Mã tham chiếu: {payment.reference}. Số tiền: {money(payment.amount)}.
      {payment.due_at && <> Hạn thanh toán: {dateTime(payment.due_at)}.</>} Theo dõi hướng dẫn từ bộ phận thanh toán; đơn chỉ được xác nhận sau khi đối soát.</p>}
    {view.history.length > 0 && <details className="order-detail-section order-disclosure" open={!admin}><summary>Lịch sử đơn hàng · {view.history.length} cập nhật</summary><ProcessingTimeline events={view.history.map(event => ({ status: event.to_status, label: statusNames[event.to_status], time: event.occurred_at, note: event.reason }))} /></details>}
    <div id={`order-payment-${order.id}`}><OrderPayment orderId={order.id} orderCode={order.orderCode} admin={admin && user?.role === "ADMIN"} cancelled={order.status === "CANCELLED"} /></div>
    {!admin && user?.role === "CUSTOMER" && <OrderExchanges order={order} />}
    {!admin && user?.role === "CUSTOMER" && <OrderAfterSales order={order} />}
    {!admin && allowedActions.includes("REORDER") && <Button variant="outline" disabled={previewMutation.isPending}
      onClick={() => previewMutation.mutate()}>Xem giá và tồn để mua lại</Button>}
    {preview && <section aria-label="Xác nhận mua lại"><Heading className="font-bold">Giá và khả dụng hiện tại</Heading>
      <ul>{preview.lines.map(line => <li key={line.variantId}>{line.name} × {line.quantity}: {line.available ? money(line.unitPrice!) : line.reason}</li>)}</ul>
      <Button disabled={reorder.isPending || preview.lines.some(line => !line.available)} onClick={() => reorder.mutate()}>Xác nhận thêm vào giỏ</Button>
    </section>}
    {reordered && <p role="status">Đã thêm vào giỏ hàng. <Link to="/thanh-toan?source=reorder">Tiến hành thanh toán</Link></p>}
    {[previewMutation.error, reorder.error].filter(Boolean).map((error, i) => <p role="alert" key={i}>{error!.message}</p>)}
  </section>;
}
