import * as Dialog from "@radix-ui/react-dialog";
import { ArrowRight, ChevronDown, Heart, Menu, Search, ShoppingBag, UserRound, X } from "lucide-react";
import { useRef, useState } from "react";
import { Link, useLocation } from "react-router-dom";

import { useCart } from "@/components/store/cart-context";
import { useAuth } from "@/components/store/auth-provider";
import { useCategories } from "@/services/catalog";
import "./store-header.css";

const filterLinks = [
  ["Nam", "/san-pham?gioi-tinh=nam", "gioi-tinh", "nam"],
  ["Nữ", "/san-pham?gioi-tinh=nu", "gioi-tinh", "nu"],
  ["Sản phẩm mới", "/san-pham?sap-xep=moi", "sap-xep", "moi"],
] as const;

export function Header() {
  const { count } = useCart();
  const { user } = useAuth();
  const categories = useCategories();
  const categoryLinks = categories.data?.items.map(({ id, name }) => ({
    id,
    name,
    to: `/san-pham?categoryId=${id}`,
  })) ?? [];
  const categoryStatus = !categoryLinks.length && (
    <p className="nav-category-status" role="status">
      {categories.isPending ? "Đang tải danh mục…" : categories.isError ? "Không tải được danh mục." : "Chưa có danh mục."}
    </p>
  );
  const { pathname, search } = useLocation();
  const [isProductsOpen, setIsProductsOpen] = useState(false);
  const productsTriggerRef = useRef<HTMLButtonElement>(null);
  const searchParams = new URLSearchParams(search);
  const hasTopLevelFilter = searchParams.has("gioi-tinh") || searchParams.has("sap-xep");
  const isProductsActive = pathname.startsWith("/san-pham") && !hasTopLevelFilter;

  const closeProductsMenu = () => setIsProductsOpen(false);
  const handleProductsKeyDown = (event: React.KeyboardEvent<HTMLDivElement>) => {
    if (event.key !== "Escape") return;
    closeProductsMenu();
    productsTriggerRef.current?.focus();
  };

  return (
    <header className="site-header store-glass-header" data-home={pathname === "/"}>
      <div className="shell header-inner">
        <Dialog.Root>
          <Dialog.Trigger asChild>
            <button className="icon-button mobile-menu-trigger" aria-label="Mở menu"><Menu size={22} aria-hidden="true" /></button>
          </Dialog.Trigger>
          <Dialog.Portal>
            <Dialog.Overlay className="mobile-drawer-overlay" />
            <Dialog.Content className="mobile-drawer" aria-describedby={undefined}>
              <div className="flex items-center justify-between">
                <Dialog.Title className="brand">SOLEVA</Dialog.Title>
                <Dialog.Close asChild><button className="icon-button" aria-label="Đóng menu"><X size={22} aria-hidden="true" /></button></Dialog.Close>
              </div>
              <nav className="drawer-nav" aria-label="Menu di động">
                <Dialog.Close asChild><Link to="/">Trang chủ</Link></Dialog.Close>
                <span className="drawer-nav-label">Danh mục sản phẩm</span>
                <Dialog.Close asChild><Link to="/san-pham">Tất cả sản phẩm</Link></Dialog.Close>
                {categoryStatus}
                {categoryLinks.map(({ id, name, to }) => (
                  <Dialog.Close asChild key={id}>
                    <Link className="drawer-category-link" to={to}>{name}</Link>
                  </Dialog.Close>
                ))}
                {filterLinks.map(([label, href]) => <Dialog.Close asChild key={label}><Link to={href}>{label}</Link></Dialog.Close>)}
                {(user?.role === "ADMIN" || user?.role === "STAFF") && <Dialog.Close asChild><Link to="/admin">{user.role === "STAFF" ? "Vận hành" : "Admin"}</Link></Dialog.Close>}
                <Dialog.Close asChild><Link to="/tai-khoan">Tài khoản</Link></Dialog.Close>
              </nav>
            </Dialog.Content>
          </Dialog.Portal>
        </Dialog.Root>

        <Link to="/" className="brand" aria-label="SOLEVA, trang chủ">SOLEVA</Link>

        <nav className="desktop-nav" aria-label="Điều hướng chính">
          <Link className="desktop-nav-link" data-active={pathname === "/"} aria-current={pathname === "/" ? "page" : undefined} to="/">Trang chủ</Link>

          <div
            className="nav-dropdown"
            data-open={isProductsOpen}
            onMouseEnter={() => setIsProductsOpen(true)}
            onMouseLeave={closeProductsMenu}
            onBlur={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) closeProductsMenu(); }}
            onKeyDown={handleProductsKeyDown}
          >
            <Link
              to="/san-pham"
              className="desktop-nav-link nav-products-link"
              data-active={isProductsActive}
              aria-current={pathname === "/san-pham" && !search ? "page" : undefined}
              onClick={closeProductsMenu}
            >Sản phẩm</Link>
            <button
              ref={productsTriggerRef}
              type="button"
              className="desktop-nav-link nav-menu-trigger"
              data-active={isProductsActive}
              aria-expanded={isProductsOpen}
              aria-controls="products-submenu"
              aria-label="Mở danh mục sản phẩm"
              onClick={() => setIsProductsOpen(true)}
            >
              <ChevronDown size={15} aria-hidden="true" />
            </button>
            <div id="products-submenu" className="nav-submenu" aria-label="Danh mục sản phẩm">
              <Link className="nav-submenu-link nav-submenu-all" to="/san-pham" onClick={closeProductsMenu}>
                Tất cả sản phẩm <ArrowRight size={17} aria-hidden="true" />
              </Link>
              {categoryStatus}
              <div className="nav-submenu-categories">
                {categoryLinks.map(({ id, name, to }) => (
                  <Link className="nav-submenu-link" to={to} onClick={closeProductsMenu} key={id}>{name}</Link>
                ))}
              </div>
            </div>
          </div>

          {filterLinks.map(([label, href, parameter, value]) => {
            const isActive = pathname === "/san-pham" && searchParams.get(parameter) === value;
            return <Link className="desktop-nav-link nav-optional" data-active={isActive} aria-current={isActive ? "page" : undefined} to={href} key={label}>{label}</Link>;
          })}
          {(user?.role === "ADMIN" || user?.role === "STAFF") && <Link className="desktop-nav-link" to="/admin">{user.role === "STAFF" ? "Vận hành" : "Admin"}</Link>}
        </nav>

        <div className="header-actions">
          <Link to="/san-pham" className="icon-button" aria-label="Tìm kiếm sản phẩm"><Search size={21} aria-hidden="true" /></Link>
          <Link to="/yeu-thich" className="icon-button wish-link" aria-label="Sản phẩm yêu thích"><Heart size={21} aria-hidden="true" /></Link>
          <Link to="/tai-khoan" className="icon-button account-link" aria-label="Tài khoản"><UserRound size={21} aria-hidden="true" /></Link>
          <Link to="/gio-hang" className="icon-button cart-link" aria-label={`Giỏ hàng có ${count} sản phẩm`}>
            <ShoppingBag size={21} aria-hidden="true" />
            <span className="cart-label">Giỏ hàng</span>
            {count > 0 && <span className="cart-count" aria-hidden="true">{count}</span>}
          </Link>
        </div>
      </div>
    </header>
  );
}
