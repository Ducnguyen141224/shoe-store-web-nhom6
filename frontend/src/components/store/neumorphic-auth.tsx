import { useNavigate } from 'react-router-dom';
import { useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { api } from '@/services/order-api';
import './neumorphic-auth.css';
import { z } from 'zod';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';

const loginSchema = z.object({
  email: z.email("Email chưa đúng định dạng."),
  password: z.string().min(6, "Mật khẩu cần ít nhất 6 ký tự.")
});

const registerSchema = loginSchema.extend({
  name: z.string().min(2, "Vui lòng nhập họ và tên.")
});

type LoginValues = z.infer<typeof loginSchema>;
type RegisterValues = z.infer<typeof registerSchema>;

export function NeumorphicAuth({ defaultMode }: { defaultMode: "login" | "register" }) {
  const isLogin = defaultMode === "login";
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [loginError, setLoginError] = useState("");
  const [registerError, setRegisterError] = useState("");

  const {
    register: loginRegister,
    handleSubmit: handleLoginSubmit,
    formState: { errors: loginErrors, isSubmitting: isLoginSubmitting }
  } = useForm<LoginValues>({ resolver: zodResolver(loginSchema) });

  const {
    register: registerRegister,
    handleSubmit: handleRegisterSubmit,
    formState: { errors: registerErrors, isSubmitting: isRegisterSubmitting }
  } = useForm<RegisterValues>({ resolver: zodResolver(registerSchema) });

  const onLogin = async (values: LoginValues) => {
    setLoginError("");
    try {
      await api("/auth/login", { method: "POST", body: new URLSearchParams(values) });
      queryClient.clear();
      navigate('/thanh-toan');
    } catch (error) {
      setLoginError(error instanceof Error ? error.message : "Không đăng nhập được.");
    }
  };

  const onRegister = async () => {
    setRegisterError("Chức năng đăng ký đang được hoàn thiện. Vui lòng sử dụng tài khoản đã được cấp.");
  };

  const toggleMode = () => {
    navigate(isLogin ? '/dang-ky' : '/dang-nhap');
  };

  return (
    <div className="neumorphic-body">
      <div className={`neumorphic-main ${isLogin ? '' : 'sign-up-mode'}`}>
        
        {/* Register Form */}
        <div className="neu-container neu-a-container" id="a-container">
          <form className="neu-form" id="a-form" onSubmit={handleRegisterSubmit(onRegister)}>
            <h2 className="neu-form_title neu-title">Tạo Tài Khoản</h2>
            {registerError && <p role="alert" className="neu-error">{registerError}</p>}
            <div className="neu-form_icons">
              <a className="neu-form_icon-btn"><i className="fa-brands fa-facebook-f"></i></a>
              <a className="neu-form_icon-btn"><i className="fa-brands fa-linkedin-in"></i></a>
              <a className="neu-form_icon-btn"><i className="fa-brands fa-x-twitter"></i></a>
            </div>
            <span className="neu-form_span">hoặc sử dụng email để đăng ký</span>
            <input className="neu-form_input" type="text" placeholder="Họ và tên" {...registerRegister('name')} />
            {registerErrors.name && <span className="neu-error">{registerErrors.name.message}</span>}
            <input className="neu-form_input" type="text" placeholder="Email" {...registerRegister('email')} />
            {registerErrors.email && <span className="neu-error">{registerErrors.email.message}</span>}
            <input className="neu-form_input" type="password" placeholder="Mật khẩu" {...registerRegister('password')} />
            {registerErrors.password && <span className="neu-error">{registerErrors.password.message}</span>}
            <button className="neu-form_button neu-button neu-submit" type="submit" disabled={isRegisterSubmitting}>ĐĂNG KÝ</button>
          </form>
        </div>

        {/* Login Form */}
        <div className="neu-container neu-b-container" id="b-container">
          <form className="neu-form" id="b-form" onSubmit={handleLoginSubmit(onLogin)}>
            <h2 className="neu-form_title neu-title">Đăng Nhập Website</h2>
            {loginError && <p role="alert" className="neu-error">{loginError}</p>}
            <div className="neu-form_icons">
              <a className="neu-form_icon-btn"><i className="fa-brands fa-facebook-f"></i></a>
              <a className="neu-form_icon-btn"><i className="fa-brands fa-linkedin-in"></i></a>
              <a className="neu-form_icon-btn"><i className="fa-brands fa-x-twitter"></i></a>
            </div>
            <span className="neu-form_span">hoặc sử dụng tài khoản email</span>
            <input className="neu-form_input" type="text" placeholder="Email" {...loginRegister('email')} />
            {loginErrors.email && <span className="neu-error">{loginErrors.email.message}</span>}
            <input className="neu-form_input" type="password" placeholder="Mật khẩu" {...loginRegister('password')} />
            {loginErrors.password && <span className="neu-error">{loginErrors.password.message}</span>}
            <a className="neu-form_link">Quên mật khẩu?</a>
            <button className="neu-form_button neu-button neu-submit" type="submit" disabled={isLoginSubmitting}>ĐĂNG NHẬP</button>
          </form>
        </div>

        {/* Switch Overlay */}
        <div className="neu-switch" id="switch-cnt">
          <div className="neu-switch_circle"></div>
          <div className="neu-switch_circle neu-switch_circle_t"></div>
          <div className="neu-switch_container" id="switch-c1">
            <h2 className="neu-switch_title neu-title">Chào mừng trở lại !</h2>
            <p className="neu-switch_description neu-description">Để giữ kết nối với chúng tôi, vui lòng đăng nhập bằng thông tin cá nhân của bạn</p>
            <button className="neu-switch_button neu-button neu-switch-btn" type="button" onClick={toggleMode}>ĐĂNG NHẬP</button>
          </div>
          <div className="neu-switch_container neu-is-hidden" id="switch-c2">
            <h2 className="neu-switch_title neu-title">Chào bạn !</h2>
            <p className="neu-switch_description neu-description">Nhập thông tin cá nhân của bạn và bắt đầu hành trình với chúng tôi</p>
            <button className="neu-switch_button neu-button neu-switch-btn" type="button" onClick={toggleMode}>ĐĂNG KÝ</button>
          </div>
        </div>
      </div>
    </div>
  );
}
