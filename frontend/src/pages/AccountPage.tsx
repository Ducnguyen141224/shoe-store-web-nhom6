import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useLocation } from "react-router-dom";
import { z } from "zod";

import { AccountNav } from "@/components/store/account-nav";
import { useAuth } from "@/components/store/auth-provider";
import { Button } from "@/components/ui/button";
import { beginSocialLink, getSocialLinks, getSocialProviders, updateProfile,
  type SocialProvider } from "@/services/auth";
import { ApiError } from "@/services/http";

const schema = z.object({
  fullName: z.string().trim().min(2, "Vui lòng nhập họ và tên."),
  phone: z.string().refine((value) => !value || /^(0|\+84)[0-9]{9}$/.test(value), "Số điện thoại chưa hợp lệ."),
  address: z.string().trim(),
  dateOfBirth: z.string(),
});
type Values = z.infer<typeof schema>;

export default function AccountPage() {
  const { user, setUser } = useAuth();
  const location = useLocation();
  const socialProviders = useQuery({ queryKey: ["auth", "social-providers"],
    queryFn: getSocialProviders, retry: false });
  const socialLinks = useQuery({ queryKey: ["social-links", user?.id],
    queryFn: getSocialLinks, enabled: !!user, retry: false });
  const [linking, setLinking] = useState<string | null>(null);
  const [linkError, setLinkError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    values: {
      fullName: user?.fullName ?? "",
      phone: user?.phone ?? "",
      address: user?.address ?? "",
      dateOfBirth: user?.dateOfBirth ?? "",
    },
  });

  const save = async (values: Values) => {
    setError(null);
    setMessage(null);
    try {
      const updated = await updateProfile({ ...values, dateOfBirth: values.dateOfBirth || null });
      setUser(updated);
      setMessage("Thông tin cá nhân đã được lưu.");
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không lưu được thông tin.");
    }
  };

  const linkSocial = async (provider: SocialProvider) => {
    setLinkError(null);
    setLinking(provider.id);
    try {
      const authorizationUrl = await beginSocialLink(provider.id);
      window.location.assign(authorizationUrl);
    } catch (cause) {
      setLinkError(cause instanceof ApiError ? cause.message : "Không bắt đầu được liên kết.");
      setLinking(null);
    }
  };

  const socialParams = new URLSearchParams(location.search);
  const socialError = socialParams.get("socialError");

  return <div className="shell account-page">
    <AccountNav />
    <section className="account-content">
      <header><h1>Thông tin cá nhân</h1><p>Cập nhật thông tin liên hệ và địa chỉ nhận hàng.</p></header>
      {error && <p className="field-error" role="alert">{error}</p>}
      {message && <p className="auth-success" role="status">{message}</p>}
      <form className="profile-form" onSubmit={form.handleSubmit(save)} noValidate>
        <div className="field">
          <label htmlFor="profile-name">Họ và tên</label>
          <input id="profile-name" autoComplete="name" required aria-invalid={!!form.formState.errors.fullName}
            aria-describedby={form.formState.errors.fullName ? "profile-name-error" : undefined}
            {...form.register("fullName")} />
          {form.formState.errors.fullName && <span id="profile-name-error" className="field-error">{form.formState.errors.fullName.message}</span>}
        </div>
        <div className="field">
          <label htmlFor="profile-email">Email</label>
          <input id="profile-email" type="email" value={user?.email ?? ""} readOnly />
          <small>Đổi email trong mục “Đổi email” bên cạnh.</small>
        </div>
        <div className="field">
          <label htmlFor="profile-phone">Số điện thoại</label>
          <input id="profile-phone" type="tel" autoComplete="tel"
            aria-invalid={!!form.formState.errors.phone}
            aria-describedby={form.formState.errors.phone ? "profile-phone-error" : undefined}
            {...form.register("phone")} />
          {form.formState.errors.phone && <span id="profile-phone-error" className="field-error">{form.formState.errors.phone.message}</span>}
        </div>
        <div className="field">
          <label htmlFor="profile-dob">Ngày sinh</label>
          <input id="profile-dob" type="date" {...form.register("dateOfBirth")} />
        </div>
        <div className="field form-span">
          <label htmlFor="profile-address">Địa chỉ</label>
          <input id="profile-address" autoComplete="street-address"
            aria-invalid={!!form.formState.errors.address}
            aria-describedby={form.formState.errors.address ? "profile-address-error" : undefined}
            {...form.register("address")} />
          {form.formState.errors.address && <span id="profile-address-error" className="field-error">{form.formState.errors.address.message}</span>}
        </div>
        <Button type="submit" variant="cobalt" disabled={form.formState.isSubmitting}>
          {form.formState.isSubmitting ? "Đang lưu..." : "Lưu thay đổi"}
        </Button>
      </form>
      {(socialProviders.data?.length ?? 0) > 0 && <section className="social-links" aria-labelledby="social-links-title">
        <h2 id="social-links-title">Tài khoản liên kết</h2>
        <p>Liên kết Google để dùng cách đăng nhập này cho tài khoản SOLEVA hiện tại.</p>
        {socialParams.get("social") === "linked" &&
          <p className="auth-success" role="status">Đã liên kết tài khoản mạng xã hội.</p>}
        {socialError && <p className="field-error" role="alert">
          {socialError === "email" ? "Nhà cung cấp chưa chia sẻ email hợp lệ. Hãy cấp quyền email rồi thử lại."
            : socialError === "link-conflict" ? "Tài khoản mạng xã hội đã liên kết với tài khoản khác."
              : "Không liên kết được. Vui lòng thử lại."}
        </p>}
        {linkError && <p className="field-error" role="alert">{linkError}</p>}
        <div className="social-links-actions">{socialProviders.data?.map((provider) => {
          const linked = socialLinks.data?.includes(provider.id) ?? false;
          return <Button key={provider.id} type="button" variant="outline"
            disabled={linked || linking !== null} onClick={() => void linkSocial(provider)}>
            {linked ? `Đã liên kết ${provider.name}` : linking === provider.id
              ? `Đang mở ${provider.name}...` : `Liên kết ${provider.name}`}
          </Button>;
        })}</div>
      </section>}
    </section>
  </div>;
}
