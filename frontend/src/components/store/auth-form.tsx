import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link } from "react-router-dom";
import { z } from "zod";
import { Button } from "@/components/ui/button";

const loginSchema = z.object({ email: z.email("Email chưa đúng định dạng."), password: z.string().min(6, "Mật khẩu cần ít nhất 6 ký tự.") });
const registerSchema = loginSchema.extend({ name: z.string().min(2, "Vui lòng nhập họ và tên."), phone: z.string().regex(/^(0|\+84)[0-9]{9}$/, "Số điện thoại chưa hợp lệ."), address: z.string().min(8, "Vui lòng nhập địa chỉ đầy đủ."), confirmPassword: z.string().min(6, "Vui lòng xác nhận mật khẩu.") }).refine((data) => data.password === data.confirmPassword, { message: "Mật khẩu xác nhận chưa khớp.", path: ["confirmPassword"] });

type LoginValues = z.infer<typeof loginSchema>;
type RegisterValues = z.infer<typeof registerSchema>;

export function AuthForm({ mode }: { mode: "login" | "register" }) {
  const schema = mode === "login" ? loginSchema : registerSchema;
  const { register, handleSubmit, formState: { errors, isSubmitting, isSubmitSuccessful } } = useForm<LoginValues & Partial<RegisterValues>>({ resolver: zodResolver(schema) });
  const onSubmit = async () => { await new Promise((resolve) => setTimeout(resolve, 450)); };
  const fieldError = (name: keyof RegisterValues) => errors[name]?.message;
  return (
    <form className="auth-form" onSubmit={handleSubmit(onSubmit)} noValidate>
      <div><h1>{mode === "login" ? "Chào mừng trở lại" : "Tạo tài khoản SOLEVA"}</h1><p>{mode === "login" ? "Đăng nhập để theo dõi đơn hàng và lưu lựa chọn của bạn." : "Lưu địa chỉ, theo dõi đơn hàng và mua sắm nhanh hơn."}</p></div>
      {mode === "register" && <><div className="field"><label htmlFor="name">Họ và tên</label><input id="name" autoComplete="name" aria-invalid={!!fieldError("name")} aria-describedby={fieldError("name") ? "auth-name-error" : undefined} {...register("name")} />{fieldError("name") && <span id="auth-name-error" className="field-error">{fieldError("name")}</span>}</div><div className="field"><label htmlFor="phone">Số điện thoại</label><input id="phone" autoComplete="tel" inputMode="tel" aria-invalid={!!fieldError("phone")} aria-describedby={fieldError("phone") ? "auth-phone-error" : undefined} {...register("phone")} />{fieldError("phone") && <span id="auth-phone-error" className="field-error">{fieldError("phone")}</span>}</div></>}
      <div className="field"><label htmlFor="auth-email">Email</label><input id="auth-email" type="email" autoComplete="email" aria-invalid={!!fieldError("email")} aria-describedby={fieldError("email") ? "auth-email-error" : undefined} {...register("email")} />{fieldError("email") && <span id="auth-email-error" className="field-error">{fieldError("email")}</span>}</div>
      {mode === "register" && <div className="field"><label htmlFor="auth-address">Địa chỉ</label><input id="auth-address" autoComplete="street-address" aria-invalid={!!fieldError("address")} aria-describedby={fieldError("address") ? "auth-address-error" : undefined} {...register("address")} />{fieldError("address") && <span id="auth-address-error" className="field-error">{fieldError("address")}</span>}</div>}
      <div className="field"><div className="label-row"><label htmlFor="auth-password">Mật khẩu</label>{mode === "login" && <a href="#">Quên mật khẩu?</a>}</div><input id="auth-password" type="password" autoComplete={mode === "login" ? "current-password" : "new-password"} aria-invalid={!!fieldError("password")} aria-describedby={fieldError("password") ? "auth-password-error" : undefined} {...register("password")} />{fieldError("password") && <span id="auth-password-error" className="field-error">{fieldError("password")}</span>}{mode === "register" && <span className="field-help">Ít nhất 6 ký tự, nên có chữ hoa, chữ thường và số.</span>}</div>
      {mode === "register" && <div className="field"><label htmlFor="confirm-password">Xác nhận mật khẩu</label><input id="confirm-password" type="password" autoComplete="new-password" aria-invalid={!!fieldError("confirmPassword")} aria-describedby={fieldError("confirmPassword") ? "confirm-password-error" : undefined} {...register("confirmPassword")} />{fieldError("confirmPassword") && <span id="confirm-password-error" className="field-error">{fieldError("confirmPassword")}</span>}</div>}
      {mode === "login" && <label className="remember-row"><input type="checkbox" /> Ghi nhớ đăng nhập</label>}
      <Button type="submit" variant="cobalt" size="lg" className="w-full" disabled={isSubmitting} aria-busy={isSubmitting}>{isSubmitting ? "Đang xử lý..." : mode === "login" ? "Đăng nhập" : "Tạo tài khoản"}</Button>
      {isSubmitSuccessful && <p className="auth-success" role="status">Thông tin hợp lệ. Đây là giao diện demo nên chưa gửi đến máy chủ.</p>}
      <p className="auth-switch">{mode === "login" ? "Chưa có tài khoản?" : "Đã có tài khoản?"} <Link to={mode === "login" ? "/dang-ky" : "/dang-nhap"}>{mode === "login" ? "Đăng ký" : "Đăng nhập"}</Link></p>
    </form>
  );
}
