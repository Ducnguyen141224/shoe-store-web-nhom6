import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { Link, useNavigate } from "react-router-dom";
import { z } from "zod";

import { resendRegistrationCode, verifyRegistration } from "@/services/auth";
import { ApiError } from "@/services/http";
import "./verify-registration.css";

const schema = z.object({ code: z.string().regex(/^[0-9]{6}$/, "Nhập mã gồm đúng 6 chữ số.") });
type Values = z.infer<typeof schema>;

function secondsUntilResend() {
  return Math.max(0, Math.ceil((Number(sessionStorage.getItem("soleva:otp-resend-after") ?? 0)
    - Date.now()) / 1000));
}

function rememberResend() {
  sessionStorage.setItem("soleva:otp-resend-after", String(Date.now() + 60_000));
}

export default function VerifyRegistrationPage() {
  const navigate = useNavigate();
  const email = sessionStorage.getItem("soleva:pending-registration-email") ?? "";
  const [seconds, setSeconds] = useState(secondsUntilResend);
  const [busyResend, setBusyResend] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const form = useForm<Values>({ resolver: zodResolver(schema), defaultValues: { code: "" } });

  useEffect(() => {
    const timer = window.setInterval(() => setSeconds(secondsUntilResend()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  const verify = async ({ code }: Values) => {
    setError(null);
    try {
      await verifyRegistration(email, code);
      sessionStorage.removeItem("soleva:pending-registration-email");
      sessionStorage.removeItem("soleva:otp-resend-after");
      navigate("/dang-nhap", { replace: true,
        state: { message: "Email đã được xác thực. Tài khoản đã tạo; vui lòng đăng nhập." } });
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không xác thực được mã.");
      form.setValue("code", "");
    }
  };

  const resend = async () => {
    setError(null);
    setMessage(null);
    setBusyResend(true);
    try {
      await resendRegistrationCode(email);
      rememberResend();
      setSeconds(60);
      setMessage("Mã mới đã được gửi. Hãy kiểm tra hộp thư và thư rác.");
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không gửi lại được mã.");
    } finally {
      setBusyResend(false);
    }
  };

  return <div className="verify-page">
    <section className="verify-card" aria-labelledby="verify-title">
      <p className="verify-eyebrow">SOLEVA / XÁC THỰC EMAIL</p>
      <h1 id="verify-title">Nhập mã xác thực</h1>
      {email ? <>
        <p>Mã gồm 6 chữ số đã được gửi đến <strong>{email}</strong>. Mã có hiệu lực trong 10 phút.</p>
        {error && <p className="verify-error" role="alert">{error}</p>}
        {message && <p className="verify-success" role="status">{message}</p>}
        <form onSubmit={form.handleSubmit(verify)} noValidate>
          <label htmlFor="registration-code">Mã xác thực</label>
          <input id="registration-code" inputMode="numeric" autoComplete="one-time-code"
            maxLength={6} placeholder="000000" aria-invalid={!!form.formState.errors.code}
            aria-describedby={form.formState.errors.code ? "registration-code-error" : undefined}
            {...form.register("code")} />
          {form.formState.errors.code && <span id="registration-code-error" className="verify-error">
            {form.formState.errors.code.message}</span>}
          <button type="submit" disabled={form.formState.isSubmitting}>
            {form.formState.isSubmitting ? "Đang xác thực..." : "Xác thực và tạo tài khoản"}
          </button>
        </form>
        <button className="verify-resend" type="button" onClick={resend}
          disabled={seconds > 0 || busyResend}>
          {busyResend ? "Đang gửi..." : seconds > 0 ? `Gửi lại mã sau ${seconds}s` : "Gửi lại mã"}
        </button>
      </> : <p>Không tìm thấy yêu cầu xác thực trên trình duyệt này. Vui lòng đăng ký lại.</p>}
      <Link to="/dang-ky">Quay lại đăng ký</Link>
    </section>
  </div>;
}
