import { useState } from "react";
import * as Dialog from "@radix-ui/react-dialog";
import { X } from "lucide-react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import { dateTime, money, paymentNames } from "@/services/order-api";
import { OrderStatusBadge } from "@/components/store/order-presentation";
import { RefundBankAccountForm, RefundBankDetails } from "@/components/store/refund-bank-account";
import { useAuth } from "@/components/store/auth-provider";
import type { RefundSummary } from "@/services/refunds";
type Payment = { id: number; amount: string; method: "COD" | "BANK_QR"; status: string; version: number; reference: string; dueAt: string | null; confirmedAt: string | null };
type ReceiptConfirmation = { payment: Payment; cancelled: boolean };
type Qr = { qrImageUrl: string; bankName: string; accountNumber: string; accountHolder: string; transferContent: string; note: string };
export function RefundReceipt({ refund, refresh, showBankDetails = true }: { refund: RefundSummary; refresh: () => void; showBankDetails?: boolean }) {
  const [reference, setReference] = useState("");
  const mutation = useMutation({ mutationFn: () => json("/payments/refund/" + refund.id + "/confirm?" + new URLSearchParams({ reference: reference.trim(), version: String(refund.version) }), {}), onSuccess: refresh, onError: refresh });
  return <div className="refund-bank-panel">{showBankDetails && <RefundBankDetails refund={refund} />}<p>Chỉ xác nhận sau khi đã chuyển tiền thực tế đến tài khoản trên.</p><form className="order-action-form" onSubmit={e => { e.preventDefault(); mutation.mutate(); }}>
    <label className="field flex-1">Mã chứng từ đã hoàn tiền<input required maxLength={140} value={reference} onChange={e => setReference(e.target.value)} /></label>
    <Button type="submit" disabled={mutation.isPending || !reference.trim() || !refund.bankAccount}>Xác nhận đã hoàn {money(refund.amount)}</Button>
    {mutation.error && <p role="alert">{mutation.error.message}</p>}
  </form></div>;
}
export function OrderPayment({ orderId, orderCode, admin, cancelled }: { orderId: string; orderCode: string; admin: boolean; cancelled: boolean }) {
  const { user } = useAuth();
  const client = useQueryClient();
  const [confirmation, setConfirmation] = useState<ReceiptConfirmation | null>(null);
  const payment = useQuery({ queryKey: ["payment", orderId], queryFn: () => apiRequest<Payment>("/payments/order/" + orderId) });
  const p = payment.data;
  const refunds = useQuery({ queryKey: ["refunds", p?.id], queryFn: () => apiRequest<RefundSummary[]>("/payments/" + p!.id + "/refunds"), enabled: !!p });
  const qr = useQuery({ queryKey: ["qr", p?.id, p?.version], queryFn: () => apiRequest<Qr>("/payments/" + p!.id + "/qr-info"), enabled: !!p && p.method === "BANK_QR" && p.status === "UNPAID" && !cancelled, retry: false });
  const refresh = async () => {
    await Promise.all([
      client.invalidateQueries({ queryKey: ["payment", orderId] }),
      client.invalidateQueries({ queryKey: ["refunds"] }),
      client.invalidateQueries({ queryKey: ["orders"] }),
      client.invalidateQueries({ queryKey: ["after-sales"] }),
    ]);
  };
  const receive = useMutation({ mutationFn: (value: ReceiptConfirmation) => json<Payment>("/payments/" + value.payment.id + (value.cancelled ? "/late-receipt" : "/confirm"),
    { version: value.payment.version, expectedReference: value.payment.reference }),
    onSuccess: async value => { setConfirmation(null); client.setQueryData(["payment", orderId], value); await refresh(); }, onError: refresh });
  if (payment.isPending) return <p role="status">Đang tải thanh toán…</p>;
  if (payment.error) return <p role="alert">{payment.error.message} <Button onClick={() => void payment.refetch()}>Thử lại</Button></p>;
  if (!p) return null;
  const canReceive = admin && (p.status === "UNPAID" && !cancelled || p.status === "CANCELLED" && cancelled && p.method === "BANK_QR");
  const confirmationStale = !!confirmation && (confirmation.payment.id !== p.id || confirmation.payment.version !== p.version
    || confirmation.payment.reference !== p.reference || confirmation.payment.amount !== p.amount
    || confirmation.payment.status !== p.status || confirmation.cancelled !== cancelled);
  return <Dialog.Root open={confirmation !== null} onOpenChange={open => {
    if (!receive.isPending) {
      if (open) receive.reset();
      setConfirmation(open ? { payment: p, cancelled } : null);
    }
  }}><section className="order-payment" aria-label="Thanh toán và hoàn tiền">
    <header className="ops-card-heading"><h3 className="font-bold text-xl">Thanh toán và hoàn tiền</h3><OrderStatusBadge status={p.status} label={paymentNames[p.status] ?? p.status} /></header>
    <p>{p.method === "COD" ? "Thanh toán khi nhận hàng" : "Chuyển khoản ngân hàng"} · <strong>{money(p.amount)}</strong></p>
    {p.method === "COD" && p.status === "UNPAID" && <p>Thanh toán cho nhân viên giao hàng. Cửa hàng xác nhận sau khi đối soát tiền thu hộ.</p>}
    {p.dueAt && p.status === "UNPAID" && <p>Hạn chuyển khoản: {dateTime(p.dueAt)}</p>}
    {qr.isFetching && <p role="status">Đang tải hướng dẫn chuyển khoản…</p>}
    {qr.error && <p role="alert">{qr.error.message} <Button variant="outline" onClick={() => void qr.refetch()}>Tải lại hướng dẫn</Button></p>}
    {qr.data && p.status === "UNPAID" && !cancelled && <div className="payment-qr-layout">
      <img src={qr.data.qrImageUrl} alt="Mã QR chuyển khoản cho đơn hàng" width={220} height={270} referrerPolicy="no-referrer" />
      <div className="space-y-2"><p>{qr.data.bankName} · {qr.data.accountNumber}</p><p>Chủ tài khoản: {qr.data.accountHolder}</p>
        <p>Số tiền: <strong>{money(p.amount)}</strong></p><p>Nội dung: <strong className="break-all">{qr.data.transferContent}</strong></p><p>{qr.data.note}</p>
        <Button variant="outline" onClick={() => void payment.refetch()}>Kiểm tra trạng thái thanh toán</Button></div>
    </div>}
    {canReceive && <div className="grid gap-3">
      <h4 className="font-bold">{cancelled ? "Ghi nhận tiền đến sau khi hủy đơn" : "Xác nhận thanh toán"}</h4>
      <p>Chỉ xác nhận khi cửa hàng đã nhận đủ <strong>{money(p.amount)}</strong> cho đơn <strong>{orderCode}</strong>.</p>
      {cancelled && <p>Khoản tiền sẽ chuyển sang chờ hoàn. Đơn hàng và tồn kho giữ trạng thái đã hủy.</p>}
      <Dialog.Trigger asChild><Button disabled={receive.isPending || payment.isFetching}>{receive.isPending ? "Đang xác nhận…" : cancelled ? "Xác nhận nhận tiền để hoàn lại" : "Xác nhận đã nhận tiền"}</Button></Dialog.Trigger>
    </div>}
    {p.confirmedAt && <p>Thời điểm xác nhận nhận tiền: {dateTime(p.confirmedAt)}.</p>}
    {receive.isSuccess && <p role="status">{cancelled ? "Đã ghi nhận tiền và lập khoản chờ hoàn cho khách." : "Đã xác nhận nhận đủ tiền cho đơn " + orderCode + "."}</p>}
    {receive.error && !confirmation && <p role="alert">{receive.error.message}</p>}
    {refunds.error && <p role="alert">{refunds.error.message}</p>}
    {refunds.data?.map(r => <div key={r.id} className="border-t pt-3 grid gap-3"><p>Hoàn tiền #{r.id}: {money(r.amount)} · {r.status === "PENDING" ? "Chờ hoàn" : r.status === "COMPLETED" ? "Đã hoàn" : "Thất bại"}</p>
      <p>{r.reason}</p>{r.reference && <p>Chứng từ: {r.reference}</p>}{admin && r.status === "PENDING" ? <RefundReceipt refund={r} refresh={refresh} /> : <RefundBankAccountForm key={r.id} refund={r} editable={user?.role === "CUSTOMER"} refresh={refresh} />}</div>)}
  </section>
    <Dialog.Portal>
      <Dialog.Overlay className="admin-product-dialog-overlay" />
      <Dialog.Content className="admin-product-dialog order-receipt-dialog"
        onEscapeKeyDown={event => { if (receive.isPending) event.preventDefault(); }}
        onInteractOutside={event => { if (receive.isPending) event.preventDefault(); }}>
        <header className="admin-product-dialog-head">
          <div><Dialog.Title>{confirmation?.cancelled ? "Xác nhận tiền nhận sau khi hủy" : "Xác nhận đã nhận tiền"}</Dialog.Title>
            <Dialog.Description>Vui lòng kiểm tra khoản tiền thực tế đã nhận trước khi xác nhận.</Dialog.Description></div>
          <Dialog.Close asChild><button type="button" className="admin-product-dialog-close" aria-label="Đóng xác nhận nhận tiền" disabled={receive.isPending}><X size={20} aria-hidden="true" /></button></Dialog.Close>
        </header>
        <div className="order-receipt-dialog-body">
          <dl><div><dt>Đơn hàng</dt><dd>{orderCode}</dd></div>
            <div><dt>Số tiền đã nhận đủ</dt><dd className="order-receipt-amount">{confirmation && money(confirmation.payment.amount)}</dd></div></dl>
          <p>{confirmation?.cancelled ? "Tiền nhận được sẽ chuyển sang chờ hoàn cho khách. Đơn hàng vẫn giữ trạng thái đã hủy." : "Bạn xác nhận cửa hàng đã nhận đủ số tiền trên cho đơn hàng này?"}</p>
          {confirmationStale && <p role="alert">Thông tin thanh toán đã thay đổi. Hãy đóng hộp thoại và kiểm tra lại trước khi xác nhận.</p>}
          {receive.error && <p role="alert">{receive.error.message}</p>}
        </div>
        <footer className="order-receipt-dialog-actions">
          <Dialog.Close asChild><Button variant="outline" disabled={receive.isPending}>Hủy</Button></Dialog.Close>
          <Button variant="cobalt" disabled={receive.isPending || payment.isFetching || !canReceive || confirmationStale || !confirmation}
            onClick={() => { if (confirmation) receive.mutate(confirmation); }}>
            {receive.isPending ? "Đang xác nhận…" : confirmation?.cancelled ? "Xác nhận để hoàn lại" : "Xác nhận đã nhận tiền"}
          </Button>
        </footer>
      </Dialog.Content>
    </Dialog.Portal>
  </Dialog.Root>;
}
