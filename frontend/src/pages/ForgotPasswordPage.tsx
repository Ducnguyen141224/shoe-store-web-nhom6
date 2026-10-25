import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link } from "react-router-dom";
import { useState } from "react";
import { z } from "zod";

import { Button } from "@/components/ui/button";
import { requestPasswordReset } from "@/services/auth";
import { ApiError } from "@/services/http";

const schema = z.object({ email: z.email("Email chưa đúng định dạng.") });
type Values = z.infer<typeof schema>;

export default function ForgotPasswordPage() {
  const form = useForm<Values>({ resolver: zodResolver(schema) });
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const submit = async ({ email }: Values) => {
    setError(null);
    try {
      const result = await requestPasswordReset(email);
      setMessage(result.message);
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không gửi được yêu cầu.");
    }
  };

  return <section className="shell auth-form page-block max-w-xl">
    <h1>Quên mật khẩu</h1>
    <p>Nhập email tài khoản. Nếu email tồn tại, bạn sẽ nhận được hướng dẫn đặt lại mật khẩu.</p>
    {error && <p className="field-error" role="alert">{error}</p>}
    {message && <p className="auth-success" role="status">{message}</p>}
    <form onSubmit={form.handleSubmit(submit)} noValidate>
      <div className="field">
        <label htmlFor="forgot-email">Email</label>
        <input id="forgot-email" type="email" autoComplete="email" required
          aria-invalid={!!form.formState.errors.email}
          aria-describedby={form.formState.errors.email ? "forgot-email-error" : undefined}
          {...form.register("email")} />
        {form.formState.errors.email && <span id="forgot-email-error" className="field-error">{form.formState.errors.email.message}</span>}
      </div>
      <Button type="submit" variant="cobalt" disabled={form.formState.isSubmitting}>
        {form.formState.isSubmitting ? "Đang gửi..." : "Gửi hướng dẫn"}
      </Button>
    </form>
    <Link to="/dang-nhap">Quay lại đăng nhập</Link>
  </section>;
}
