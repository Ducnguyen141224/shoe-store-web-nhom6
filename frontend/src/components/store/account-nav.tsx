import { useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { LogOut, Mail, Package, UserRound, LockKeyhole } from "lucide-react";

import { useAuth } from "@/components/store/auth-provider";
import { ApiError } from "@/services/http";

const links = [
  [UserRound, "Thông tin cá nhân", "/tai-khoan"],
  [Package, "Đơn hàng", "/tai-khoan/don-hang"],
  [LockKeyhole, "Đổi mật khẩu", "/tai-khoan/mat-khau"],
  [Mail, "Đổi email", "/tai-khoan/email"],
] as const;

export function AccountNav() {
  const { pathname } = useLocation();
  const auth = useAuth();
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const logout = async () => {
    setBusy(true);
    setError(null);
    try {
      await auth.logout({ message: "Bạn đã đăng xuất.", returnTo: "/" });
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không đăng xuất được.");
      setBusy(false);
    }
  };

  return <nav className="account-nav" aria-label="Tài khoản">
    {links.map(([Icon, label, href]) => {
      const active = pathname === href;
      const visibleLabel = href === "/tai-khoan/mat-khau" && auth.user?.hasPassword === false
        ? "Tạo mật khẩu" : label;
      return <Link to={href} data-active={active} aria-current={active ? "page" : undefined} key={href}>
        <Icon size={18} aria-hidden="true" />{visibleLabel}
      </Link>;
    })}
    <button type="button" onClick={logout} disabled={busy}>
      <LogOut size={18} aria-hidden="true" />{busy ? "Đang đăng xuất..." : "Đăng xuất"}
    </button>
    {error && <p className="field-error" role="alert">{error}</p>}
  </nav>;
}
