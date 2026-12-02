import { useCallback, useRef, useState } from "react";
import * as Dialog from "@radix-ui/react-dialog";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, Copy, Truck } from "lucide-react";
import { Link } from "react-router-dom";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button, buttonVariants } from "@/components/ui/button";
import { ProductMedia } from "@/components/store/product-media";
import { OrderPayment } from "@/components/store/order-payment";
import { useAuth } from "@/components/store/auth-provider";
import { OrderExchanges } from "@/components/store/order-exchanges";
import { OrderAfterSales } from "@/components/store/order-after-sales";
import { OrderProgress, OrderStatusBadge, orderNextStep, ProcessingTimeline, SHIPPING_CARRIERS, TrackingDirectionBadge } from "@/components/store/order-presentation";
import { afterSalesApi, afterSalesStatusLabel } from "@/services/after-sales";
import { exchangesApi, exchangeStatuses } from "@/services/exchanges";
import { apiResourceUrl } from "@/services/http";
import { money, dateTime, send, statusNames, paymentNames, type OrderStatus, type OrderView, type OrderItem, type ReorderPreview } from "@/services/order-api";

function AdminOrderRequests({ orderId }: { orderId: string }) {
  const exchanges = useQuery({ queryKey: ["exchanges", "admin", "order", orderId], queryFn: () => exchangesApi.list(true, orderId, "", 0) });
  const afterSales = useQuery({ queryKey: ["after-sales", "admin", "order", orderId], queryFn: () => afterSalesApi.list(true, orderId, "", "", 0) });
  const exList = exchanges.data?.items ?? [];
  const asList = afterSales.data?.items ?? [];
  if (!exList.length && !asList.length) return null;
  return <section className="order-detail-section grid gap-3" aria-label="Yêu cầu đổi trả và hủy của đơn">
    <h3 className="font-bold">Yêu cầu Hủy / Đổi / Trả liên quan ({exList.length + asList.length})</h3>
    {asList.map(req => <div key={`as-${req.id}`} className="ops-card-actions border-t border-[var(--order-border)] pt-2">
      <span><strong>{req.type === "CANCEL" ? "Yêu cầu hủy" : "Yêu cầu trả hàng"} #{req.id}</strong> · <OrderStatusBadge status={req.status} label={afterSalesStatusLabel(req.type, req.status)} /></span>
      <Link className="order-export-link" to={`/admin/hau-mai?tab=${req.type === "CANCEL" ? "cancel" : "return"}&orderId=${encodeURIComponent(orderId)}`}>Mở xử lý tại tab {req.type === "CANCEL" ? "Yêu cầu hủy" : "Trả hàng"} →</Link>
    </div>)}
    {exList.map(ex => <div key={`ex-${ex.id}`} className="ops-card-actions border-t border-[var(--order-border)] pt-2">
      <span><strong>Yêu cầu đổi hàng #{ex.id}</strong> ({ex.originalSize} → {ex.replacementSize}) · <OrderStatusBadge status={ex.status} label={exchangeStatuses[ex.status]} /></span>
      <Link className="order-export-link" to={`/admin/hau-mai?tab=exchange&orderId=${encodeURIComponent(orderId)}`}>Mở xử lý tại tab Đổi hàng →</Link>
    </div>)}
  </section>;
}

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

export function OrderDetail({ view, admin = false, standalone = false, onTransitioned }: {
  view: OrderView;
  admin?: boolean;
  standalone?: boolean;
  onTransitioned?: (nextStatus: OrderStatus, orderId: string, orderCode: string, message: string) => void;
}) {
  const { user } = useAuth();
  const Heading = standalone ? "h2" : "h3";
  const { order, payment, allowedActions } = view;
  const client = useQueryClient();
  const [reason, setReason] = useState("");
  const [returnedStockReceived, setReturnedStockReceived] = useState(false);
  const [confirmCancel, setConfirmCancel] = useState(false);
  const [shipCarrier, setShipCarrier] = useState(order.shippingCarrier ?? "GHN");
  const [shipTracking, setShipTracking] = useState(order.trackingCode ?? "");
  const [copiedTracking, setCopiedTracking] = useState(false);
  const [editShippingOpen, setEditShippingOpen] = useState(false);
  const [editName, setEditName] = useState(order.recipientName);
  const [editPhone, setEditPhone] = useState(order.recipientPhone);
  const [editAddress, setEditAddress] = useState(order.shippingAddress);
  const [editNote, setEditNote] = useState(order.customerNote ?? "");
  const cancelTrigger = useRef<HTMLButtonElement | null>(null);
  const [preview, setPreview] = useState<ReorderPreview>();
  const [reordered, setReordered] = useState(false);
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify = (message: string, type: "success" | "error") => setNotice({ id: ++noticeId.current, message, type });
  const copyTracking = async (code: string) => {
    try {
      await navigator.clipboard.writeText(code);
    } catch {
      const textarea = document.createElement("textarea");
      textarea.value = code;
      textarea.style.position = "fixed";
      textarea.style.opacity = "0";
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand("copy");
      document.body.removeChild(textarea);
    }
    setCopiedTracking(true);
    window.setTimeout(() => setCopiedTracking(false), 2000);
  };
  const changed = () => {
    void client.invalidateQueries({ queryKey: ["orders"] });
    void client.invalidateQueries({ queryKey: ["payment", order.id] });
    void client.invalidateQueries({ queryKey: ["refunds"] });
    void client.invalidateQueries({ queryKey: ["after-sales"] });
    void client.invalidateQueries({ queryKey: ["exchanges"] });
  };
  const action = useMutation({
    mutationFn: ({ path, body, method = "POST" }: { path: string; body: unknown; method?: string; successMessage: string; nextStatus?: OrderStatus }) =>
      send<OrderView>(path, body, method),
    onSuccess: (updatedView, variables) => {
      setConfirmCancel(false);
      setEditShippingOpen(false);
      setReason("");
      setReturnedStockReceived(false);
      if (updatedView?.order) {
        setShipCarrier(updatedView.order.shippingCarrier ?? "GHN");
        setShipTracking(updatedView.order.trackingCode ?? "");
      }
      if (variables.nextStatus && onTransitioned) {
        onTransitioned(variables.nextStatus, order.id, order.orderCode, variables.successMessage);
      } else {
        notify(variables.successMessage, "success");
      }
      changed();
    },
    onError: error => {
      setConfirmCancel(false);
      notify(error.message, "error");
      changed();
    }
  });
  const previewMutation = useMutation({
    mutationFn: () => send<ReorderPreview>("/me/orders/" + order.id + "/reorder-preview", {}),
    onSuccess: value => { setPreview(value); setReordered(false); },
    onError: error => notify(error.message, "error")
  });
  const reorder = useMutation({
    mutationFn: () => send("/me/orders/" + order.id + "/reorder", { previewToken: preview?.previewToken, cartVersion: preview?.cartVersion }),
    onSuccess: () => { setPreview(undefined); setReordered(true); notify("Đã thêm sản phẩm vào giỏ hàng.", "success"); void client.invalidateQueries({ queryKey: ["cart"] }); },
    onError: error => notify(error.message, "error")
  });
  const path = (admin ? "/admin/orders/" : "/me/orders/") + order.id;
  const hasCreatedShipment = Boolean(order.trackingCode);
  const actionLabels: Record<string, string> = {
    CONFIRMED: "Duyệt và xác nhận đơn",
    SHIPPING: hasCreatedShipment ? "Xác nhận shipper đã lấy hàng (thủ công)" : "Bắt đầu giao hàng",
    COMPLETED: "Xác nhận giao thành công",
  };
  const isConfirmed = order.status === "CONFIRMED";
  const isShipping = order.status === "SHIPPING";
  const waitingCodCollection = isShipping && payment?.status === "UNPAID" && order.paymentMethod === "COD";
  const prioritizeQrTop = !admin && order.paymentMethod === "BANK_QR" && payment?.status === "UNPAID" && order.status === "PENDING_CONFIRMATION";
  const paymentSection = <div id={`order-payment-${order.id}`}>
    <OrderPayment orderId={order.id} orderVersion={order.version} orderStatus={order.status} admin={admin} cancelled={order.status === "CANCELLED"} />
  </div>;
  const failurePresets = order.paymentMethod === "COD"
    ? ["Khách từ chối nhận hàng COD", "Khách không thanh toán tiền mặt khi giao", "Không liên lạc được với khách sau nhiều lần giao"]
    : ["Khách từ chối nhận hàng", "Không liên lạc được với khách khi giao hàng", "Địa chỉ giao không chính xác / hoàn hàng"];
  const jumpToPayment = () => {
    document.getElementById(`order-payment-${order.id}`)?.scrollIntoView({ behavior: "smooth", block: "center" });
    window.setTimeout(() => document.getElementById(`payment-receipt-${order.id}`)?.focus(), 250);
  };
  return <section className="order-detail grid gap-5 border-t border-[var(--rule)] pt-5" aria-label={"Chi tiết " + order.orderCode}>
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <Dialog.Root open={confirmCancel} onOpenChange={open => { if (!action.isPending) setConfirmCancel(open); }}>
      <Dialog.Portal>
        <Dialog.Overlay className="admin-product-dialog-overlay" />
        <Dialog.Content role="alertdialog" className="admin-product-dialog order-confirm-dialog"
          onInteractOutside={event => event.preventDefault()}
          onCloseAutoFocus={event => { event.preventDefault(); cancelTrigger.current?.focus(); }}>
          <div className="order-confirm-copy">
            <span className="order-confirm-eyebrow">XÁC NHẬN XỬ LÝ ĐƠN HÀNG</span>
            <Dialog.Title>{isShipping ? "Xác nhận giao hàng thất bại?" : "Bạn muốn hủy đơn hàng này?"}</Dialog.Title>
            <Dialog.Description>{isShipping
              ? "Chỉ tiếp tục khi cửa hàng đã nhận lại đầy đủ hàng hoàn."
              : "Đơn hàng sẽ được hủy và số lượng sản phẩm được trả về kho."}</Dialog.Description>
            <dl className="order-confirm-summary">
              <div><dt>Mã đơn hàng</dt><dd>{order.orderCode}</dd></div>
              <div><dt>Lý do</dt><dd>{reason}</dd></div>
            </dl>
            <p className="order-confirm-effect">{payment?.status === "PAID"
              ? `Hệ thống sẽ hủy đơn${isShipping ? ", hoàn lại tồn kho" : ""} và tạo yêu cầu hoàn ${money(order.totalAmount)} cho khách. Tiền chưa được chuyển trả tự động.`
              : order.paymentMethod === "COD"
                ? "Hệ thống sẽ hủy đơn, hoàn lại tồn kho và đóng khoản COD chưa thu. Không phát sinh hoàn tiền."
                : "Hệ thống sẽ hủy đơn, hoàn lại tồn kho và đóng yêu cầu thanh toán chưa hoàn tất."}</p>
          </div>
          <div className="order-confirm-actions">
            <Dialog.Close asChild><button type="button" className={buttonVariants({ variant: "outline" })} disabled={action.isPending}>Quay lại</button></Dialog.Close>
            <Button variant="danger" disabled={action.isPending} onClick={() => action.mutate({
              path: path + "/cancel",
              body: { reason: reason.trim(), version: order.version, returnedStockReceived: isShipping ? returnedStockReceived : true },
              nextStatus: "CANCELLED",
              successMessage: isShipping
                ? `Đã ghi nhận giao thất bại cho ${order.orderCode}, hoàn tồn kho${payment?.status === "PAID" ? " và tạo khoản chờ hoàn tiền" : ""}.`
                : `Đã hủy đơn ${order.orderCode}.`
            })}>{action.isPending ? "Đang xử lý…" : isShipping ? "Giao thất bại và hoàn kho" : "Xác nhận hủy đơn"}</Button>
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
    <OrderProgress status={order.status} />
    {prioritizeQrTop && paymentSection}
    {admin && <section className="order-action-panel" aria-label="Thao tác xử lý đơn">
      <h3>Bước xử lý tiếp theo</h3><p>{orderNextStep(view, true)}</p>
      {allowedActions.includes("SHIPPING") && !hasCreatedShipment && <form className="grid gap-2 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3" onSubmit={e => {
        e.preventDefault();
        if (!shipCarrier.trim()) return;
        action.mutate({
          path: path + "/shipment",
          body: { shippingCarrier: shipCarrier.trim(), trackingCode: shipTracking.trim(), version: order.version },
          successMessage: `Đã tạo vận đơn ${shipCarrier.trim()} cho ${order.orderCode}. Chờ shipper lấy hàng.`,
        });
      }}>
        <strong className="text-xs font-bold">Bước 1 giao vận: Tạo vận đơn &amp; gọi shipper lấy hàng</strong>
        <div className="order-reason-chips" aria-label="Chọn nhanh đơn vị vận chuyển">
          {SHIPPING_CARRIERS.map(c => <button type="button" key={c} onClick={() => setShipCarrier(c)}>{c}</button>)}
        </div>
        <div className="grid gap-2 sm:grid-cols-2">
          <label className="field">Đơn vị vận chuyển<input required maxLength={80} placeholder="VD: GHN, GHTK, Viettel Post…" value={shipCarrier} onChange={e => setShipCarrier(e.target.value)} /></label>
          <label className="field">Mã vận đơn (tùy chọn — để trống tự sinh)<input maxLength={80} placeholder="Để trống hệ thống tự sinh (VD: GHN12345678)" value={shipTracking} onChange={e => setShipTracking(e.target.value)} /></label>
        </div>
        <div><Button type="submit" disabled={action.isPending || !shipCarrier.trim()}>{action.isPending ? "Đang tạo vận đơn…" : "Tạo vận đơn & Gọi shipper lấy hàng"}</Button></div>
      </form>}
      {(isConfirmed || isShipping) && hasCreatedShipment && <div className="payment-status-banner" data-tone="info" role="status">
        <Truck size={18} aria-hidden="true" />
        <div className="grid gap-1">
          <div className="payment-copy-row">
            <strong>Đã tạo vận đơn {order.shippingCarrier || "ĐVVC"} · Mã vận đơn: {order.trackingCode}</strong>
            <TrackingDirectionBadge direction="OUTBOUND" />
            <button type="button" className="payment-copy-btn" onClick={() => void copyTracking(order.trackingCode!)}>
              {copiedTracking ? <><Check size={13} aria-hidden="true" />Đã chép</> : <><Copy size={13} aria-hidden="true" />Sao chép mã vận đơn</>}
            </button>
          </div>
          <p>{isConfirmed
            ? <>Đang chờ bưu tá tới lấy hàng (bắn Postman <code>PICKED_UP</code> theo mã vận đơn này để chuyển sang Đang giao hàng, hoặc bấm xác nhận thủ công bên dưới).</>
            : <>Shipper đang giao hàng (bắn Postman <code>DELIVERED</code> hoặc <code>RETURNED_TO_SHOP</code> theo mã vận đơn chiều đi này).</>}</p>
        </div>
      </div>}
      <div className="order-action-buttons">{allowedActions.filter(value => value in actionLabels && (value !== "SHIPPING" || hasCreatedShipment)).map(status => <Button key={status} variant={status === "SHIPPING" ? "outline" : "primary"} disabled={action.isPending} onClick={() => action.mutate({
        path: path + "/transitions",
        body: {
          status,
          version: order.version,
          reason: "",
          ...(status === "SHIPPING" ? {
            shippingCarrier: hasCreatedShipment ? (order.shippingCarrier ?? shipCarrier.trim()) : shipCarrier.trim(),
            trackingCode: hasCreatedShipment ? (order.trackingCode ?? shipTracking.trim()) : shipTracking.trim(),
          } : {}),
        },
        nextStatus: status as OrderStatus,
        successMessage: `Đã cập nhật đơn ${order.orderCode} sang "${statusNames[status as keyof typeof statusNames] ?? status}".`
      })}>{action.isPending ? "Đang xử lý…" : actionLabels[status]}</Button>)}
        {waitingCodCollection && <Button type="button" variant="outline" onClick={jumpToPayment}>Xác nhận đã thu COD ({money(order.totalAmount)})</Button>}
        <a className="order-export-link" href={`#order-payment-${order.id}`}>Xem thanh toán / hoàn tiền</a></div>
      {(isShipping || (isConfirmed && hasCreatedShipment)) && <details className="order-disclosure"><summary>{isConfirmed ? "Đổi đơn vị vận chuyển / mã vận đơn" : "Cập nhật đơn vị vận chuyển / mã vận đơn"}</summary>
        <form className="order-action-form grid gap-2" onSubmit={e => {
          e.preventDefault();
          action.mutate({
            path: path + "/tracking",
            method: "PATCH",
            body: { shippingCarrier: shipCarrier.trim(), trackingCode: shipTracking.trim(), version: order.version },
            successMessage: `Đã cập nhật thông tin vận đơn cho ${order.orderCode}.`
          });
        }}>
          <div className="order-reason-chips" aria-label="Chọn nhanh đơn vị vận chuyển">
            {SHIPPING_CARRIERS.map(c => <button type="button" key={c} onClick={() => setShipCarrier(c)}>{c}</button>)}
          </div>
          <div className="grid gap-2 sm:grid-cols-2">
            <label className="field">Đơn vị vận chuyển<input maxLength={80} placeholder="VD: GHN" value={shipCarrier} onChange={e => setShipCarrier(e.target.value)} /></label>
            <label className="field">Mã vận đơn<input maxLength={80} placeholder="VD: GHN889900" value={shipTracking} onChange={e => setShipTracking(e.target.value)} /></label>
          </div>
          <div><Button type="submit" size="sm" variant="outline" disabled={action.isPending}>Lưu vận đơn</Button></div>
        </form>
      </details>}
      {allowedActions.includes("CANCEL") && <details className="order-disclosure"><summary>{isShipping ? "Giao thất bại / Khách không nhận hàng" : "Hủy đơn hàng này"}</summary><form onSubmit={e => {
        e.preventDefault();
        if (isShipping && !returnedStockReceived) return;
        cancelTrigger.current = e.currentTarget.querySelector<HTMLButtonElement>('button[type="submit"]');
        setConfirmCancel(true);
      }} className="order-action-form grid gap-3">
        {isShipping && <>
          <p className="order-guidance">{payment?.status === "PAID"
            ? `Đơn BANK_QR đã thanh toán ${money(order.totalAmount)}. Khi chốt giao thất bại & nhận hàng hoàn, hệ thống sẽ trả tồn kho và tự động tạo khoản chờ hoàn tiền.`
            : "Đơn COD chưa thu tiền. Khi chốt giao thất bại & nhận hàng hoàn, hệ thống sẽ hủy đơn, hủy thanh toán COD và trả tồn kho."}</p>
          <div className="order-reason-chips" aria-label="Gợi ý lý do giao thất bại">{failurePresets.map(preset => <button type="button" key={preset} onClick={() => setReason(preset)}>{preset}</button>)}</div>
          <label className="flex items-start gap-2 text-sm font-medium cursor-pointer"><input type="checkbox" checked={returnedStockReceived} onChange={e => setReturnedStockReceived(e.target.checked)} className="mt-1 size-4 accent-[var(--cobalt)]" /><span>Xác nhận đã nhận lại đủ hàng hoàn về kho (nhập lại tồn kho)</span></label>
        </>}
        <label className="field flex-1">{isShipping ? "Lý do giao thất bại / khách không nhận" : "Lý do hủy"}<input required maxLength={1000} placeholder={isShipping ? "Chọn gợi ý trên hoặc nhập lý do cụ thể…" : "Nhập lý do hủy…"} value={reason} onChange={e => setReason(e.target.value)} /></label>
        <Button type="submit" variant="danger" disabled={action.isPending || !reason.trim() || (isShipping && !returnedStockReceived)}>{isShipping ? "Xác nhận giao thất bại & hoàn kho" : "Xác nhận hủy đơn"}</Button>
      </form></details>}
      {action.error && <p role="alert">{action.error.message}</p>}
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
        <p>{order.shippingAddress}</p>{order.customerNote && <p>Ghi chú: {order.customerNote}</p>}
        {(order.shippingCarrier || order.trackingCode) && <p className="mt-1 flex flex-wrap items-center gap-2 text-sm font-medium text-[var(--cobalt)]">
          <span>Vận chuyển: <strong>{order.shippingCarrier || "Đơn vị vận chuyển"}</strong>{order.trackingCode ? <> · Mã vận đơn: <strong>{order.trackingCode}</strong></> : null}</span>
          {order.trackingCode && <TrackingDirectionBadge direction="OUTBOUND" />}
        </p>}
        {!admin && allowedActions.includes("EDIT_SHIPPING_INFO") && <div className="mt-2">
          <Button type="button" size="sm" variant="outline" onClick={() => {
            setEditName(order.recipientName);
            setEditPhone(order.recipientPhone);
            setEditAddress(order.shippingAddress);
            setEditNote(order.customerNote ?? "");
            setEditShippingOpen(!editShippingOpen);
          }}>{editShippingOpen ? "Đóng chỉnh sửa" : "Sửa thông tin nhận hàng"}</Button>
          {editShippingOpen && <form className="mt-3 grid gap-2 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3" onSubmit={e => {
            e.preventDefault();
            action.mutate({
              path: path + "/shipping-info",
              method: "PATCH",
              body: {
                recipientName: editName.trim(),
                recipientPhone: editPhone.trim(),
                shippingAddress: editAddress.trim(),
                customerNote: editNote.trim(),
                version: order.version,
              },
              successMessage: "Đã cập nhật thông tin nhận hàng."
            });
          }}>
            <label className="field">Người nhận<input required minLength={2} maxLength={160} value={editName} onChange={e => setEditName(e.target.value)} /></label>
            <label className="field">Số điện thoại<input required pattern="^(0|\+84)[0-9]{9}$" value={editPhone} onChange={e => setEditPhone(e.target.value)} /></label>
            <label className="field">Địa chỉ giao hàng<input required minLength={6} maxLength={500} value={editAddress} onChange={e => setEditAddress(e.target.value)} /></label>
            <label className="field">Ghi chú<input maxLength={1000} value={editNote} onChange={e => setEditNote(e.target.value)} /></label>
            <div className="order-action-buttons">
              <Button type="submit" size="sm" disabled={action.isPending}>Lưu thay đổi</Button>
              <Button type="button" size="sm" variant="outline" disabled={action.isPending} onClick={() => setEditShippingOpen(false)}>Hủy</Button>
            </div>
          </form>}
        </div>}
      </div>
      <dl className="order-detail-section order-price-summary"><div className="flex justify-between"><dt>Tiền hàng</dt><dd>{money(order.subtotal)}</dd></div>
        <div className="flex justify-between"><dt>Giảm giá {order.couponCode}</dt><dd>{money(order.discountAmount)}</dd></div>
        <div className="flex justify-between"><dt>Vận chuyển</dt><dd>{money(order.shippingFee)}</dd></div>
        <div className="flex justify-between font-bold"><dt>Tổng cộng</dt><dd>{money(order.totalAmount)}</dd></div></dl>
    </div>
    <div className="order-guidance"><span>Đặt lúc {dateTime(order.orderedAt)} · {order.paymentMethod === "COD" ? "Thanh toán khi nhận hàng" : "Chuyển khoản QR"}</span>
      {payment && <OrderStatusBadge status={payment.status} label={paymentNames[payment.status] ?? payment.status} />}</div>
    {order.paymentMethod === "BANK_QR" && payment && <p>Mã tham chiếu: {payment.reference}. Số tiền: {money(payment.amount)}.
      {payment.cancel_after_at ? <> Hạn giữ đơn: {dateTime(payment.cancel_after_at)}.</> : payment.due_at ? <> Hạn thanh toán: {dateTime(payment.due_at)}.</> : null} {order.status === "CANCELLED"
        ? (payment.status === "REFUND_PENDING" ? "Tiền chuyển khoản đến sau khi hủy đơn đang chờ hoàn lại." : "Thanh toán không thành công; đơn hàng đã hủy.")
        : payment.status === "PAID"
          ? "Thanh toán đã được đối soát thành công."
          : payment.claim_status === "REPORTED"
            ? "Bạn đã báo đã chuyển khoản; cửa hàng sẽ kiểm tra sao kê và xác nhận đơn."
            : "Quét mã QR hoặc đối soát bên dưới; đơn tự động xác nhận ngay khi nhận được tiền."}</p>}
    {view.history.length > 0 && <details className="order-detail-section order-disclosure" open={!admin}><summary>Lịch sử đơn hàng · {view.history.length} cập nhật</summary><ProcessingTimeline events={view.history.map(event => ({ status: event.to_status, label: statusNames[event.to_status], time: event.occurred_at, note: event.reason }))} /></details>}
    {!prioritizeQrTop && paymentSection}
    {admin && <AdminOrderRequests orderId={order.id} />}
    {!admin && user?.role === "CUSTOMER" && <OrderExchanges order={order} />}
    {!admin && user?.role === "CUSTOMER" && <OrderAfterSales order={order} />}
    {!admin && allowedActions.includes("REORDER") && <Button variant="outline" disabled={previewMutation.isPending}
      onClick={() => previewMutation.mutate()}>Xem giá và tồn để mua lại</Button>}
    {preview && <section aria-label="Xác nhận mua lại"><Heading className="font-bold">Giá và khả dụng hiện tại</Heading>
      <ul>{preview.lines.map(line => <li key={line.variantId}>{line.name} × {line.quantity}: {line.available ? money(line.unitPrice!) : line.reason}</li>)}</ul>
      <Button disabled={reorder.isPending || preview.lines.some(line => !line.available)} onClick={() => reorder.mutate()}>Xác nhận thêm vào giỏ</Button>
    </section>}
    {reordered && <p role="status">Đã thêm vào giỏ hàng. <Link to="/gio-hang">Chọn sản phẩm thanh toán</Link></p>}
    {[previewMutation.error, reorder.error].filter(Boolean).map((error, i) => <p role="alert" key={i}>{error!.message}</p>)}
  </section>;
}
