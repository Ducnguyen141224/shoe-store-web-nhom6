import { useCallback, useRef, useState } from "react";
import { ActionNotice } from "@/components/ui/action-notice";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { CircleAlert } from "lucide-react";
import { ApiError } from "@/services/http";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { afterSalesApi, afterSalesStatusLabel, type AfterSalesRequest, type RequestType } from "@/services/after-sales";
import { money, type OrderDetail } from "@/services/order-api";
import { useAuth } from "@/components/store/auth-provider";
import { EvidenceImageGallery, EvidenceImageUploader } from "@/components/store/evidence-images";
import { BankNameField } from "@/components/store/refund-bank-account";
import { OrderStatusBadge, ProcessingTimeline, ReturnShipmentInfoBanner, ReturnShipmentBox } from "@/components/store/order-presentation";

export function OrderAfterSales({ order }: { order: OrderDetail }) {
  const { user } = useAuth();
  const client = useQueryClient();
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify = useCallback((message: string, type: "success" | "error") => {
    setNotice({ id: ++noticeId.current, message, type });
  }, []);
  const errorMessage = (error: Error) => error instanceof ApiError && error.code === "CANCEL_NOT_ALLOWED"
    ? "Không thể hủy đơn: đơn đã chuyển sang giao hàng hoặc đã kết thúc. Nếu đang giao, bạn vui lòng liên hệ cửa hàng để được hỗ trợ."
    : error.message;
  const [type, setType] = useState<RequestType | null>(null), [itemId, setItemId] = useState(""), [quantity, setQuantity] = useState(1);
  const [reason, setReason] = useState(""), [evidenceImages, setEvidenceImages] = useState<string[]>([]), [key, setKey] = useState(""), [message, setMessage] = useState(""), [page, setPage] = useState(0);
  const [bankName, setBankName] = useState(""), [accountNumber, setAccountNumber] = useState(""), [accountHolder, setAccountHolder] = useState("");
  const [withdrawTarget, setWithdrawTarget] = useState<AfterSalesRequest | null>(null);
  const [shipmentError, setShipmentError] = useState<string | null>(null);
  const shipment = useMutation({
    mutationFn: ({ id, carrier, trackingCode, version }: { id: string; carrier: string; trackingCode: string; version: number }) =>
      afterSalesApi.submitShipment(id, carrier, trackingCode, version),
    onSuccess: async () => { setShipmentError(null); notify("Đã cập nhật mã vận đơn gửi hàng trả.", "success"); await refresh(); },
    onError: error => setShipmentError(error.message),
  });
  const options = useQuery({ queryKey: ["after-sales", "options", order.id, order.version], queryFn: () => afterSalesApi.options(order.id), refetchInterval: 5000, refetchIntervalInBackground: true });
  const history = useQuery({ queryKey: ["after-sales", "mine", order.id, page], queryFn: () => afterSalesApi.list(false, order.id, "", "", page), refetchInterval: 5000, refetchIntervalInBackground: true });
  const refresh = async () => {
    await Promise.all(["after-sales", "exchange-options", "exchange-holdings", "orders", "payment", "refunds", "catalog"].map(queryKey => client.invalidateQueries({ queryKey: [queryKey] })));
  };
  const needsRefundBank = type === "RETURN" || (type === "CANCEL" && Boolean(options.data?.cancellationRequiresRefundBankAccount));
  const bankReady = !needsRefundBank || (
    bankName.trim().length >= 2 && bankName.trim().length <= 160
    && /^[A-Za-z0-9]{4,40}$/.test(accountNumber.trim())
    && accountHolder.trim().length >= 2 && accountHolder.trim().length <= 160
  );
  const save = useMutation({
    mutationFn: () => afterSalesApi.create({
      requestKey: key, type: type!, orderId: order.id, reason: reason.trim(),
      ...(type === "RETURN" ? { orderItemId: selectedReturnLine?.id, sourceExchangeId: selectedReturnLine?.sourceExchangeId, quantity, evidenceImages } : {}),
      ...(needsRefundBank ? { bankName: bankName.trim(), accountNumber: accountNumber.trim(), accountHolder: accountHolder.trim() } : {}),
    }),
    onSuccess: async result => {
      setType(null); setReason(""); setEvidenceImages([]); setBankName(""); setAccountNumber(""); setAccountHolder("");
      const resultMessage = result.type === "CANCEL" && result.status === "COMPLETED"
        ? "Đã hủy đơn hàng." + (result.refundId ? " Khoản tiền đã thanh toán đang chờ cửa hàng hoàn lại." : "")
        : "Đã gửi yêu cầu. Cửa hàng sẽ xem xét và phản hồi tại đây.";
      setMessage(resultMessage);
      notify(resultMessage, "success");
      await refresh();
    }, onError: async error => { notify(errorMessage(error), "error"); await refresh(); } });
  const withdraw = useMutation({ mutationFn: afterSalesApi.withdraw,
    onSuccess: async () => { setWithdrawTarget(null); notify("Đã rút yêu cầu đang chờ duyệt.", "success"); await refresh(); },
    onError: async error => { setWithdrawTarget(null); notify(errorMessage(error), "error"); await refresh(); } });
  const returnKey = (item: { id: string; sourceExchangeId?: string | null }) => `${item.id}:${item.sourceExchangeId ?? "original"}`;
  const selectedReturnLine = options.data?.lines.find(item => returnKey(item) === itemId);
  const line = selectedReturnLine;
  const orderLine = order.items.find(item => item.id === selectedReturnLine?.id);
  const subtotalNum = Number(order.subtotal);
  const netNum = Math.max(0, subtotalNum - Number(order.discountAmount));
  const estimatedRefund = orderLine && subtotalNum > 0 && quantity > 0
    ? Math.floor(((Number(orderLine.lineTotal) * netNum) / subtotalNum) * (quantity / orderLine.quantity))
    : 0;
  const cancelImmediately = options.data?.cancellationEligible && !options.data.cancellationRequiresApproval;
  const start = (next: RequestType) => {
    save.reset();
    setMessage("");
    setType(next);
    setReason("");
    setEvidenceImages([]);
    setBankName(user?.refundBankName ?? "");
    setAccountNumber(user?.refundAccountNumber ?? "");
    setAccountHolder(user?.refundAccountHolder ?? "");
    setItemId("");
    setQuantity(1);
    setKey(crypto.randomUUID());
  };
  return <section className="order-detail-section grid gap-4" aria-label="Yêu cầu hủy và trả hàng">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <ConfirmActionDialog
      open={!!withdrawTarget}
      onOpenChange={open => { if (!open) setWithdrawTarget(null); }}
      busy={withdraw.isPending}
      eyebrow="RÚT YÊU CẦU"
      title="Bạn muốn rút yêu cầu đang chờ duyệt này?"
      description="Yêu cầu sẽ bị đóng lại; bạn vẫn có thể gửi yêu cầu mới nếu còn trong thời hạn hỗ trợ."
      variant="danger"
      confirmLabel="Xác nhận rút yêu cầu"
      onConfirm={() => { if (withdrawTarget) withdraw.mutate(withdrawTarget); }}
    />
    <h3 className="font-bold text-xl">Hủy đơn / Trả hàng và hoàn tiền</h3>
    {order.status === "SHIPPING" && <div role="status" className="flex items-start gap-3 rounded-xl border border-[var(--rule)] bg-[var(--surface)] p-4">
      <CircleAlert size={24} className="shrink-0 text-[var(--danger)]" aria-hidden="true" />
      <div><strong className="block text-base">Đơn đang giao — không thể hủy trực tiếp</strong><p className="mt-1 text-sm leading-relaxed">Đơn đã được bàn giao cho đơn vị vận chuyển. Vui lòng liên hệ cửa hàng nếu bạn cần hỗ trợ. Cửa hàng chỉ hoàn kho khi đã nhận lại hàng giao không thành công.</p></div>
    </div>}
    {options.isPending && <p role="status">Đang kiểm tra điều kiện gửi yêu cầu…</p>}
    {options.error && <p role="alert">{options.error.message} <Button variant="outline" onClick={() => void options.refetch()}>Thử lại</Button></p>}
    <div className="flex flex-wrap gap-3">
      {options.data?.cancellationEligible && <Button variant="outline" disabled={save.isPending} onClick={() => start("CANCEL")}>{cancelImmediately ? "Hủy đơn hàng" : "Gửi yêu cầu hủy"}</Button>}
      {options.data?.returnEligible && <Button variant="outline" disabled={save.isPending} onClick={() => start("RETURN")}>Trả sản phẩm / Hoàn tiền</Button>}
    </div>
    {options.data && !options.data.returnEligible && order.status === "COMPLETED" && options.data.returnMessage && <p className="text-sm text-[var(--order-text)]">{options.data.returnMessage}</p>}
    {options.data && !options.data.cancellationEligible && ["PENDING_CONFIRMATION", "CONFIRMED"].includes(order.status) && <p>{options.data.cancellationMessage}</p>}
    {type && <form className="grid gap-3 border border-[var(--rule)] rounded-xl p-4" onSubmit={e => {
      e.preventDefault();
      if (type === "CANCEL" && !options.data?.cancellationEligible) {
        notify("Không thể hủy đơn ở trạng thái hiện tại. Vui lòng liên hệ cửa hàng để được hỗ trợ.", "error");
        return;
      }
      save.mutate();
    }}>
      <h4 className="font-bold">{type === "CANCEL" ? cancelImmediately ? "Hủy toàn bộ đơn hàng" : "Gửi yêu cầu hủy toàn bộ đơn" : "Chọn sản phẩm cần trả"}</h4>
      <p>{type === "CANCEL" ? options.data?.cancellationMessage : options.data?.returnMessage}</p>
      <fieldset className="grid gap-3" disabled={save.isPending}>
        {type === "RETURN" && <><label className="field">Sản phẩm<select required value={itemId} onChange={e => { setItemId(e.target.value); setQuantity(1); }}>
          <option value="">Chọn sản phẩm đang giữ</option>{options.data?.lines.filter(item => item.remainingQuantity > 0).map(item => <option key={returnKey(item)} value={returnKey(item)}>{item.productName} · {item.color} · Size {item.size}{item.sourceExchangeId ? ` · Nhận từ lần đổi #${item.sourceExchangeId}` : " · Đơn gốc"} · Còn được trả {item.remainingQuantity}</option>)}</select></label>
          <label className="field">Số lượng trả<input required type="number" min={1} max={line?.remainingQuantity ?? 1} value={quantity} onChange={e => setQuantity(Number(e.target.value))} /></label>
          {line && estimatedRefund > 0 && <p className="text-xs font-semibold text-[var(--cobalt)]">Dự kiến hoàn lại: {money(estimatedRefund)} (theo giá thực trả sau giảm giá, chưa gồm phí vận chuyển)</p>}
          <EvidenceImageUploader
            value={evidenceImages}
            onChange={setEvidenceImages}
            disabled={save.isPending}
            label="Ảnh chụp tình trạng sản phẩm trả (bắt buộc 1–5 ảnh)"
          /></>}
        <label className="field">{type === "CANCEL" ? "Lý do hủy đơn" : "Lý do và tình trạng sản phẩm"}<textarea required maxLength={1000} rows={3} value={reason} onChange={e => setReason(e.target.value)} /></label>
        {needsRefundBank && <div className="refund-bank-form border-t border-[var(--rule)] pt-3 grid gap-3">
          <strong className="text-sm font-bold">Tài khoản ngân hàng nhận hoàn (bắt buộc)</strong>
          <p className="text-xs text-[var(--muted)]">Thông tin này dùng để cửa hàng chuyển hoàn ngay sau khi duyệt/nhận hàng trả; bạn vẫn có thể sửa khi khoản hoàn còn chờ xử lý.</p>
          <BankNameField value={bankName} onChange={setBankName} />
          <label className="field">Số tài khoản<input required minLength={4} maxLength={40} pattern="[A-Za-z0-9]{4,40}" autoComplete="off" spellCheck={false} placeholder="Nhập số tài khoản nhận tiền" value={accountNumber} onChange={e => setAccountNumber(e.target.value.replace(/\s/g, ""))} /></label>
          <label className="field">Tên chủ tài khoản<input required minLength={2} maxLength={160} autoComplete="off" placeholder="Tên đúng như thông tin ngân hàng" value={accountHolder} onChange={e => setAccountHolder(e.target.value)} /></label>
        </div>}
        <div className="flex flex-wrap gap-3"><Button type="submit" disabled={!reason.trim() || !bankReady || type === "CANCEL" && !options.data?.cancellationEligible || type === "RETURN" && (!line || !Number.isInteger(quantity) || quantity < 1 || quantity > line.remainingQuantity || evidenceImages.length < 1 || evidenceImages.length > 5)}>{type === "CANCEL" && cancelImmediately ? "Xác nhận hủy đơn" : "Gửi yêu cầu"}</Button><Button variant="outline" onClick={() => setType(null)}>Đóng</Button></div>
      </fieldset>
      {save.error && <p role="alert">{errorMessage(save.error)}</p>}
    </form>}
    {message && <p className="order-guidance" role="status">{message}</p>}
    {history.isPending && <p role="status">Đang tải lịch sử yêu cầu…</p>}
    {(history.error || withdraw.error) && <p role="alert">{(history.error || withdraw.error)?.message} <Button variant="outline" onClick={() => void refresh()}>Tải lại</Button></p>}
    {history.data?.items.length === 0 && <p>Chưa có yêu cầu hủy hoặc trả hàng.</p>}
    {history.data?.items.map(request => {
      const canCustomerSubmitShipment = !request.returnTrackingCode && request.returnDeliveryStatus !== "DELIVERED_TO_SHOP";
      return <article key={request.id} className="border border-[var(--rule)] rounded-xl p-4 grid gap-2">
        <div className="ops-card-heading"><strong>#{request.id} · {request.type === "CANCEL" ? "Hủy đơn" : "Trả hàng"}</strong><OrderStatusBadge status={request.status} label={afterSalesStatusLabel(request.type, request.status)} /></div>
        {request.type === "RETURN" && <p>{request.productName} · {request.color} / Size {request.size} × {request.quantity}</p>}
        <p>Lý do: {request.reason}</p>
        {request.type === "RETURN" && <EvidenceImageGallery keys={request.evidenceImages} heading="Ảnh minh chứng đã gửi" />}
        {request.staffNote && <p>Ghi chú xử lý: {request.staffNote}</p>}
        {request.type === "RETURN" && (request.returnTrackingCode || request.returnDeliveryStatus === "DELIVERED_TO_SHOP") && <ReturnShipmentInfoBanner
          carrier={request.returnCarrier}
          trackingCode={request.returnTrackingCode}
          deliveryStatus={request.returnDeliveryStatus}
          shippedAt={request.returnShippedAt}
          deliveredAt={request.returnDeliveredAt}
        />}
        {request.type === "RETURN" && request.status === "APPROVED" && canCustomerSubmitShipment && <ReturnShipmentBox
          warehouseName={options.data?.returnWarehouseName}
          warehousePhone={options.data?.returnWarehousePhone}
          warehouseAddress={options.data?.returnWarehouseAddress}
          returnCarrier={request.returnCarrier}
          returnTrackingCode={request.returnTrackingCode}
          returnShippedAt={request.returnShippedAt}
          busy={shipment.isPending}
          error={shipmentError}
          onSubmitShipment={(carrier, trackingCode) => shipment.mutate({ id: request.id, carrier, trackingCode, version: request.version })}
        />}
        {Number(request.refundAmount) > 0 && <p>Khoản hoàn: {money(request.refundAmount)} · {request.refundStatus === "COMPLETED" ? "Đã xác nhận hoàn tiền" : request.refundId ? "Chờ cửa hàng hoàn tiền" : "Dự kiến, chờ duyệt và kiểm tra"}</p>}
        {request.refundId && request.refundStatus === "PENDING" && <a className="order-export-link" href={`#order-payment-${order.id}`}>Xem / sửa tài khoản nhận hoàn →</a>}
        <details className="order-disclosure"><summary>Lịch sử xử lý · {request.history.length} cập nhật</summary><ProcessingTimeline events={request.history.map(event => ({ status: event.status, label: afterSalesStatusLabel(request.type, event.status), time: event.occurredAt, note: event.note, actor: event.actorName }))} /></details>
        {request.status === "REQUESTED" && <Button variant="outline" disabled={withdraw.isPending} onClick={() => setWithdrawTarget(request)}>Rút yêu cầu</Button>}
      </article>;
    })}
    {!!history.data && history.data.totalPages > 1 && <nav className="store-pagination" aria-label="Phân trang yêu cầu hủy và trả hàng"><Button disabled={page === 0} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={page + 1 >= history.data.totalPages} onClick={() => setPage(page + 1)}>Sau</Button></nav>}
  </section>;
}
