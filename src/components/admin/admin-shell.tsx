import * as Dialog from "@radix-ui/react-dialog";
import { Boxes, FolderTree, Gauge, LogOut, Menu, PackageCheck, Search, ShoppingBag, Users, X } from "lucide-react";
import { Link, useLocation } from "react-router-dom";

const navItems = [[Gauge, "Dashboard", "/admin"], [Boxes, "Sản phẩm", "/admin/san-pham"], [FolderTree, "Danh mục", "/admin/danh-muc"], [PackageCheck, "Đơn hàng", "/admin/don-hang"], [Users, "Khách hàng", "/admin/khach-hang"]] as const;

function AdminNav({ close }: { close?: boolean }) {
  const { pathname } = useLocation();
  return <nav className="admin-nav" aria-label="Quản trị">{navItems.map(([Icon, label, href]) => { const link = <Link to={href} data-active={pathname === href}><Icon size={18} aria-hidden="true" />{label}</Link>; return close ? <Dialog.Close asChild key={href}>{link}</Dialog.Close> : <span key={href}>{link}</span>; })}</nav>;
}

export function AdminShell({ children }: { children: React.ReactNode }) {
  return (
    <div className="admin-shell">
      <aside className="admin-sidebar"><Link to="/admin" className="admin-brand"><ShoppingBag size={22} aria-hidden="true" /><span>SOLEVA</span><small>ADMIN</small></Link><AdminNav /><Link to="/" className="admin-exit"><LogOut size={18} aria-hidden="true" />Về cửa hàng</Link></aside>
      <div className="admin-workspace">
        <header className="admin-topbar">
          <Dialog.Root><Dialog.Trigger asChild><button className="icon-button admin-mobile-menu" aria-label="Mở menu quản trị"><Menu size={21} aria-hidden="true" /></button></Dialog.Trigger><Dialog.Portal><Dialog.Overlay className="mobile-drawer-overlay" /><Dialog.Content className="mobile-drawer admin-mobile-drawer" aria-describedby={undefined}><div className="flex items-center justify-between"><Dialog.Title className="brand">SOLEVA ADMIN</Dialog.Title><Dialog.Close asChild><button className="icon-button" aria-label="Đóng menu"><X size={21} aria-hidden="true" /></button></Dialog.Close></div><AdminNav close /></Dialog.Content></Dialog.Portal></Dialog.Root>
          <label className="admin-search"><Search size={17} aria-hidden="true" /><span className="sr-only">Tìm trong quản trị</span><input type="search" placeholder="Tìm sản phẩm, đơn hàng..." /></label>
          <button className="admin-user"><span>DN</span><span><strong>Đức Nguyễn</strong><small>Quản trị viên</small></span></button>
        </header>
        <main className="admin-main">{children}</main>
      </div>
    </div>
  );
}
