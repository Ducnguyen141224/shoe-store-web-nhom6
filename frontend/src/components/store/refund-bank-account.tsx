import { useId, useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { refundApi, type RefundSummary } from "@/services/refunds";
import { dateTime } from "@/services/order-api";
import { ApiError } from "@/services/http";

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

export function RefundBankAccountForm({ refund, editable, refresh }: { refund: RefundSummary; editable: boolean; refresh: () => void | Promise<void> }) {
  const id = useId();
  const initialValues = () => ({ bankName: refund.bankAccount?.bankName ?? "", accountNumber: refund.bankAccount?.accountNumber ?? "", accountHolder: refund.bankAccount?.accountHolder ?? "", version: refund.version });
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
    {canEdit && !editing && <Button variant="outline" onClick={start}>Thay đổi tài khoản nhận hoàn</Button>}
    {canEdit && editing && <form className="refund-bank-form" aria-label={`Thông tin ngân hàng nhận hoàn #${refund.id}`} onSubmit={event => { event.preventDefault(); mutation.mutate(); }}>
      <p>Nhập tài khoản bạn muốn nhận tiền hoàn. Thông tin được lưu riêng cho khoản hoàn này.</p>
      <fieldset disabled={mutation.isPending}>
        <label className="field" htmlFor={id + "-bank"}>Ngân hàng<input id={id + "-bank"} name="bankName" required minLength={2} maxLength={160} autoComplete="off" placeholder="Nhập tên ngân hàng" value={values.bankName} onChange={event => setValues(previous => ({ ...previous, bankName: event.target.value }))} /></label>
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
