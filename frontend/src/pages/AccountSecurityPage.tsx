import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useState } from "react";
import { z } from "zod";

import { AccountNav } from "@/components/store/account-nav";
import { useAuth } from "@/components/store/auth-provider";
import { Button } from "@/components/ui/button";
import { changePassword, requestEmailChange, requestPasswordReset } from "@/services/auth";
import { ApiError } from "@/services/http";

const passwordSchema = z.object({
  currentPassword: z.string().min(1, "Vui lòng nhập mật khẩu hiện tại."),
  newPassword: z.string().min(8, "Mật khẩu mới cần ít nhất 8 ký tự."),
  confirmPassword: z.string().min(1, "Vui lòng xác nhận mật khẩu."),
}).refine((values) => values.newPassword === values.confirmPassword, {
  path: ["confirmPassword"], message: "Mật khẩu xác nhận không khớp.",
}).refine((values) => values.newPassword !== values.currentPassword, {
  path: ["newPassword"], message: "Mật khẩu mới phải khác mật khẩu hiện tại.",
});
const emailSchema = z.object({ newEmail: z.email("Email chưa đúng định dạng.") });
type PasswordValues = z.infer<typeof passwordSchema>;
type EmailValues = z.infer<typeof emailSchema>;

export default function AccountSecurityPage({ mode }: { mode: "password" | "email" }) {
  const auth = useAuth();
  const passwordForm = useForm<PasswordValues>({ resolver: zodResolver(passwordSchema) });
  const emailForm = useForm<EmailValues>({ resolver: zodResolver(emailSchema) });
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [sendingLink, setSendingLink] = useState(false);
  const needsPassword = mode === "password" && auth.user?.hasPassword === false;

  const sendPasswordLink = async () => {
    if (!auth.user || sendingLink) return;
    setError(null);
    setMessage(null);
    setSendingLink(true);
    try {
      await requestPasswordReset(auth.user.email);
      setMessage(`Đã yêu cầu gửi liên kết tạo mật khẩu đến ${auth.user.email}. Hãy kiểm tra hộp thư; liên kết có hiệu lực 30 phút.`);
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không gửi được liên kết tạo mật khẩu.");
    } finally {
      setSendingLink(false);
    }
  };

  const savePassword = async (values: PasswordValues) => {
    setError(null);
    try {
      await changePassword(values);
      auth.clearUser({ message: "Mật khẩu đã đổi. Vui lòng đăng nhập lại.", returnTo: "/" });
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không đổi được mật khẩu.");
    }
  };

  const saveEmail = async ({ newEmail }: EmailValues) => {
    setError(null);
    setMessage(null);
    try {
      const result = await requestEmailChange(newEmail);
      setMessage(result.message);
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không gửi được yêu cầu đổi email.");
    }
  };

  return <div className="shell account-page">
    <AccountNav />
    <section className="account-content">
      <header><h1>{needsPassword ? "Tạo mật khẩu SOLEVA" : mode === "password" ? "Đổi mật khẩu" : "Đổi email"}</h1>
        <p>{needsPassword
          ? "Tài khoản này đang đăng nhập bằng Google và chưa có mật khẩu SOLEVA. Xác nhận qua email để tạo mật khẩu; sau đó bạn có thể đăng nhập bằng Google hoặc email và mật khẩu SOLEVA."
          : mode === "password" ? "Đổi mật khẩu sẽ đăng xuất các phiên đang mở." : "Email mới cần được xác nhận trước khi thay đổi."}</p>
      </header>
      {error && <p className="field-error" role="alert">{error}</p>}
      {message && <p className="auth-success" role="status">{message}</p>}
      {needsPassword ? <Button type="button" variant="cobalt" disabled={sendingLink || !!message}
        onClick={() => void sendPasswordLink()}>
        {sendingLink ? "Đang gửi..." : "Gửi liên kết tạo mật khẩu"}
      </Button> : mode === "password" ? <form className="profile-form" onSubmit={passwordForm.handleSubmit(savePassword)} noValidate>
        <div className="field form-span"><label htmlFor="current-password">Mật khẩu hiện tại</label>
          <input id="current-password" type="password" autoComplete="current-password" required
            aria-invalid={!!passwordForm.formState.errors.currentPassword}
            {...passwordForm.register("currentPassword")} />
          {passwordForm.formState.errors.currentPassword && <span className="field-error">{passwordForm.formState.errors.currentPassword.message}</span>}
        </div>
        <div className="field"><label htmlFor="new-account-password">Mật khẩu mới</label>
          <input id="new-account-password" type="password" autoComplete="new-password" required
            aria-invalid={!!passwordForm.formState.errors.newPassword}
            {...passwordForm.register("newPassword")} />
          {passwordForm.formState.errors.newPassword && <span className="field-error">{passwordForm.formState.errors.newPassword.message}</span>}
        </div>
        <div className="field"><label htmlFor="confirm-account-password">Xác nhận mật khẩu</label>
          <input id="confirm-account-password" type="password" autoComplete="new-password" required
            aria-invalid={!!passwordForm.formState.errors.confirmPassword}
            {...passwordForm.register("confirmPassword")} />
          {passwordForm.formState.errors.confirmPassword && <span className="field-error">{passwordForm.formState.errors.confirmPassword.message}</span>}
        </div>
        <Button type="submit" variant="cobalt" disabled={passwordForm.formState.isSubmitting}>
          {passwordForm.formState.isSubmitting ? "Đang lưu..." : "Đổi mật khẩu"}
        </Button>
      </form> : <form className="profile-form" onSubmit={emailForm.handleSubmit(saveEmail)} noValidate>
        <div className="field"><label htmlFor="current-email">Email hiện tại</label>
          <input id="current-email" type="email" value={auth.user?.email ?? ""} readOnly />
        </div>
        <div className="field"><label htmlFor="new-email">Email mới</label>
          <input id="new-email" type="email" autoComplete="email" required
            aria-invalid={!!emailForm.formState.errors.newEmail}
            {...emailForm.register("newEmail")} />
          {emailForm.formState.errors.newEmail && <span className="field-error">{emailForm.formState.errors.newEmail.message}</span>}
        </div>
        <Button type="submit" variant="cobalt" disabled={emailForm.formState.isSubmitting}>
          {emailForm.formState.isSubmitting ? "Đang gửi..." : "Gửi xác nhận"}
        </Button>
      </form>}
    </section>
  </div>;
}
