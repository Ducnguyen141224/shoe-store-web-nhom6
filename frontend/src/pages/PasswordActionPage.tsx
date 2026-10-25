import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { useState } from "react";
import { z } from "zod";

import { Button } from "@/components/ui/button";
import { useAuth } from "@/components/store/auth-provider";
import { acceptInvitation, resetPassword } from "@/services/auth";
import { ApiError } from "@/services/http";

const schema = z.object({
  password: z.string().min(8, "Mật khẩu cần ít nhất 8 ký tự."),
  confirmPassword: z.string().min(1, "Vui lòng xác nhận mật khẩu."),
}).refine((data) => data.password === data.confirmPassword, {
  path: ["confirmPassword"], message: "Mật khẩu xác nhận không khớp.",
});
type Values = z.infer<typeof schema>;

export default function PasswordActionPage({ mode }: { mode: "reset" | "invite" }) {
  const [params] = useSearchParams();
  const token = params.get("token");
  const navigate = useNavigate();
  const auth = useAuth();
  const form = useForm<Values>({ resolver: zodResolver(schema) });
  const [error, setError] = useState<string | null>(null);
  const title = mode === "reset" ? "Đặt mật khẩu SOLEVA" : "Chấp nhận lời mời";

  const submit = async (values: Values) => {
    if (!token) return;
    setError(null);
    try {
      if (mode === "reset") await resetPassword(token, values.password, values.confirmPassword);
      else await acceptInvitation(token, values.password, values.confirmPassword);
      if (mode === "reset") auth.clearUser({ message: "Mật khẩu đã được lưu. Vui lòng đăng nhập.", returnTo: "/" });
      navigate("/dang-nhap", { replace: true,
        state: { message: "Mật khẩu đã được lưu. Vui lòng đăng nhập." } });
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không hoàn tất được yêu cầu.");
    }
  };

  return <section className="shell auth-form page-block max-w-xl">
    <h1>{title}</h1>
    {!token ? <p role="alert">Liên kết thiếu mã xác nhận.</p> : <>
      {error && <p className="field-error" role="alert">{error}</p>}
      <form onSubmit={form.handleSubmit(submit)} noValidate>
        <div className="field">
          <label htmlFor="new-password">Mật khẩu mới</label>
          <input id="new-password" type="password" autoComplete="new-password" required
            aria-invalid={!!form.formState.errors.password}
            aria-describedby={form.formState.errors.password ? "new-password-error" : undefined}
            {...form.register("password")} />
          {form.formState.errors.password && <span id="new-password-error" className="field-error">{form.formState.errors.password.message}</span>}
        </div>
        <div className="field">
          <label htmlFor="confirm-password">Xác nhận mật khẩu</label>
          <input id="confirm-password" type="password" autoComplete="new-password" required
            aria-invalid={!!form.formState.errors.confirmPassword}
            aria-describedby={form.formState.errors.confirmPassword ? "confirm-password-error" : undefined}
            {...form.register("confirmPassword")} />
          {form.formState.errors.confirmPassword && <span id="confirm-password-error" className="field-error">{form.formState.errors.confirmPassword.message}</span>}
        </div>
        <Button type="submit" variant="cobalt" disabled={form.formState.isSubmitting}>
          {form.formState.isSubmitting ? "Đang lưu..." : "Lưu mật khẩu"}
        </Button>
      </form>
    </>}
    <Link to="/dang-nhap">Quay lại đăng nhập</Link>
  </section>;
}
