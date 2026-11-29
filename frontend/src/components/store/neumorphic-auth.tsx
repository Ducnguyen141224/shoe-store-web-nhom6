import { zodResolver } from "@hookform/resolvers/zod";
import { useForm, type UseFormRegisterReturn } from "react-hook-form";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { z } from "zod";

import { useAuth } from "@/components/store/auth-provider";
import { ApiError } from "@/services/http";
import { getSocialProviders, type SocialProvider } from "@/services/auth";
import "./neumorphic-auth.css";

const loginSchema = z.object({
  email: z.email("Email chưa đúng định dạng."),
  password: z.string().min(1, "Vui lòng nhập mật khẩu."),
});

const registerSchema = loginSchema.extend({
  fullName: z.string().trim().min(2, "Vui lòng nhập họ và tên."),
  phone: z.string().regex(/^(0|\+84)[0-9]{9}$/, "Số điện thoại chưa hợp lệ."),
  password: z.string().min(8, "Mật khẩu cần ít nhất 8 ký tự."),
  confirmPassword: z.string().min(1, "Vui lòng xác nhận mật khẩu."),
}).refine((values) => values.password === values.confirmPassword, {
  message: "Mật khẩu xác nhận không khớp.", path: ["confirmPassword"],
});

type LoginValues = z.infer<typeof loginSchema>;
type RegisterValues = z.infer<typeof registerSchema>;

function rememberPendingRegistration(email: string) {
  sessionStorage.setItem("soleva:pending-registration-email", email.trim());
  sessionStorage.setItem("soleva:otp-resend-after", String(Date.now() + 60_000));
}

function Field({ id, label, registration, error, type = "text", autoComplete }:
  { id: string; label: string; registration: UseFormRegisterReturn; error?: string;
    type?: string; autoComplete?: string }) {
  return <>
    <label className="sr-only" htmlFor={id}>{label}</label>
    <input id={id} className="neu-form_input" type={type} placeholder={label}
      autoComplete={autoComplete} aria-invalid={!!error}
      aria-describedby={error ? `${id}-error` : undefined} required {...registration} />
    {error && <span id={`${id}-error`} className="neu-error">{error}</span>}
  </>;
}

const socialNetworks = [
  { id: "google", name: "Google" },
] as const;

function SocialIcon() {
  return <img src="/google-g.png" alt="" width="20" height="20" aria-hidden="true" />;
}

function SocialOptions({ mode, providers, loading, error }: {
  mode: "login" | "register";
  providers: SocialProvider[];
  loading: boolean;
  error: boolean;
}) {
  const action = mode === "login" ? "Đăng nhập" : "Đăng ký";
  return <div className="neu-social">
    <p className="neu-social-label">Hoặc {action.toLowerCase()} bằng:</p>
    <div className="neu-social-actions">
      {socialNetworks.map(({ id, name }) => {
        const provider = providers.find((item) => item.id === id);
        const content = <><SocialIcon /><span>{name}</span></>;
        return provider
          ? <a className="neu-social-action" href={provider.authorizationUrl} key={id}
              aria-label={`${action} bằng ${name}`}>{content}</a>
          : <button className="neu-social-action" type="button" disabled key={id}
              aria-label={`${action} bằng ${name} chưa khả dụng`}
              title={`${name} chưa khả dụng`}>{content}</button>;
      })}
    </div>
    {error && <p className="neu-social-note" role="status">Không tải được lựa chọn đăng nhập khác.</p>}
    {!loading && !error && providers.length === 0 &&
      <p className="neu-social-note">Google chưa khả dụng.</p>}
  </div>;
}

export function NeumorphicAuth({ defaultMode }: { defaultMode: "login" | "register" }) {
  const isLogin = defaultMode === "login";
  const navigate = useNavigate();
  const location = useLocation();
  const auth = useAuth();
  const [serverError, setServerError] = useState<string | null>(null);
  const socialProviders = useQuery({ queryKey: ["auth", "social-providers"],
    queryFn: getSocialProviders, retry: false });
  const socialError = new URLSearchParams(location.search).get("socialError");
  const socialMessage = socialError ? ({
    "link-required": "Email này đã có tài khoản SOLEVA. Hãy đăng nhập bằng mật khẩu rồi liên kết trong trang tài khoản.",
    "link-conflict": "Tài khoản mạng xã hội này đã được liên kết.",
    "account-unavailable": "Tài khoản không còn hoạt động.",
    email: "Google chưa cung cấp email hợp lệ. Hãy cấp quyền email rồi thử lại.",
    cancelled: "Đăng nhập mạng xã hội đã bị hủy hoặc không thành công.",
  } as Record<string, string>)[socialError] ?? "Đăng nhập mạng xã hội không thành công." : null;
  const state = location.state as { from?: string; message?: string } | null;
  const loginForm = useForm<LoginValues>({ resolver: zodResolver(loginSchema) });
  const registerForm = useForm<RegisterValues>({ resolver: zodResolver(registerSchema) });
  const loginErrors = loginForm.formState.errors;
  const registerErrors = registerForm.formState.errors;

  const onLogin = async (values: LoginValues) => {
    setServerError(null);
    try {
      const user = await auth.login(values);
      const destination = state?.from?.startsWith("/") && !state.from.startsWith("//")
        ? state.from : user.role === "STAFF" ? "/admin/hau-mai?tab=orders" : "/";
      navigate(destination, { replace: true });
    } catch (error) {
      setServerError(error instanceof ApiError ? error.message : "Đăng nhập không thành công.");
    }
  };

  const onRegister = async (values: RegisterValues) => {
    setServerError(null);
    try {
      await auth.register(values);
      rememberPendingRegistration(values.email);
      navigate("/xac-thuc-dang-ky", { replace: true });
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null;
      if (apiError?.fieldErrors.email) {
        registerForm.setError("email", { message: apiError.fieldErrors.email });
      }
      setServerError(apiError?.message ?? "Không tạo được tài khoản.");
    }
  };

  return <div className="neumorphic-body">
    <div className={`neumorphic-main ${isLogin ? "" : "sign-up-mode"}`}>
      <div className="neu-container neu-a-container" aria-hidden={isLogin} inert={isLogin}>
        <form className="neu-form" onSubmit={registerForm.handleSubmit(onRegister)} noValidate>
          <h1 className="neu-form_title neu-title">Tạo tài khoản</h1>
          <p className="neu-form_span">Dùng email để mua sắm và theo dõi đơn hàng.</p>
          {!isLogin && serverError && <p className="neu-server-error" role="alert">{serverError}</p>}
          <Field id="register-name" label="Họ và tên" autoComplete="name"
            registration={registerForm.register("fullName")} error={registerErrors.fullName?.message} />
          <Field id="register-email" label="Email" type="email" autoComplete="email"
            registration={registerForm.register("email")} error={registerErrors.email?.message} />
          <Field id="register-phone" label="Số điện thoại" type="tel" autoComplete="tel"
            registration={registerForm.register("phone")} error={registerErrors.phone?.message} />
          <Field id="register-password" label="Mật khẩu, ít nhất 8 ký tự" type="password"
            autoComplete="new-password" registration={registerForm.register("password")}
            error={registerErrors.password?.message} />
          <Field id="register-confirm" label="Xác nhận mật khẩu" type="password"
            autoComplete="new-password" registration={registerForm.register("confirmPassword")}
            error={registerErrors.confirmPassword?.message} />
          <button className="neu-form_button neu-button neu-submit" type="submit"
            disabled={registerForm.formState.isSubmitting} aria-busy={registerForm.formState.isSubmitting}>
            {registerForm.formState.isSubmitting ? "ĐANG TẠO..." : "ĐĂNG KÝ"}
          </button>
          <SocialOptions mode="register" providers={socialProviders.data ?? []}
            loading={socialProviders.isPending} error={socialProviders.isError} />
        </form>
      </div>

      <div className="neu-container neu-b-container" aria-hidden={!isLogin} inert={!isLogin}>
        <form className="neu-form" onSubmit={loginForm.handleSubmit(onLogin)} noValidate>
          <h1 className="neu-form_title neu-title">Đăng nhập SOLEVA</h1>
          <p className="neu-form_span">Sử dụng tài khoản email của bạn.</p>
          {isLogin && (serverError || socialMessage
            ? <p className="neu-server-error" role="alert">{serverError ?? socialMessage}</p>
            : state?.message && <p className="neu-success" role="status">{state.message}</p>)}
          <Field id="login-email" label="Email" type="email" autoComplete="email"
            registration={loginForm.register("email")} error={loginErrors.email?.message} />
          <Field id="login-password" label="Mật khẩu" type="password" autoComplete="current-password"
            registration={loginForm.register("password")} error={loginErrors.password?.message} />
          <Link className="neu-form_link" to="/quen-mat-khau">Quên mật khẩu?</Link>
          <button className="neu-form_button neu-button neu-submit" type="submit"
            disabled={loginForm.formState.isSubmitting} aria-busy={loginForm.formState.isSubmitting}>
            {loginForm.formState.isSubmitting ? "ĐANG ĐĂNG NHẬP..." : "ĐĂNG NHẬP"}
          </button>
          <SocialOptions mode="login" providers={socialProviders.data ?? []}
            loading={socialProviders.isPending} error={socialProviders.isError} />
        </form>
      </div>

      <div className="neu-switch" aria-hidden="true">
        <div className="neu-switch_circle" />
        <div className="neu-switch_circle neu-switch_circle_t" />
        <div className="neu-switch_container" id="switch-c1">
          <h2 className="neu-switch_title neu-title">Chào mừng trở lại!</h2>
          <p className="neu-switch_description neu-description">Đăng nhập để tiếp tục hành trình cùng SOLEVA.</p>
        </div>
        <div className="neu-switch_container neu-is-hidden" id="switch-c2">
          <h2 className="neu-switch_title neu-title">Chào bạn!</h2>
          <p className="neu-switch_description neu-description">Tạo tài khoản để lưu thông tin và theo dõi đơn hàng.</p>
        </div>
      </div>
      <div className="neu-mode-link">
        {isLogin ? <>Chưa có tài khoản? <Link to="/dang-ky">Đăng ký</Link></>
          : <>Đã có tài khoản? <Link to="/dang-nhap">Đăng nhập</Link></>}
      </div>
    </div>
  </div>;
}
