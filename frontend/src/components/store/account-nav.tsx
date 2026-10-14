import { Link, useLocation } from "react-router-dom";
import { LogOut, Package, UserRound, LockKeyhole } from "lucide-react";

const links = [[UserRound, "Thông tin cá nhân", "/tai-khoan"], [Package, "Đơn hàng", "/tai-khoan/don-hang"], [LockKeyhole, "Đổi mật khẩu", "#"]] as const;
export function AccountNav() {
  const { pathname } = useLocation();
  return <nav className="account-nav" aria-label="Tài khoản">{links.map(([Icon, label, href]) => { const isActive = href !== "#" && pathname === href; return <Link to={href} data-active={isActive} aria-current={isActive ? "page" : undefined} key={label}><Icon size={18} aria-hidden="true" />{label}</Link>; })}<button><LogOut size={18} aria-hidden="true" />Đăng xuất</button></nav>;
}
