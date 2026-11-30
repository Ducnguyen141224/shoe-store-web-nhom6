import { useCallback, useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { AlertCircle, CheckCircle2, Clock3, Wallet } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import { dateTime, money, parseUtcMs, paymentNames } from "@/services/order-api";
import { RefundBankAccountForm, RefundBankDetails } from "@/components/store/refund-bank-account";
import { useAuth } from "@/components/store/auth-provider";
import type { RefundSummary } from "@/services/refunds";
import { OrderStatusBadge } from "@/components/store/order-presentation";
type Payment = { id: number; amount: string; method: "COD" | "BANK_QR"; status: string; version: number; reference: string; dueAt: string | null };
type Refund = RefundSummary;
type Qr = { qrImageUrl: string; bankName: string; accountNumber: string; accountHolder: string; transferContent: string; note: string };
type NoticeState = { id: number; message: string; type: "success" | "error" } | null;
function formatCountdown(remainingMs: number) {
  const totalSeconds = Math.max(0, Math.floor(remainingMs / 1000));
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return String(minutes).padStart(2, "0") + ":" + String(seconds).padStart(2, "0");
}
export function RefundReceipt({ refund, refresh, onNotify, showBankDetails = true }: { refund: Refund; refresh: () => void; showBankDetails?: boolean; onNotify?: (msg: string, type: "success" | "error") => void }) {
  const [reference, setReference] = useState("");
  const [notice, setNotice] = useState<NoticeState>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify = (message: string, type: "success" | "error") => {
    if (onNotify) onNotify(message, type);
    else setNotice({ id: ++noticeId.current, message, type });
  };
  const mutation = useMutation({
    mutationFn: () => json("/payments/refund/" + refund.id + "/confirm?" + new URLSearchParams({ reference: reference.trim(), version: String(refund.version) }), {}),
    onSuccess: () => {
      setReference("");
      notify(`Đã xác nhận hoàn ${money(refund.amount)}.`, "success");
      refresh();
    },
    onError: error => {
      notify(error.message, "error");
      refresh();
    }
  });
  return <>{notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}{showBankDetails && <RefundBankDetails refund={refund} />}<form className="order-action-form" onSubmit={e => { e.preventDefault(); mutation.mutate(); }}>
    <label className="field flex-1">Mã chứng từ đã hoàn tiền<input required maxLength={140} placeholder="VD: FT-HOAN-12345" value={reference} onChange={e => setReference(e.target.value)} /></label>
    <Button type="submit" disabled={mutation.isPending || !reference.trim() || !refund.bankAccount}>Xác nhận đã hoàn {money(refund.amount)}</Button>
    {mutation.error && <p role="alert">{mutation.error.message}</p>}
  </form></>;
}
export function OrderPayment({ orderId, admin, cancelled }: { orderId: string; admin: boolean; cancelled: boolean }) {
  const { user } = useAuth();
  const client = useQueryClient(), [receipt, setReceipt] = useState(""), [amountDraft, setAmount] = useState<string | null>(null);
  const [nowMs, setNowMs] = useState(() => Date.now());
  const [notice, setNotice] = useState<NoticeState>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify = useCallback((message: string, type: "success" | "error") => {
    setNotice({ id: ++noticeId.current, message, type });
  }, []);
  const payment = useQuery({
    queryKey: ["payment", orderId],
    queryFn: () => apiRequest<Payment>("/payments/order/" + orderId),
    refetchInterval: query => {
      const current = query.state.data;
      if (current?.method !== "BANK_QR" || current.status !== "UNPAID" || cancelled) return false;
      const dueMs = current.dueAt ? parseUtcMs(current.dueAt) : Number.NaN;
      if (Number.isFinite(dueMs) && dueMs - Date.now() <= 5000) return 1000;
      return 3000;
    },
  });
  const p = payment.data;
  const amount = amountDraft ?? p?.amount ?? "";
  const prevStatus = useRef<string | undefined>(undefined);
  const dueMs = p?.dueAt ? parseUtcMs(p.dueAt) : Number.NaN;
  const hasDue = p?.method === "BANK_QR" && Number.isFinite(dueMs);
  const remainingMs = hasDue ? Math.max(0, dueMs - nowMs) : null;
  const isQrExpired = hasDue && remainingMs !== null && remainingMs <= 0;
  const waitingQr = !!p && p.method === "BANK_QR" && p.status === "UNPAID" && !cancelled;

  useEffect(() => {
    if (!waitingQr || !hasDue) return;
    const timer = window.setInterval(() => setNowMs(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [waitingQr, hasDue, p?.dueAt]);

  const refunds = useQuery({ queryKey: ["refunds", p?.id], queryFn: () => apiRequest<Refund[]>("/payments/" + p!.id + "/refunds"), enabled: !!p });
  const qr = useQuery({
    queryKey: ["qr", p?.id, p?.version],
    queryFn: () => apiRequest<Qr>("/payments/" + p!.id + "/qr-info"),
    enabled: waitingQr && !isQrExpired,
    retry: false
  });
  const refresh = () => {
    void client.invalidateQueries({ queryKey: ["payment", orderId] });
    void client.invalidateQueries({ queryKey: ["refunds"] });
    void client.invalidateQueries({ queryKey: ["orders"] });
  };
  useEffect(() => {
    if (prevStatus.current === "UNPAID" && p?.status && p.status !== "UNPAID") {
      void client.invalidateQueries({ queryKey: ["orders"] });
      void client.invalidateQueries({ queryKey: ["refunds"] });
      if (p.status === "PAID") {
        notify(`Đã xác nhận thanh toán thành công (${money(p.amount)}).`, "success");
      } else if (p.status === "CANCELLED" && !admin && p.method === "BANK_QR") {
        notify("Thanh toán không thành công: mã QR đã hết hạn hoặc đơn hàng đã hủy.", "error");
      }
    } else if (prevStatus.current === "REFUND_PENDING" && p?.status === "REFUNDED") {
      notify(`Khoản hoàn ${money(p.amount)} đã được xử lý xong.`, "success");
    }
    prevStatus.current = p?.status;
  }, [admin, client, p?.status, p?.amount, p?.method, notify]);
  const receive = useMutation({
    mutationFn: () => json("/payments/" + p!.id + (cancelled ? "/late-receipt" : "/confirm"),
      { amount, reference: receipt.trim(), version: p!.version, expectedReference: p!.reference }),
    onSuccess: () => {
      setReceipt("");
      notify(cancelled ? "Đã ghi nhận tiền đến muộn vào danh sách chờ hoàn." : `Đã xác nhận thu ${money(amount || p!.amount)} (${p!.method === "COD" ? "COD" : "QR"}).`, "success");
      refresh();
    },
    onError: error => {
      notify(error.message, "error");
      refresh();
    }
  });
  if (payment.isPending) return <p role="status">Đang tải thanh toán…</p>;
  if (payment.error) return <p role="alert">{payment.error.message} <Button onClick={() => void payment.refetch()}>Thử lại</Button></p>;
  if (!p) return null;
  const canReceive = admin && (p.status === "UNPAID" && !cancelled || p.status === "CANCELLED" && cancelled && p.method === "BANK_QR");
  const isUrgent = remainingMs !== null && remainingMs > 0 && remainingMs <= 120_000;
  const paymentFailed = p.method === "BANK_QR" && (p.status === "CANCELLED" || (p.status === "UNPAID" && (cancelled || isQrExpired)));
  return <section className="order-payment" aria-label="Thanh toán và hoàn tiền">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <header className="ops-card-heading"><h3 className="font-bold text-xl">Thanh toán và hoàn tiền</h3><OrderStatusBadge status={p.status} label={paymentNames[p.status] ?? p.status} /></header>
    <p>{p.method === "COD" ? "Thanh toán khi nhận hàng (COD)" : "Chuyển khoản ngân hàng (VietQR)"} · <strong>{money(p.amount)}</strong></p>
    {p.method === "COD" && p.status === "UNPAID" && !cancelled && <div className="payment-status-banner" data-tone="info" role="status">
      <Wallet size={18} aria-hidden="true" />
      <div>
        <strong>{admin ? "Đơn COD chờ thu tiền khi giao" : "Thanh toán tiền mặt khi nhận hàng"}</strong>
        <p>{admin
          ? `Shipper thu ${money(p.amount)} khi giao hàng. Sau khi thu tiền, xác nhận ở khung đối soát bên dưới để mở nút hoàn thành đơn.`
          : `Vui lòng chuẩn bị sẵn ${money(p.amount)} tiền mặt để thanh toán cho nhân viên giao hàng khi nhận giày.`}</p>
      </div>
    </div>}
    {p.method === "COD" && p.status === "CANCELLED" && <div className="payment-failed-banner" role="alert">
      <AlertCircle size={18} aria-hidden="true" />
      <div>
        <strong>Giao dịch COD đã hủy</strong>
        <p>Đơn hàng đã hủy hoặc giao thất bại, không phát sinh thu tiền mặt.</p>
      </div>
    </div>}
    {p.status === "PAID" && <div className="payment-status-banner" data-tone="success" role="status">
      <CheckCircle2 size={18} aria-hidden="true" />
      <div>
        <strong>Đã thanh toán thành công · {money(p.amount)}</strong>
        <p>{p.method === "COD" ? "Cửa hàng đã đối soát xác nhận thu tiền mặt COD." : "Đã nhận tiền chuyển khoản ngân hàng cho đơn hàng."}</p>
      </div>
    </div>}
    {p.status === "REFUND_PENDING" && <div className="payment-status-banner" data-tone="waiting" role="status">
      <Clock3 size={18} aria-hidden="true" />
      <div>
        <strong>Đang chờ hoàn tiền · {money(p.amount)}</strong>
        <p>{admin ? "Đơn đã hủy/trả hàng sau khi thu tiền. Quản lý hoàn tiền và xác nhận chứng từ trong mục Hoàn tiền bên dưới." : "Cửa hàng đã tiếp nhận yêu cầu hoàn lại khoản tiền bạn đã thanh toán và đang xử lý chuyển hoàn."}</p>
      </div>
    </div>}
    {p.status === "REFUNDED" && <div className="payment-status-banner" data-tone="success" role="status">
      <CheckCircle2 size={18} aria-hidden="true" />
      <div>
        <strong>Đã hoàn tiền · {money(p.amount)}</strong>
        <p>Khoản tiền của đơn hàng này đã được hoàn lại đầy đủ.</p>
      </div>
    </div>}
    {waitingQr && p.dueAt && remainingMs !== null && !isQrExpired && <div className="payment-countdown" data-urgent={isUrgent} role="status" aria-live="polite">
      <div className="payment-countdown-head">
        <span className="payment-countdown-label"><Clock3 size={16} aria-hidden="true" /> Thời gian giữ mã QR còn lại</span>
        <strong className="payment-countdown-clock">{formatCountdown(remainingMs)}</strong>
      </div>
      <p>Hạn chuyển khoản: {dateTime(p.dueAt)}. Sau thời gian này, đơn chưa thanh toán sẽ tự động hủy.</p>
    </div>}
    {paymentFailed && <div className="payment-failed-banner" role="alert">
      <AlertCircle size={18} aria-hidden="true" />
      <div>
        <strong>Thanh toán không thành công</strong>
        <p>{p.status === "UNPAID" && isQrExpired && !cancelled
          ? "Mã QR đã hết hạn 15 phút. Hệ thống đang tự động hủy đơn hàng và hoàn tồn kho."
          : hasDue && dueMs <= nowMs
            ? "Đã quá hạn thanh toán QR 15 phút nên đơn hàng đã tự động hủy."
            : "Giao dịch thanh toán QR đã bị hủy cùng với đơn hàng."}</p>
      </div>
    </div>}
    {qr.isFetching && !isQrExpired && <p role="status">Đang tải hướng dẫn chuyển khoản…</p>}
    {qr.error && !isQrExpired && <p role="alert">{qr.error.message} <Button variant="outline" onClick={() => void qr.refetch()}>Tải lại hướng dẫn</Button></p>}
    {qr.data && waitingQr && !isQrExpired && <div className="payment-qr-layout">
      <img src={qr.data.qrImageUrl} alt="Mã QR chuyển khoản cho đơn hàng" width={220} height={270} referrerPolicy="no-referrer" />
      <div className="space-y-2"><p>{qr.data.bankName} · {qr.data.accountNumber}</p><p>Chủ tài khoản: {qr.data.accountHolder}</p>
        <p>Số tiền: <strong>{money(p.amount)}</strong></p><p>Nội dung: <strong className="break-all">{qr.data.transferContent}</strong></p><p>{qr.data.note}</p>
        <p className="text-xs text-black/60">Hệ thống tự động kiểm tra giao dịch mỗi vài giây sau khi bạn chuyển khoản.</p>
        <Button variant="outline" onClick={() => void payment.refetch()}>Kiểm tra trạng thái thanh toán</Button></div>
    </div>}
    {canReceive && <form className="grid gap-3 border-t border-[var(--order-border)] pt-3" onSubmit={e => { e.preventDefault(); receive.mutate(); }}>
      <h4 className="font-bold">{cancelled ? "Ghi nhận tiền đến sau khi hủy đơn" : p.method === "COD" ? "Đối soát xác nhận đã thu tiền mặt COD" : "Đối soát khoản đã nhận"}</h4>
      <p>Mã tham chiếu hiện tại: <strong>{p.reference}</strong>. Chỉ xác nhận sau khi đã kiểm tra chứng từ/phiếu thu thực tế.</p>
      {cancelled && <p>Khoản tiền sẽ chuyển sang chờ hoàn. Đơn hàng và tồn kho giữ trạng thái đã hủy.</p>}
      <label className="field">Số tiền thực nhận (VND)<input required type="number" min={1} step={1} value={amount} onChange={e => setAmount(e.target.value)} /></label>
      <label className="field">{p.method === "COD" ? "Mã phiếu thu / vận đơn COD" : "Mã giao dịch ngân hàng"}<input id={`payment-receipt-${orderId}`} required maxLength={140} placeholder={p.method === "COD" ? `VD: COD-${p.reference}` : "VD: MBFT123456"} value={receipt} onChange={e => setReceipt(e.target.value)} /></label>
      <div className="flex flex-wrap gap-2">
        <Button type="submit" disabled={receive.isPending || !receipt.trim() || !amount}>{receive.isPending ? "Đang xác nhận…" : cancelled ? "Ghi nhận để hoàn tiền" : p.method === "COD" ? `Xác nhận đã thu COD (${money(p.amount)})` : "Xác nhận đã thu tiền"}</Button>
        {!cancelled && p.method === "COD" && <Button type="button" variant="outline" onClick={() => { setAmount(p.amount); setReceipt(`COD-${p.reference}`); }}>Điền nhanh biên lai COD</Button>}
      </div>
    </form>}
    {receive.error && <p role="alert">{receive.error.message}</p>}
    {refunds.error && <p role="alert">{refunds.error.message}</p>}
    {refunds.data?.map(r => <div key={r.id} className="border-t pt-3 grid gap-3"><p>Hoàn tiền #{r.id}: {money(r.amount)} · {r.status === "PENDING" ? "Chờ hoàn" : r.status === "COMPLETED" ? "Đã hoàn" : "Thất bại"}</p>
      <p>{r.reason}</p>{r.reference && <p>Chứng từ: {r.reference}</p>}{admin && r.status === "PENDING" ? <RefundReceipt refund={r} refresh={refresh} /> : <RefundBankAccountForm key={r.id} refund={r} editable={user?.role === "CUSTOMER"} refresh={refresh} />}</div>)}
  </section>;
}
