import { useCallback, useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { AlertCircle, Check, CheckCircle2, Clock3, Copy, QrCode, RefreshCw, Wallet } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import { dateTime, money, parseUtcMs, paymentNames } from "@/services/order-api";
import { AdminRefundBankForm, RefundBankAccountForm, RefundBankDetails } from "@/components/store/refund-bank-account";
import { useAuth } from "@/components/store/auth-provider";
import type { RefundSummary } from "@/services/refunds";
import { OrderStatusBadge } from "@/components/store/order-presentation";

type Payment = {
  id: number; amount: string; method: "COD" | "BANK_QR"; status: string; version: number; reference: string;
  dueAt: string | null; cancelAfterAt: string | null;
  claimStatus: string | null; claimReference: string | null; claimNote: string | null;
  claimStaffNote: string | null; claimedAt: string | null;
};
type Refund = RefundSummary;
type Qr = { qrImageUrl: string; bankName: string; accountNumber: string; accountHolder: string; transferContent: string; note: string };
type NoticeState = { id: number; message: string; type: "success" | "error" } | null;

const CLAIM_REJECT_PRESETS = [
  "Chưa thấy giao dịch tương ứng trên sao kê ngân hàng.",
  "Số tiền hoặc nội dung chuyển khoản chưa khớp đơn hàng.",
  "Ngân hàng chưa ghi nhận tiền vào tài khoản cửa hàng."
];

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

export function OrderPayment({ orderId, orderVersion, orderStatus, admin, cancelled }: { orderId: string; orderVersion?: number; orderStatus?: string; admin: boolean; cancelled: boolean }) {
  const { user } = useAuth();
  const client = useQueryClient();
  const [receiptDraft, setReceipt] = useState<string | null>(null);
  const [amountDraft, setAmount] = useState<string | null>(null);
  const [nowMs, setNowMs] = useState(() => Date.now());
  const [notice, setNotice] = useState<NoticeState>(null);
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const [failedQrKey, setFailedQrKey] = useState<string | null>(null);
  const [qrImgSeed, setQrImgSeed] = useState(0);
  const [checkHint, setCheckHint] = useState<string | null>(null);
  const [claimOpen, setClaimOpen] = useState(false);
  const [claimRef, setClaimRef] = useState("");
  const [claimNote, setClaimNote] = useState("");
  const [confirmCod, setConfirmCod] = useState(false);
  const [rejectOpen, setRejectOpen] = useState(false);
  const [rejectNote, setRejectNote] = useState("");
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
      if (!current) return false;
      if (current.status === "REFUND_PENDING") return 5000;
      if (current.status === "UNPAID" && !cancelled && orderStatus === "SHIPPING") return 3000;
      if (current.method !== "BANK_QR" || current.status !== "UNPAID" || cancelled) return false;
      const dueMs = current.dueAt ? parseUtcMs(current.dueAt) : Number.NaN;
      if (Number.isFinite(dueMs) && dueMs - Date.now() <= 5000 && dueMs > Date.now()) return 1000;
      if (Number.isFinite(dueMs) && dueMs > Date.now()) return 3000;
      return 10000;
    },
    refetchIntervalInBackground: true,
  });

  const p = payment.data;
  const amount = amountDraft ?? p?.amount ?? "";
  const prevStatus = useRef<string | undefined>(undefined);
  const prevOrderSyncRef = useRef(`${orderStatus ?? ""}:${orderVersion ?? ""}`);
  useEffect(() => {
    const syncKey = `${orderStatus ?? ""}:${orderVersion ?? ""}`;
    if (prevOrderSyncRef.current !== syncKey) {
      prevOrderSyncRef.current = syncKey;
      void client.invalidateQueries({ queryKey: ["payment", orderId] });
      void client.invalidateQueries({ queryKey: ["refunds"] });
    }
  }, [client, orderId, orderStatus, orderVersion]);
  const dueMs = p?.dueAt ? parseUtcMs(p.dueAt) : Number.NaN;
  const holdMs = p?.cancelAfterAt ? parseUtcMs(p.cancelAfterAt) : dueMs;
  const hasDue = p?.method === "BANK_QR" && Number.isFinite(dueMs);
  const hasHold = p?.method === "BANK_QR" && Number.isFinite(holdMs);
  const remainingMs = hasDue ? Math.max(0, dueMs - nowMs) : null;
  const holdRemainingMs = hasHold ? Math.max(0, holdMs - nowMs) : remainingMs;
  const isQrExpired = hasDue && remainingMs !== null && remainingMs <= 0;
  const isHoldExpired = hasHold && holdRemainingMs !== null && holdRemainingMs <= 0;
  const waitingQr = !!p && p.method === "BANK_QR" && p.status === "UNPAID" && !cancelled;
  const qrKey = `${p?.dueAt ?? ""}:${p?.reference ?? ""}:${qrImgSeed}`;
  const qrImgFailed = failedQrKey === qrKey;
  const defaultReceipt = admin && p?.claimStatus === "REPORTED" && p.claimReference ? p.claimReference : "";
  const receipt = receiptDraft ?? defaultReceipt;

  useEffect(() => {
    if (!waitingQr || isHoldExpired) return;
    const timer = window.setInterval(() => setNowMs(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [waitingQr, isHoldExpired, p?.dueAt, p?.cancelAfterAt]);

  const refunds = useQuery({ queryKey: ["refunds", p?.id], queryFn: () => apiRequest<Refund[]>("/payments/" + p!.id + "/refunds"), enabled: !!p });
  const qr = useQuery({
    queryKey: ["qr", p?.id, p?.version, p?.dueAt],
    queryFn: () => apiRequest<Qr>("/payments/" + p!.id + "/qr-info"),
    enabled: waitingQr && !isQrExpired,
    retry: false
  });

  const refresh = () => {
    void client.invalidateQueries({ queryKey: ["payment", orderId] });
    void client.invalidateQueries({ queryKey: ["refunds"] });
    void client.invalidateQueries({ queryKey: ["orders"] });
    void client.invalidateQueries({ queryKey: ["after-sales"] });
  };

  useEffect(() => {
    if (prevStatus.current === "UNPAID" && p?.status && p.status !== "UNPAID") {
      setCheckHint(null);
      void client.invalidateQueries({ queryKey: ["orders"] });
      void client.invalidateQueries({ queryKey: ["refunds"] });
      void client.invalidateQueries({ queryKey: ["after-sales"] });
      if (p.status === "PAID") {
        notify(`Đã xác nhận thanh toán thành công (${money(p.amount)}).`, "success");
      } else if (p.status === "CANCELLED" && !admin && p.method === "BANK_QR") {
        notify("Thanh toán không thành công: đơn hàng đã quá hạn thanh toán QR và tự động hủy.", "error");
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
      setReceipt(null);
      setRejectOpen(false);
      setRejectNote("");
      notify(cancelled ? "Đã ghi nhận tiền đến muộn vào danh sách chờ hoàn." : `Đã xác nhận thu ${money(amount || p!.amount)} (${p!.method === "COD" ? "COD" : "QR"}).`, "success");
      refresh();
    },
    onError: error => {
      notify(error.message, "error");
      refresh();
    }
  });

  const refreshQrMutation = useMutation({
    mutationFn: () => json<Payment>(`/me/orders/${orderId}/refresh-qr`, {}),
    onSuccess: () => {
      setCheckHint(null);
      setFailedQrKey(null);
      setQrImgSeed(s => s + 1);
      notify("Đã tạo lại phiên mã QR 15 phút mới.", "success");
      refresh();
    },
    onError: error => { notify(error.message, "error"); refresh(); }
  });

  const switchToCodMutation = useMutation({
    mutationFn: () => json(`/me/orders/${orderId}/switch-to-cod`, { version: orderVersion }),
    onSuccess: () => {
      setConfirmCod(false);
      setClaimOpen(false);
      setCheckHint(null);
      notify("Đã chuyển đơn hàng sang thanh toán khi nhận hàng (COD).", "success");
      refresh();
    },
    onError: error => { setConfirmCod(false); notify(error.message, "error"); refresh(); }
  });

  const submitClaimMutation = useMutation({
    mutationFn: () => json<Payment>(`/me/orders/${orderId}/payment-claim`, { reference: claimRef.trim(), note: claimNote.trim() }),
    onSuccess: () => {
      setClaimOpen(false);
      setClaimRef("");
      setClaimNote("");
      setCheckHint(null);
      notify("Đã gửi báo chuyển khoản. Quản trị viên sẽ kiểm tra sao kê và xác nhận đơn cho bạn.", "success");
      refresh();
    },
    onError: error => { notify(error.message, "error"); refresh(); }
  });

  const rejectClaimMutation = useMutation({
    mutationFn: () => json<Payment>(`/payments/${p!.id}/reject-claim`, { note: rejectNote.trim(), version: p!.version }),
    onSuccess: () => {
      setRejectOpen(false);
      setRejectNote("");
      notify("Đã từ chối khiếu nại thanh toán QR và thông báo cho khách.", "success");
      refresh();
    },
    onError: error => { notify(error.message, "error"); refresh(); }
  });

  const copyValue = async (key: string, value: string) => {
    try {
      await navigator.clipboard.writeText(value);
    } catch {
      const textarea = document.createElement("textarea");
      textarea.value = value;
      textarea.style.position = "fixed";
      textarea.style.opacity = "0";
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand("copy");
      document.body.removeChild(textarea);
    }
    setCopiedKey(key);
    window.setTimeout(() => setCopiedKey(current => current === key ? null : current), 2000);
  };

  const handleManualCheck = async () => {
    setCheckHint(null);
    const res = await payment.refetch();
    if (res.data?.status === "UNPAID") {
      setCheckHint("Chưa ghi nhận giao dịch mới. Nếu bạn đã chuyển khoản, vui lòng KHÔNG chuyển lại lần 2 — bấm \"Tôi đã chuyển khoản\" bên dưới hoặc đợi hệ thống tự đối soát.");
    }
  };

  if (payment.isPending) return <p role="status">Đang tải thanh toán…</p>;
  if (payment.error) return <p role="alert">{payment.error.message} <Button onClick={() => void payment.refetch()}>Thử lại</Button></p>;
  if (!p) return null;

  const canReceive = admin && (p.status === "UNPAID" && !cancelled || p.status === "CANCELLED" && cancelled && p.method === "BANK_QR");
  const isUrgent = remainingMs !== null && remainingMs > 0 && remainingMs <= 120_000;
  const paymentFailed = p.method === "BANK_QR" && (p.status === "CANCELLED" || (p.status === "UNPAID" && (cancelled || isHoldExpired)));
  const canCustomerActOnQr = !admin && user?.role === "CUSTOMER" && waitingQr && !isHoldExpired && orderStatus === "PENDING_CONFIRMATION";
  const isClaimReported = p.claimStatus === "REPORTED";
  const isClaimRejected = p.claimStatus === "REJECTED";

  return <section className="order-payment" aria-label="Thanh toán và hoàn tiền">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <ConfirmActionDialog
      open={confirmCod}
      onOpenChange={open => { if (!switchToCodMutation.isPending) setConfirmCod(open); }}
      busy={switchToCodMutation.isPending}
      eyebrow="ĐỔI PHƯƠNG THỨC THANH TOÁN"
      title="Đổi sang thanh toán khi nhận hàng (COD)?"
      description="Chỉ thực hiện khi bạn CHƯA chuyển khoản cho đơn hàng này. Mã đơn, sản phẩm và khuyến mãi sẽ được giữ nguyên."
      details={[{ label: "Số tiền COD", value: money(p.amount) }]}
      effect="Hệ thống sẽ đóng mã QR hiện tại và chuyển đơn sang thu tiền mặt khi giao hàng."
      confirmLabel="Xác nhận đổi sang COD"
      onConfirm={() => switchToCodMutation.mutate()}
    />
    <header className="ops-card-heading"><h3 className="font-bold text-xl">Thanh toán và hoàn tiền</h3><OrderStatusBadge status={p.status} label={paymentNames[p.status] ?? p.status} /></header>
    <p>{p.method === "COD" ? "Thanh toán khi nhận hàng (COD)" : "Chuyển khoản ngân hàng (VietQR)"} · <strong>{money(p.amount)}</strong></p>
    {p.method === "COD" && p.status === "UNPAID" && !cancelled && <div className="payment-status-banner" data-tone="info" role="status">
      <Wallet size={18} aria-hidden="true" />
      <div>
        <strong>{admin ? "Đơn COD chờ thu tiền khi giao" : "Thanh toán tiền mặt khi nhận hàng"}</strong>
        <p>{admin
          ? `Shipper thu ${money(p.amount)} khi giao hàng. Sau khi thu tiền, Quản trị viên xác nhận ở khung đối soát để chốt hoàn thành.`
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
    {p.status === "PARTIALLY_REFUNDED" && <div className="payment-status-banner" data-tone="info" role="status">
      <CheckCircle2 size={18} aria-hidden="true" />
      <div>
        <strong>Đã hoàn tiền một phần</strong>
        <p>Một phần sản phẩm trong đơn đã được hoàn tiền. Xem chi tiết các khoản hoàn và chứng từ bên dưới.</p>
      </div>
    </div>}
    {p.status === "REFUNDED" && <div className="payment-status-banner" data-tone="success" role="status">
      <CheckCircle2 size={18} aria-hidden="true" />
      <div>
        <strong>Đã hoàn tiền · {money(p.amount)}</strong>
        <p>Khoản tiền của đơn hàng này đã được hoàn lại đầy đủ.</p>
      </div>
    </div>}
    {waitingQr && isClaimReported && <div className="payment-status-banner" data-tone="waiting" role="status">
      <AlertCircle size={18} aria-hidden="true" />
      <div>
        <strong>{admin ? "Khách báo đã chuyển khoản · Chờ đối soát ngân hàng" : "Đã gửi khiếu nại thanh toán — Đang chờ cửa hàng kiểm tra"}</strong>
        <p>Nội dung khách gửi: {p.claimNote}{p.claimReference ? ` · Mã GD: ${p.claimReference}` : ""}{p.claimedAt ? ` (${dateTime(p.claimedAt)})` : ""}.</p>
      </div>
    </div>}
    {waitingQr && isClaimRejected && <div className="payment-failed-banner" role="alert">
      <AlertCircle size={18} aria-hidden="true" />
      <div>
        <strong>Khiếu nại chuyển khoản trước đó chưa được xác nhận</strong>
        <p>Phản hồi từ cửa hàng: {p.claimStaffNote || "Chưa ghi nhận tiền vào tài khoản."} Bạn có thể tạo lại mã QR, gửi khiếu nại kèm mã GD chính xác hoặc đổi sang COD.</p>
      </div>
    </div>}
    {waitingQr && p.dueAt && remainingMs !== null && !isQrExpired && <div className="payment-countdown" data-urgent={isUrgent} role="status" aria-live="polite">
      <div className="payment-countdown-head">
        <span className="payment-countdown-label"><Clock3 size={16} aria-hidden="true" /> Thời gian giữ mã QR còn lại</span>
        <strong className="payment-countdown-clock">{formatCountdown(remainingMs)}</strong>
      </div>
      <p>Phiên mã QR hiệu lực đến {dateTime(p.dueAt)}.{p.cancelAfterAt ? ` Đơn hàng được giữ chờ thanh toán tối đa đến ${dateTime(p.cancelAfterAt)}.` : ""}</p>
    </div>}
    {waitingQr && isQrExpired && !isHoldExpired && <div className="payment-status-banner" data-tone="waiting" role="status">
      <Clock3 size={18} aria-hidden="true" />
      <div>
        <strong>Phiên mã QR 15 phút đã đóng · Đơn hàng vẫn được giữ{p.cancelAfterAt ? ` đến ${dateTime(p.cancelAfterAt)}` : ""}</strong>
        <p>Nếu bạn đã chuyển khoản nhưng hệ thống chưa tự xác nhận, hãy bấm <strong>Tôi đã chuyển khoản</strong> để Admin kiểm tra sao kê và duyệt đơn. Hoặc tạo lại mã QR mới / đổi sang COD nếu bạn chưa chuyển tiền.</p>
      </div>
    </div>}
    {paymentFailed && <div className="payment-failed-banner" role="alert">
      <AlertCircle size={18} aria-hidden="true" />
      <div>
        <strong>Thanh toán không thành công</strong>
        <p>{p.status === "UNPAID" && isHoldExpired && !cancelled
          ? "Đơn hàng đã quá hạn chờ thanh toán 24 giờ. Hệ thống đang tự động hủy đơn hàng và hoàn tồn kho."
          : hasHold && holdMs <= nowMs
            ? "Đã quá hạn giữ đơn chờ thanh toán QR 24 giờ nên đơn hàng đã tự động hủy."
            : "Giao dịch thanh toán QR đã bị hủy cùng với đơn hàng."}</p>
      </div>
    </div>}
    {qr.isFetching && !isQrExpired && <p role="status">Đang tải hướng dẫn chuyển khoản…</p>}
    {qr.error && !isQrExpired && <p role="alert">{qr.error.message} <Button variant="outline" onClick={() => void qr.refetch()}>Tải lại hướng dẫn</Button></p>}
    {qr.data && waitingQr && !isQrExpired && <div className="payment-qr-layout">
      {qrImgFailed ? <div className="payment-qr-fallback" role="status">
        <QrCode size={28} aria-hidden="true" />
        <strong>Không tải được ảnh mã QR</strong>
        <p>Bạn vẫn có thể chuyển khoản thủ công theo đúng thông tin bên cạnh hoặc bấm tải lại ảnh QR.</p>
        <Button type="button" variant="outline" size="sm" onClick={() => { setFailedQrKey(null); setQrImgSeed(s => s + 1); }}><RefreshCw size={14} aria-hidden="true" />Tải lại ảnh QR</Button>
      </div> : <img src={`${qr.data.qrImageUrl}&_r=${qrImgSeed}`} alt="Mã QR chuyển khoản cho đơn hàng" width={220} height={270} referrerPolicy="no-referrer" onError={() => setFailedQrKey(qrKey)} />}
      <div className="space-y-2">
        <p>{qr.data.bankName}</p>
        <div className="payment-copy-row"><span>Số tài khoản: <strong>{qr.data.accountNumber}</strong></span><button type="button" className="payment-copy-btn" onClick={() => void copyValue("account", qr.data.accountNumber)}>{copiedKey === "account" ? <><Check size={13} aria-hidden="true" />Đã chép</> : <><Copy size={13} aria-hidden="true" />Sao chép</>}</button></div>
        <p>Chủ tài khoản: {qr.data.accountHolder}</p>
        <div className="payment-copy-row"><span>Số tiền: <strong>{money(p.amount)}</strong></span><button type="button" className="payment-copy-btn" onClick={() => void copyValue("amount", p.amount)}>{copiedKey === "amount" ? <><Check size={13} aria-hidden="true" />Đã chép</> : <><Copy size={13} aria-hidden="true" />Sao chép</>}</button></div>
        <div className="payment-copy-row"><span>Nội dung: <strong className="break-all">{qr.data.transferContent}</strong></span><button type="button" className="payment-copy-btn" onClick={() => void copyValue("content", qr.data.transferContent)}>{copiedKey === "content" ? <><Check size={13} aria-hidden="true" />Đã chép</> : <><Copy size={13} aria-hidden="true" />Sao chép</>}</button></div>
        <p>{qr.data.note}</p>
        <p className="text-xs text-black/60">Hệ thống tự động kiểm tra giao dịch mỗi vài giây sau khi bạn chuyển khoản.</p>
        <div className="payment-qr-actions">
          <Button variant="outline" disabled={payment.isFetching} onClick={() => void handleManualCheck()}>{payment.isFetching ? "Đang kiểm tra…" : "Kiểm tra trạng thái thanh toán"}</Button>
        </div>
        {checkHint && <p className="order-guidance" role="status">{checkHint}</p>}
      </div>
    </div>}
    {canCustomerActOnQr && <div className="grid gap-3 border-t border-[var(--order-border)] pt-3">
      <div className="order-action-buttons">
        {!isClaimReported && <Button variant={isQrExpired ? "primary" : "outline"} disabled={submitClaimMutation.isPending} onClick={() => setClaimOpen(!claimOpen)}>
          {claimOpen ? "Đóng form khiếu nại" : "Tôi đã chuyển khoản — Khiếu nại / Báo kiểm tra"}
        </Button>}
        {isQrExpired && <Button variant="outline" disabled={refreshQrMutation.isPending} onClick={() => refreshQrMutation.mutate()}>
          <RefreshCw size={15} aria-hidden="true" />{refreshQrMutation.isPending ? "Đang tạo QR…" : "Tạo lại mã QR (15 phút)"}
        </Button>}
        {orderVersion !== undefined && <Button variant="outline" disabled={switchToCodMutation.isPending || isClaimReported} title={isClaimReported ? "Đơn đang chờ kiểm tra chuyển khoản đã báo" : undefined} onClick={() => setConfirmCod(true)}>
          Đổi sang thanh toán khi nhận hàng (COD)
        </Button>}
      </div>
      {claimOpen && <form className="payment-claim-form" onSubmit={e => { e.preventDefault(); submitClaimMutation.mutate(); }}>
        <p className="text-sm">Nếu bạn đã chuyển khoản thành công trên app ngân hàng nhưng đơn chưa tự xác nhận, hãy gửi thông tin để cửa hàng kiểm tra sao kê và xác nhận đơn cho bạn.</p>
        <label className="field">Mã giao dịch ngân hàng (không bắt buộc)<input maxLength={140} placeholder="VD: FT251201888999" value={claimRef} onChange={e => setClaimRef(e.target.value)} /></label>
        <label className="field">Nội dung / thời điểm đã chuyển khoản <span aria-hidden="true">*</span><textarea required minLength={4} maxLength={500} rows={2} placeholder="VD: Đã chuyển 1.220.000đ từ Vietcombank lúc 18:30 nhưng chưa thấy đơn xác nhận" value={claimNote} onChange={e => setClaimNote(e.target.value)} /></label>
        <div className="order-action-buttons">
          <Button type="submit" disabled={submitClaimMutation.isPending || claimNote.trim().length < 4}>{submitClaimMutation.isPending ? "Đang gửi…" : "Gửi báo chuyển khoản cho cửa hàng"}</Button>
          <Button type="button" variant="outline" disabled={submitClaimMutation.isPending} onClick={() => setClaimOpen(false)}>Đóng</Button>
        </div>
        {submitClaimMutation.error && <p role="alert">{submitClaimMutation.error.message}</p>}
      </form>}
    </div>}
    {canReceive && <form className="grid gap-3 border-t border-[var(--order-border)] pt-3" onSubmit={e => { e.preventDefault(); receive.mutate(); }}>
      <h4 className="font-bold">{cancelled ? "Ghi nhận tiền đến sau khi hủy đơn" : p.method === "COD" ? "Đối soát xác nhận đã thu tiền mặt COD" : "Đối soát khoản đã nhận"}</h4>
      <p>Mã tham chiếu hiện tại: <strong>{p.reference}</strong>. Chỉ xác nhận sau khi đã kiểm tra chứng từ/phiếu thu thực tế.</p>
      {cancelled && <p>Khoản tiền sẽ chuyển sang chờ hoàn. Đơn hàng và tồn kho giữ trạng thái đã hủy.</p>}
      <label className="field">Số tiền thực nhận (VND)<input required type="number" min={1} step={1} value={amount} onChange={e => setAmount(e.target.value)} /></label>
      <label className="field">{p.method === "COD" ? "Mã phiếu thu / vận đơn COD" : "Mã giao dịch ngân hàng"}<input id={`payment-receipt-${orderId}`} required maxLength={140} placeholder={p.method === "COD" ? `VD: COD-${p.reference}` : "VD: MBFT123456"} value={receipt} onChange={e => setReceipt(e.target.value)} /></label>
      <div className="flex flex-wrap gap-2">
        <Button type="submit" disabled={receive.isPending || !receipt.trim() || !amount}>
          {receive.isPending ? "Đang xác nhận…" : cancelled ? "Ghi nhận để hoàn tiền" : p.method === "COD" ? `Xác nhận đã thu COD (${money(p.amount)})` : p.claimStatus === "REPORTED" || orderStatus === "PENDING_CONFIRMATION" ? "Xác nhận đã thu tiền & duyệt đơn" : "Xác nhận đã thu tiền"}
        </Button>
        {!cancelled && p.method === "COD" && <Button type="button" variant="outline" onClick={() => { setAmount(p.amount); setReceipt(`COD-${p.reference}`); }}>Điền nhanh biên lai COD</Button>}
        {!cancelled && isClaimReported && <Button type="button" variant="outline" onClick={() => setRejectOpen(!rejectOpen)}>Từ chối khiếu nại (Chưa nhận được tiền)</Button>}
      </div>
    </form>}
    {canReceive && !cancelled && isClaimReported && rejectOpen && <form className="payment-claim-form" onSubmit={e => { e.preventDefault(); rejectClaimMutation.mutate(); }}>
      <strong>Từ chối khiếu nại thanh toán QR</strong>
      <div className="order-reason-chips" aria-label="Gợi ý lý do từ chối">{CLAIM_REJECT_PRESETS.map(text => <button type="button" key={text} onClick={() => setRejectNote(text)}>{text}</button>)}</div>
      <label className="field">Lý do từ chối gửi cho khách <span aria-hidden="true">*</span><textarea required minLength={3} maxLength={500} rows={2} value={rejectNote} onChange={e => setRejectNote(e.target.value)} placeholder="Nhập kết quả kiểm tra sao kê ngân hàng…" /></label>
      <div className="order-action-buttons">
        <Button type="submit" variant="danger" disabled={rejectClaimMutation.isPending || rejectNote.trim().length < 3}>{rejectClaimMutation.isPending ? "Đang gửi…" : "Xác nhận từ chối khiếu nại"}</Button>
        <Button type="button" variant="outline" disabled={rejectClaimMutation.isPending} onClick={() => setRejectOpen(false)}>Đóng</Button>
      </div>
      {rejectClaimMutation.error && <p role="alert">{rejectClaimMutation.error.message}</p>}
    </form>}
    {receive.error && <p role="alert">{receive.error.message}</p>}
    {refunds.error && <p role="alert">{refunds.error.message}</p>}
    {refunds.data?.map(r => <div key={r.id} className="border-t pt-3 grid gap-3"><p>Hoàn tiền #{r.id}: {money(r.amount)} · {r.status === "PENDING" ? "Chờ hoàn" : r.status === "COMPLETED" ? "Đã hoàn" : "Thất bại"}</p>
      <p>{r.reason}</p>{r.reference && <p>Chứng từ: {r.reference}</p>}{admin && r.status === "PENDING" ? <>
        {!r.bankAccount && <AdminRefundBankForm refund={r} refresh={refresh} onNotify={notify} />}
        <RefundReceipt refund={r} refresh={refresh} onNotify={notify} />
      </> : <RefundBankAccountForm key={r.id} refund={r} editable={user?.role === "CUSTOMER"} refresh={refresh} />}</div>)}
  </section>;
}
