import { useId, useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { ActionNotice } from "@/components/ui/action-notice";
import { useAuth } from "@/components/store/auth-provider";
import { refundApi, VIETQR_BANKS, type RefundSummary } from "@/services/refunds";
import { dateTime } from "@/services/order-api";
import { ApiError } from "@/services/http";

export function BankNameField({
  id,
  name = "bankName",
  value,
  onChange,
  disabled,
  required = true,
  label = "Ngân hàng",
  errorId,
}: {
  id?: string;
  name?: string;
  value: string;
  onChange: (value: string) => void;
  disabled?: boolean;
  required?: boolean;
  label?: string;
  errorId?: string;
}) {
  const autoId = useId();
  const fieldId = id ?? autoId;
  const isKnown = value === "" || (VIETQR_BANKS as readonly string[]).includes(value);
  const [forceCustom, setForceCustom] = useState(false);
  const showCustom = forceCustom || (!isKnown && value !== "");
  return <div className="field">
    <label htmlFor={fieldId}>{label}</label>
    <select
      id={fieldId}
      name={showCustom ? `${name}-select` : name}
      value={showCustom ? "__OTHER__" : value}
      disabled={disabled}
      required={required && !showCustom}
      aria-describedby={errorId}
      onChange={e => {
        const next = e.target.value;
        if (next === "__OTHER__") {
          setForceCustom(true);
          if (isKnown) onChange("");
        } else {
          setForceCustom(false);
          onChange(next);
        }
      }}>
      <option value="">-- Chọn ngân hàng --</option>
      {VIETQR_BANKS.map(bank => <option key={bank} value={bank}>{bank}</option>)}
      <option value="__OTHER__">Ngân hàng khác (tự nhập)…</option>
    </select>
    {showCustom && <input
      name={name}
      type="text"
      required={required}
      minLength={2}
      maxLength={160}
      disabled={disabled}
      placeholder="Nhập tên ngân hàng (VD: VPBank, HSBC…)"
      value={value}
      onChange={e => onChange(e.target.value)}
    />}
  </div>;
}

export function RefundBankDetails({ refund }: { refund: RefundSummary }) {
  return <section className="refund-bank-details" aria-label={`Tài khoản nhận hoàn #${refund.id}`}>
    <h4>Tài khoản nhận hoàn</h4>
    {refund.bankAccount ? <><dl>
      <div><dt>Ngân hàng</dt><dd>{refund.bankAccount.bankName}</dd></div>
      <div><dt>Số tài khoản</dt><dd className="refund-account-number">{refund.bankAccount.accountNumber}</dd></div>
      <div><dt>Chủ tài khoản</dt><dd>{refund.bankAccount.accountHolder}</dd></div>
    </dl>{refund.bankAccount.updatedAt && <small>Cập nhật {dateTime(refund.bankAccount.updatedAt)}</small>}</>
      : <p>{refund.bankAccountProvided ? "Khách đã cung cấp tài khoản nhận hoàn. Quản lý được xem chi tiết để chuyển tiền." : refund.status === "PENDING" ? "Đang chờ khách cung cấp tài khoản ngân hàng nhận hoàn." : "Chưa lưu thông tin tài khoản nhận hoàn cho khoản này."}</p>}
  </section>;
}

export function AdminRefundBankForm({ refund, refresh, onNotify }: { refund: RefundSummary; refresh: () => void | Promise<void>; onNotify?: (msg: string, type: "success" | "error") => void }) {
  const id = useId();
  const [bankName, setBankName] = useState(refund.bankAccount?.bankName ?? "");
  const [accountNumber, setAccountNumber] = useState(refund.bankAccount?.accountNumber ?? "");
  const [accountHolder, setAccountHolder] = useState(refund.bankAccount?.accountHolder ?? "");
  const [open, setOpen] = useState(!refund.bankAccount);
  const [notice, setNotice] = useState<{ message: string; type: "success" | "error" } | null>(null);
  const mutation = useMutation({
    mutationFn: () => refundApi.adminSaveBankAccount(refund.id, { bankName, accountNumber, accountHolder, version: refund.version }),
    onSuccess: async () => {
      setOpen(false);
      if (onNotify) onNotify("Đã lưu tài khoản nhận hoàn cho khách.", "success");
      else setNotice({ message: "Đã lưu tài khoản nhận hoàn.", type: "success" });
      await refresh();
    },
    onError: error => {
      if (onNotify) onNotify(error.message, "error");
      else setNotice({ message: error.message, type: "error" });
    }
  });
  if (refund.status !== "PENDING") return null;
  if (!open) return <Button type="button" size="sm" variant="outline" onClick={() => setOpen(true)}>Nhập / sửa STK nhận hoàn hộ khách</Button>;
  return <form className="refund-bank-form" onSubmit={e => { e.preventDefault(); mutation.mutate(); }}>
    {notice && <ActionNotice message={notice.message} type={notice.type} onClose={() => setNotice(null)} />}
    <strong className="text-xs font-bold">Nhập hộ tài khoản ngân hàng nhận hoàn (khi đã liên hệ khách)</strong>
    <fieldset disabled={mutation.isPending}>
      <BankNameField id={id + "-bank"} value={bankName} onChange={setBankName} />
      <label className="field" htmlFor={id + "-number"}>Số tài khoản<input id={id + "-number"} required minLength={4} maxLength={40} pattern="[A-Za-z0-9]{4,40}" value={accountNumber} onChange={e => setAccountNumber(e.target.value.replace(/\s/g, ""))} placeholder="Nhập số tài khoản khách cung cấp" /></label>
      <label className="field" htmlFor={id + "-holder"}>Tên chủ tài khoản<input id={id + "-holder"} required minLength={2} maxLength={160} value={accountHolder} onChange={e => setAccountHolder(e.target.value)} placeholder="NGUYEN VAN A" /></label>
    </fieldset>
    {mutation.error && <p className="field-error" role="alert">{mutation.error.message}</p>}
    <div className="refund-bank-actions">
      <Button type="submit" size="sm" disabled={mutation.isPending || !bankName.trim() || !/^[A-Za-z0-9]{4,40}$/.test(accountNumber.trim()) || accountHolder.trim().length < 2}>
        {mutation.isPending ? "Đang lưu…" : "Lưu tài khoản nhận hoàn"}
      </Button>
      {refund.bankAccount && <Button type="button" size="sm" variant="outline" onClick={() => setOpen(false)}>Đóng</Button>}
    </div>
  </form>;
}

export function RefundBankAccountForm({ refund, editable, refresh }: { refund: RefundSummary; editable: boolean; refresh: () => void | Promise<void> }) {
  const { user } = useAuth();
  const id = useId();
  const initialValues = () => ({
    bankName: refund.bankAccount?.bankName ?? user?.refundBankName ?? "",
    accountNumber: refund.bankAccount?.accountNumber ?? user?.refundAccountNumber ?? "",
    accountHolder: refund.bankAccount?.accountHolder ?? user?.refundAccountHolder ?? "",
    version: refund.version,
  });
  const [values, setValues] = useState(initialValues);
  const [editing, setEditing] = useState(editable && refund.status === "PENDING" && !refund.bankAccountProvided);
  const [message, setMessage] = useState("");
  const mutation = useMutation({
    mutationFn: () => refundApi.saveBankAccount(refund.id, values),
    onSuccess: async () => { setEditing(false); setMessage("Đã lưu tài khoản nhận hoàn. Cửa hàng sẽ dùng thông tin này để hoàn khoản tiền trên."); await refresh(); },
    onError: refresh,
  });
  const canEdit = editable && refund.status === "PENDING";
  const stale = values.version !== refund.version;
  const start = () => { setValues(initialValues()); setEditing(true); setMessage(""); mutation.reset(); };
  return <div className="refund-bank-panel">
    <RefundBankDetails refund={refund} />
    {canEdit && !editing && <Button variant="outline" onClick={start}>{refund.bankAccountProvided ? "Thay đổi tài khoản nhận hoàn" : "Nhập tài khoản nhận hoàn"}</Button>}
    {canEdit && editing && <form className="refund-bank-form" aria-label={`Thông tin ngân hàng nhận hoàn #${refund.id}`} onSubmit={event => { event.preventDefault(); mutation.mutate(); }}>
      <p>Nhập tài khoản bạn muốn nhận tiền hoàn. Thông tin được lưu cho khoản hoàn này và tự động lưu làm mặc định cho hồ sơ nếu bạn chưa có.</p>
      <fieldset disabled={mutation.isPending}>
        <BankNameField id={id + "-bank"} value={values.bankName} onChange={bankName => setValues(previous => ({ ...previous, bankName }))} />
        <label className="field" htmlFor={id + "-number"}>Số tài khoản<input id={id + "-number"} name="accountNumber" required minLength={4} maxLength={40} pattern="[A-Za-z0-9]{4,40}" autoComplete="off" spellCheck={false} placeholder="Nhập số tài khoản nhận tiền" value={values.accountNumber} onChange={event => setValues(previous => ({ ...previous, accountNumber: event.target.value.replace(/\s/g, "") }))} /></label>
        <label className="field" htmlFor={id + "-holder"}>Tên chủ tài khoản<input id={id + "-holder"} name="accountHolder" required minLength={2} maxLength={160} autoComplete="off" placeholder="Tên đúng như thông tin ngân hàng" value={values.accountHolder} onChange={event => setValues(previous => ({ ...previous, accountHolder: event.target.value }))} /></label>
      </fieldset>
      <p>Kiểm tra kỹ ngân hàng, số tài khoản và tên chủ tài khoản trước khi lưu. Bạn được sửa khi khoản hoàn còn chờ xử lý.</p>
      {stale && <div role="alert"><p>Thông tin khoản hoàn đã thay đổi. Hãy nạp thông tin mới trước khi sửa tiếp.</p><Button variant="outline" disabled={mutation.isPending} onClick={start}>Nạp thông tin mới</Button></div>}
      {mutation.error && <p className="field-error" role="alert">{mutation.error.message} {mutation.error instanceof ApiError && Object.values(mutation.error.fieldErrors).join(" ")}</p>}
      <div className="refund-bank-actions"><Button type="submit" disabled={mutation.isPending || stale || !values.bankName.trim() || !values.accountNumber.trim() || !values.accountHolder.trim()}>{mutation.isPending ? "Đang lưu…" : "Lưu tài khoản nhận hoàn"}</Button>{refund.bankAccountProvided && <Button variant="outline" disabled={mutation.isPending} onClick={() => setEditing(false)}>Hủy thay đổi</Button>}</div>
    </form>}
    {message && <p className="order-guidance" role="status">{message}</p>}
  </div>;
}
