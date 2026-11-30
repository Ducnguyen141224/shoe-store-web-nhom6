import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { staffApi, type Staff, type StaffInput } from "@/services/staff";
import { dateTime } from "@/services/order-api";
import { ApiError } from "@/services/http";

const empty: StaffInput = { fullName: "", email: "", phone: "", password: "", status: "ACTIVE" };
export default function StaffAdminPage() {
  const confirm = useConfirmation();
  const client = useQueryClient();
  const [q, setQ] = useState(""), [status, setStatus] = useState(""), [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Staff | null | undefined>();
  const [resetting, setResetting] = useState<Staff | null>(null), [password, setPassword] = useState("");
  const [values, setValues] = useState<StaffInput>(empty), [message, setMessage] = useState("");
  const query = useQuery({ queryKey: ["staff", q, status, page], queryFn: () => staffApi.list(q, status, page) });
  const refresh = () => client.invalidateQueries({ queryKey: ["staff"] });
  const save = useMutation({ mutationFn: () => editing ? staffApi.update(editing, values) : staffApi.create(values),
    onSuccess: async () => { setEditing(undefined); setValues(empty); setMessage("Đã lưu tài khoản nhân viên."); await refresh(); }, onError: refresh });
  const remove = useMutation({ mutationFn: staffApi.remove, onSuccess: async () => { setMessage("Đã xóa tài khoản nhân viên chưa có lịch sử xử lý."); await refresh(); }, onError: refresh });
  const resetPassword = useMutation({ mutationFn: () => staffApi.password(resetting!, password),
    onSuccess: async () => { setResetting(null); setPassword(""); setMessage("Đã đặt lại mật khẩu. Các phiên đăng nhập cũ của nhân viên đã bị thu hồi."); await refresh(); }, onError: refresh });
  const busy = save.isPending || remove.isPending || resetPassword.isPending;
  const saveErrors = save.error instanceof ApiError ? save.error.fieldErrors : {};
  const passwordError = resetPassword.error instanceof ApiError ? resetPassword.error.fieldErrors.password : undefined;
  const edit = (staff: Staff | null) => {
    save.reset(); remove.reset(); resetPassword.reset(); setMessage(""); setResetting(null); setPassword(""); setEditing(staff);
    setValues(staff ? { ...empty, fullName: staff.fullName, email: staff.email, phone: staff.phone ?? "", status: staff.status } : empty);
  };
  return <section className="admin-management-page">
    <header className="admin-page-head"><Button disabled={busy} onClick={() => edit(null)}>Thêm nhân viên</Button></header>
    <div className="admin-section p-5"><p>Nhân viên được xử lý đơn hàng và yêu cầu hủy, đổi, trả hàng; theo dõi các khoản chờ hoàn tiền. Chỉ quản lý được quản lý tài khoản, sản phẩm, khuyến mãi và xác nhận thu/hoàn tiền.</p></div>
    <div className="order-filter-toolbar"><label className="field">Tìm nhân viên<input type="search" placeholder="Họ tên, email, số điện thoại" value={q} onChange={e => { setQ(e.target.value); setPage(0); }} /></label>
      <label className="field">Trạng thái<select value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}><option value="">Tất cả</option><option value="ACTIVE">Hoạt động</option><option value="LOCKED">Đã khóa</option></select></label></div>
    {message && <p role="status">{message}</p>}
    {[query.error, remove.error].filter(Boolean).map((error, i) => <p role="alert" key={i}>{error!.message}</p>)}
    {query.isError && <Button variant="outline" onClick={() => void query.refetch()}>Tải lại danh sách</Button>}
    {query.isPending && <p role="status">Đang tải nhân viên…</p>}
    {query.data?.items.length === 0 && <p>Chưa có nhân viên phù hợp.</p>}
    <div className="grid gap-4">{query.data?.items.map(staff => <article key={staff.id} className="admin-section p-5 flex flex-wrap justify-between gap-4">
      <div><h2 className="font-bold">{staff.fullName}</h2><p>{staff.email} · {staff.phone || "Chưa có số điện thoại"}</p><p>{staff.status === "ACTIVE" ? "Hoạt động" : "Đã khóa"} · Tạo lúc {dateTime(staff.createdAt)}</p></div>
      <div className="flex flex-wrap gap-2 items-start"><Button variant="outline" disabled={busy} onClick={() => edit(staff)}>Sửa / Khóa</Button>
        <Button variant="outline" disabled={busy} onClick={() => { resetPassword.reset(); setEditing(undefined); setResetting(staff); setPassword(""); setMessage(""); }}>Đặt lại mật khẩu</Button>
        <Button variant="danger" disabled={busy} onClick={async () => { if (await confirm({ title: "Xóa tài khoản nhân viên?", description: `Bạn muốn xóa tài khoản của ${staff.fullName}? Tài khoản có lịch sử xử lý chỉ được khóa để giữ lại lịch sử.`, confirmLabel: "Xóa nhân viên" })) remove.mutate(staff); }}>Xóa</Button></div>
    </article>)}</div>
    {editing !== undefined && <form className="admin-form-section p-5 grid gap-4" onSubmit={e => { e.preventDefault(); save.mutate(); }}>
      <h2 className="font-bold">{editing ? "Cập nhật nhân viên" : "Tạo tài khoản nhân viên"}</h2>
      <fieldset disabled={busy} className="admin-form-grid">
        <label className="field">Họ tên<input required minLength={2} maxLength={160} value={values.fullName} aria-invalid={!!saveErrors.fullName} aria-describedby={saveErrors.fullName ? "staff-name-error" : undefined} onChange={e => setValues({ ...values, fullName: e.target.value })} />{saveErrors.fullName && <span id="staff-name-error" role="alert" className="text-[var(--danger)]">{saveErrors.fullName}</span>}</label>
        <label className="field">Email đăng nhập<input required type="email" maxLength={254} disabled={!!editing} autoComplete="off" value={values.email} aria-invalid={!!saveErrors.email} aria-describedby={saveErrors.email ? "staff-email-error" : undefined} onChange={e => setValues({ ...values, email: e.target.value })} />{saveErrors.email && <span id="staff-email-error" role="alert" className="text-[var(--danger)]">{saveErrors.email}</span>}</label>
        <label className="field">Số điện thoại<input type="tel" pattern="(0|\+84)[0-9]{9}" value={values.phone} aria-invalid={!!saveErrors.phone} aria-describedby={saveErrors.phone ? "staff-phone-error" : undefined} onChange={e => setValues({ ...values, phone: e.target.value })} />{saveErrors.phone && <span id="staff-phone-error" role="alert" className="text-[var(--danger)]">{saveErrors.phone}</span>}</label>
        {!editing && <label className="field">Mật khẩu ban đầu<input required type="password" minLength={8} maxLength={128} autoComplete="new-password" value={values.password} aria-invalid={!!saveErrors.password} aria-describedby={saveErrors.password ? "staff-password-error" : undefined} onChange={e => setValues({ ...values, password: e.target.value })} />{saveErrors.password && <span id="staff-password-error" role="alert" className="text-[var(--danger)]">{saveErrors.password}</span>}</label>}
        {editing && <label className="field">Trạng thái<select value={values.status} onChange={e => setValues({ ...values, status: e.target.value as StaffInput["status"] })}><option value="ACTIVE">Hoạt động</option><option value="LOCKED">Đã khóa</option></select></label>}
      </fieldset>
      {save.error && <p role="alert">{save.error.message}</p>}
      <div className="flex gap-3"><Button type="submit" disabled={busy}>{save.isPending ? "Đang lưu…" : "Lưu nhân viên"}</Button><Button variant="outline" disabled={busy} onClick={() => { setEditing(undefined); setValues(empty); }}>Hủy</Button></div>
    </form>}
    {resetting && <form className="admin-form-section p-5 grid gap-4" onSubmit={e => { e.preventDefault(); resetPassword.mutate(); }}>
      <h2 className="font-bold">Đặt lại mật khẩu cho {resetting.fullName}</h2><p>Các phiên đăng nhập trước đó sẽ bị thu hồi. Nhân viên có thể đổi lại mật khẩu trong tài khoản cá nhân.</p>
      <label className="field">Mật khẩu mới<input required type="password" minLength={8} maxLength={128} autoComplete="new-password" value={password} aria-invalid={!!passwordError} aria-describedby={passwordError ? "staff-reset-password-error" : undefined} onChange={e => setPassword(e.target.value)} disabled={busy} />{passwordError && <span id="staff-reset-password-error" role="alert" className="text-[var(--danger)]">{passwordError}</span>}</label>
      {resetPassword.error && <p role="alert">{resetPassword.error.message}</p>}
      <div className="flex gap-3"><Button type="submit" disabled={busy}>Lưu mật khẩu</Button><Button variant="outline" disabled={busy} onClick={() => { setResetting(null); setPassword(""); }}>Hủy</Button></div>
    </form>}
    <nav className="store-pagination" aria-label="Phân trang nhân viên"><Button disabled={page === 0 || query.isFetching} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={!query.data || page + 1 >= query.data.totalPages || query.isFetching} onClick={() => setPage(page + 1)}>Sau</Button></nav>
  </section>;
}
