import { useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import { dateTime, money, paymentNames } from "@/services/order-api";
import { OrderStatusBadge } from "@/components/store/order-presentation";
type Payment = { id: number; amount: string; method: "COD" | "BANK_QR"; status: string; version: number; reference: string; dueAt: string | null };
type Refund = { id: number | string; amount: string; status: string; reason: string; reference: string | null };
type Qr = { qrImageUrl: string; bankName: string; accountNumber: string; accountHolder: string; transferContent: string; note: string };
export function RefundReceipt({ refund, refresh }: { refund: Refund; refresh: () => void }) {
  const [reference, setReference] = useState("");
  const mutation = useMutation({ mutationFn: () => json("/payments/refund/" + refund.id + "/confirm?reference=" + encodeURIComponent(reference.trim()), {}), onSuccess: refresh, onError: refresh });
  return <form className="order-action-form" onSubmit={e => { e.preventDefault(); mutation.mutate(); }}>
    <label className="field flex-1">Mã chứng từ đã hoàn tiền<input required maxLength={140} value={reference} onChange={e => setReference(e.target.value)} /></label>
    <Button type="submit" disabled={mutation.isPending || !reference.trim()}>Xác nhận đã hoàn {money(refund.amount)}</Button>
    {mutation.error && <p role="alert">{mutation.error.message}</p>}
  </form>;
}
export function OrderPayment({ orderId, admin, cancelled }: { orderId: string; admin: boolean; cancelled: boolean }) {
  const client = useQueryClient(), [receipt, setReceipt] = useState(""), [amount, setAmount] = useState("");
  const payment = useQuery({
    queryKey: ["payment", orderId],
    queryFn: () => apiRequest<Payment>("/payments/order/" + orderId),
    refetchInterval: query => {
      const current = query.state.data;
      return current?.method === "BANK_QR" && current.status === "UNPAID" && !cancelled ? 3000 : false;
    },
  });
  const p = payment.data;
  const prevStatus = useRef<string | undefined>(undefined);
  const refunds = useQuery({ queryKey: ["refunds", p?.id], queryFn: () => apiRequest<Refund[]>("/payments/" + p!.id + "/refunds"), enabled: !!p });
  const qr = useQuery({ queryKey: ["qr", p?.id, p?.version], queryFn: () => apiRequest<Qr>("/payments/" + p!.id + "/qr-info"), enabled: !!p && p.method === "BANK_QR" && p.status === "UNPAID" && !cancelled, retry: false });
  const refresh = () => {
    void client.invalidateQueries({ queryKey: ["payment", orderId] });
    void client.invalidateQueries({ queryKey: ["refunds"] });
    void client.invalidateQueries({ queryKey: ["orders"] });
  };
  useEffect(() => {
    if (prevStatus.current === "UNPAID" && p?.status && p.status !== "UNPAID") {
      void client.invalidateQueries({ queryKey: ["orders"] });
      void client.invalidateQueries({ queryKey: ["refunds"] });
    }
    prevStatus.current = p?.status;
  }, [client, p?.status]);
  const receive = useMutation({ mutationFn: () => json("/payments/" + p!.id + (cancelled ? "/late-receipt" : "/confirm"),
    { amount, reference: receipt.trim(), version: p!.version, expectedReference: p!.reference }), onSuccess: refresh, onError: refresh });
  if (payment.isPending) return <p role="status">Đang tải thanh toán…</p>;
  if (payment.error) return <p role="alert">{payment.error.message} <Button onClick={() => void payment.refetch()}>Thử lại</Button></p>;
  if (!p) return null;
  const canReceive = admin && (p.status === "UNPAID" && !cancelled || p.status === "CANCELLED" && cancelled && p.method === "BANK_QR");
  return <section className="order-payment" aria-label="Thanh toán và hoàn tiền">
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
        <p className="text-xs text-black/60">Hệ thống tự động kiểm tra giao dịch mỗi vài giây sau khi bạn chuyển khoản.</p>
        <Button variant="outline" onClick={() => void payment.refetch()}>Kiểm tra trạng thái thanh toán</Button></div>
    </div>}
    {canReceive && <form className="grid gap-3" onSubmit={e => { e.preventDefault(); receive.mutate(); }}>
      <h4 className="font-bold">{cancelled ? "Ghi nhận tiền đến sau khi hủy đơn" : "Đối soát khoản đã nhận"}</h4>
      <p>Mã tham chiếu hiện tại: {p.reference}. Chỉ xác nhận sau khi đã kiểm tra chứng từ thực nhận.</p>
      {cancelled && <p>Khoản tiền sẽ chuyển sang chờ hoàn. Đơn hàng và tồn kho giữ trạng thái đã hủy.</p>}
      <label className="field">Số tiền thực nhận (VND)<input required type="number" min={1} step={1} value={amount} onChange={e => setAmount(e.target.value)} /></label>
      <label className="field">Mã giao dịch hoặc biên lai<input required maxLength={140} value={receipt} onChange={e => setReceipt(e.target.value)} /></label>
      <Button type="submit" disabled={receive.isPending || !receipt.trim() || !amount}>{cancelled ? "Ghi nhận để hoàn tiền" : "Xác nhận đã thu tiền"}</Button>
    </form>}
    {receive.error && <p role="alert">{receive.error.message}</p>}
    {refunds.error && <p role="alert">{refunds.error.message}</p>}
    {refunds.data?.map(r => <div key={r.id} className="border-t pt-3 grid gap-3"><p>Hoàn tiền #{r.id}: {money(r.amount)} · {r.status === "PENDING" ? "Chờ hoàn" : r.status === "COMPLETED" ? "Đã hoàn" : "Thất bại"}</p>
      <p>{r.reason}</p>{r.reference && <p>Chứng từ: {r.reference}</p>}{admin && r.status === "PENDING" && <RefundReceipt refund={r} refresh={refresh} />}</div>)}
  </section>;
}
