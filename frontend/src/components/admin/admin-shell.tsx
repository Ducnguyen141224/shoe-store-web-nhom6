import * as Dialog from "@radix-ui/react-dialog";
import { ArrowUpRight, Bell, Boxes, ChevronRight, FolderTree, LayoutDashboard, Menu, Moon, PackageCheck, PanelLeftClose, PanelLeftOpen, Search, ShoppingBag, Sun, Users, X } from "lucide-react";
import { useEffect, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { apiRequest } from "@/services/http";
import { dateTime, type OrderPage } from "@/services/order-api";
import { useAuth } from "@/components/store/auth-provider";

const navItems = [
  [LayoutDashboard, "Tổng quan", "/admin", "Tổng quan cửa hàng", "Tổng quan doanh thu, đơn hàng và tồn kho."],
  [Boxes, "Sản phẩm", "/admin/san-pham", "Quản lý sản phẩm", "Danh mục sản phẩm, giá bán và tồn kho."],
  [FolderTree, "Danh mục", "/admin/danh-muc", "Danh mục", "Nhóm sản phẩm và trạng thái hiển thị tại cửa hàng."],
  [PackageCheck, "Đơn hàng", "/admin/don-hang", "Quản lý đơn hàng", "Đơn hàng, thanh toán và trạng thái giao hàng."],
  [Users, "Khách hàng", "/admin/khach-hang", "Quản lý khách hàng", "Hồ sơ khách hàng và lịch sử mua sắm."],
  [Users, "Nhân viên", "/admin/nhan-vien", "Quản lý tài khoản nhân viên", "Tạo, cập nhật, khóa và quản lý tài khoản nhân viên xử lý đơn hàng, đổi hàng."],
  [PackageCheck, "Đổi hàng", "/admin/doi-hang", "Yêu cầu đổi hàng", "Duyệt, từ chối và hoàn tất đổi size/màu cho các đơn đã giao."],
  [FolderTree, "Khuyến mãi", "/admin/khuyen-mai", "Quản lý khuyến mãi", "Quản lý đợt ưu đãi theo sản phẩm và mã giảm giá cho đơn hàng."],
  [Bell, "Liên hệ", "/admin/lien-he", "Liên hệ khách hàng", "Tiếp nhận và theo dõi các yêu cầu hỗ trợ."],
  [FolderTree, "Nội dung", "/admin/noi-dung", "Nội dung và chính sách", "Biên tập các trang thông tin của cửa hàng."],
  [Users, "Đánh giá", "/admin/danh-gia", "Đánh giá sản phẩm", "Quản lý hiển thị các đánh giá từ người mua."],
] as const;
const visibleNav = (role?: string) => navItems.filter(([, , href]) => role !== "STAFF" || href === "/admin/don-hang" || href === "/admin/doi-hang");
type AdminTheme = "light" | "dark";

function getInitialAdminTheme(): AdminTheme {
  try {
    const saved = window.localStorage.getItem("soleva-admin-theme");
    if (saved === "light" || saved === "dark") return saved;
  } catch { /* Storage is optional. */ }
  return window.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

function AdminNav({ close }: { close?: boolean }) {
  const { pathname } = useLocation();
  const { user } = useAuth();
  return <nav className="admin-nav" aria-label="Quản trị">{visibleNav(user?.role).map(([Icon, label, href]) => {
    const active = href === "/admin" ? pathname === href : pathname.startsWith(href);
    const link = <Link to={href} title={label} data-active={active} aria-current={active ? "page" : undefined}><Icon size={20} aria-hidden="true" /><span>{label}</span>{active && <ChevronRight className="admin-nav-chevron" size={15} aria-hidden="true" />}</Link>;
    return close ? <Dialog.Close asChild key={href}>{link}</Dialog.Close> : <span key={href}>{link}</span>;
  })}</nav>;
}

export function AdminShell({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  const { pathname } = useLocation();
  const [, , , title, description] = navItems.find(([, , href]) => pathname === href || (href !== "/admin" && pathname.startsWith(`${href}/`))) ?? navItems[0];
  const [theme, setTheme] = useState<AdminTheme>(getInitialAdminTheme);
  const [collapsed, setCollapsed] = useState(false);
  const [query, setQuery] = useState("");
  const notifications = useQuery({ queryKey: ["orders", "notifications"], queryFn: () => apiRequest<OrderPage>("/admin/orders?status=PENDING_CONFIRMATION&size=10"), refetchInterval: 60000 });
  const pending = notifications.data?.content.map(v => ({ code: v.order.orderCode, customer: v.order.recipientName, date: v.order.orderedAt })) ?? [];
  const results = visibleNav(user?.role).filter(([, label]) => label.toLocaleLowerCase("vi").includes(query.trim().toLocaleLowerCase("vi")));
  const toggleTheme = () => setTheme(theme === "dark" ? "light" : "dark");

  useEffect(() => {
    document.documentElement.dataset.adminTheme = theme;
    try { window.localStorage.setItem("soleva-admin-theme", theme); } catch { /* Keep the session theme. */ }
    return () => { delete document.documentElement.dataset.adminTheme; };
  }, [theme]);

  return <div className="admin-shell" data-collapsed={collapsed}>
    <a className="admin-skip-link" href="#admin-content">Đến nội dung chính</a>
    <aside className="admin-sidebar">
      <div className="admin-sidebar-head">
        <Link to="/admin" className="admin-brand" aria-label="SOLEVA quản trị"><span className="admin-brand-symbol"><ShoppingBag size={23} aria-hidden="true" /></span><span className="admin-brand-name">SOLEVA<small>Không gian quản trị</small></span></Link>
        <button className="admin-collapse" title={collapsed ? "Mở rộng thanh bên" : "Thu gọn thanh bên"} aria-label={collapsed ? "Mở rộng thanh bên" : "Thu gọn thanh bên"} aria-expanded={!collapsed} onClick={() => setCollapsed(!collapsed)}>{collapsed ? <PanelLeftOpen size={18} /> : <PanelLeftClose size={18} />}</button>
      </div>
      <div className="admin-sidebar-body"><p className="admin-nav-caption">QUẢN LÝ CỬA HÀNG</p><AdminNav /></div>
      <div className="admin-sidebar-bottom">
        <Link to="/" className="admin-exit" title="Về cửa hàng"><ArrowUpRight size={19} aria-hidden="true" /><span>Về cửa hàng</span></Link>
        <button type="button" className="admin-theme-switch" role="switch" aria-checked={theme === "dark"} aria-label="Chế độ tối" title="Chế độ tối" onClick={toggleTheme}><Moon size={19} aria-hidden="true" /><span>Chế độ tối</span><i aria-hidden="true" /></button>
        <small className="admin-sidebar-version">Hệ thống quản trị</small>
      </div>
    </aside>
    <div className="admin-workspace">
      <header className="admin-topbar">
        <Dialog.Root><Dialog.Trigger asChild><button className="admin-icon-button admin-mobile-menu" aria-label="Mở menu quản trị"><Menu size={21} /></button></Dialog.Trigger><Dialog.Portal><Dialog.Overlay className="mobile-drawer-overlay" /><Dialog.Content className="mobile-drawer admin-mobile-drawer" aria-describedby={undefined}><div className="admin-drawer-head"><Dialog.Title>SOLEVA ADMIN</Dialog.Title><Dialog.Close asChild><button className="admin-icon-button" aria-label="Đóng menu"><X size={20} /></button></Dialog.Close></div><AdminNav close /><button className="admin-theme-switch" role="switch" aria-checked={theme === "dark"} onClick={toggleTheme}><Moon size={19} /><span>Chế độ tối</span><i aria-hidden="true" /></button><Dialog.Close asChild><Link to="/" className="admin-exit"><ArrowUpRight size={19} />Về cửa hàng</Link></Dialog.Close></Dialog.Content></Dialog.Portal></Dialog.Root>
        <div className="admin-topbar-title"><h1 id="admin-page-title">{title}</h1><p>{description}</p></div>
        <div className="admin-global-search"><label className="admin-search"><Search size={18} aria-hidden="true" /><span className="sr-only">Tìm trang quản trị</span><input type="search" placeholder="Tìm trang quản trị..." value={query} onChange={event => setQuery(event.target.value)} onKeyDown={event => { if (event.key === "Escape") setQuery(""); }} /></label>{query.trim() && <div className="admin-search-results" aria-label="Kết quả tìm trang">{results.length ? results.map(([Icon, label, href]) => <Link key={href} to={href} onClick={() => setQuery("")}><Icon size={17} />{label}<ChevronRight size={15} /></Link>) : <p>Không tìm thấy trang phù hợp.</p>}</div>}</div>
        <div className="admin-topbar-actions">
          <Link className="admin-primary-action admin-topbar-cta" to="/admin/don-hang" aria-label="Xử lý đơn hàng" title="Xử lý đơn hàng"><PackageCheck size={17} aria-hidden="true" /><span>Xử lý đơn hàng</span></Link>
          <button className="admin-icon-button admin-mobile-theme" title="Đổi giao diện sáng/tối" aria-label="Đổi giao diện sáng/tối" onClick={toggleTheme}>{theme === "dark" ? <Sun size={19} /> : <Moon size={19} />}</button>
          <Dialog.Root><Dialog.Trigger asChild><button className="admin-icon-button admin-notification-trigger" title="Thông báo" aria-label={`Thông báo, ${pending.length} đơn chờ xác nhận`}><Bell size={20} /><i aria-hidden="true" /></button></Dialog.Trigger><Dialog.Portal><Dialog.Overlay className="admin-product-dialog-overlay" /><Dialog.Content className="admin-product-dialog admin-notification-dialog"><header className="admin-product-dialog-head"><div><Dialog.Title>Thông báo cửa hàng</Dialog.Title><Dialog.Description>Đơn hàng đang chờ xác nhận trong hệ thống.</Dialog.Description></div><Dialog.Close asChild><button className="admin-icon-button" aria-label="Đóng thông báo"><X size={20} /></button></Dialog.Close></header><div className="admin-notification-list">{pending.length ? pending.map(order => <Dialog.Close asChild key={order.code}><Link to="/admin/don-hang"><span className="admin-notification-icon"><PackageCheck size={21} /></span><span><strong>{order.code} chờ xác nhận</strong><small>{order.customer} · {dateTime(order.date)}</small></span><ChevronRight size={18} /></Link></Dialog.Close>) : <p>Không có đơn hàng chờ xác nhận.</p>}</div></Dialog.Content></Dialog.Portal></Dialog.Root>
          <div className="admin-user"><span className="admin-avatar">{user?.fullName.trim().charAt(0).toLocaleUpperCase("vi")}</span><span><strong>{user?.fullName}</strong><small>{user?.role === "STAFF" ? "Nhân viên" : "Quản trị viên"}</small></span></div>
        </div>
      </header>
      <main id="admin-content" className="admin-main" aria-labelledby="admin-page-title" tabIndex={-1}>{children}</main>
      <footer className="admin-workspace-footer"><span>Không gian vận hành cửa hàng</span></footer>
    </div>
  </div>;
}
