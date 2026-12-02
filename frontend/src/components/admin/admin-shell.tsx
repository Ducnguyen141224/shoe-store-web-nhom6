import * as Dialog from "@radix-ui/react-dialog";
import { AlertCircle, ArrowUpRight, Bell, BellRing, Boxes, ChevronRight, FolderTree, LayoutDashboard, Menu, MessageSquare, Moon, PackageCheck, PanelLeftClose, PanelLeftOpen, RotateCcw, Search, ShoppingBag, Sun, Undo2, Users, Wallet, X, XCircle } from "lucide-react";
import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { apiRequest } from "@/services/http";
import { afterSalesApi, type PendingCounts } from "@/services/after-sales";
import { dateTime, type OrderPage } from "@/services/order-api";
import { getAdminSupportUnreadCount } from "@/services/support-chat";
import { useAuth } from "@/components/store/auth-provider";

const navItems = [
  [LayoutDashboard, "Tổng quan", "/admin", "Tổng quan cửa hàng", "Tổng quan doanh thu, đơn hàng và tồn kho."],
  [Boxes, "Sản phẩm", "/admin/san-pham", "Quản lý sản phẩm", "Danh mục sản phẩm, giá bán và tồn kho."],
  [FolderTree, "Danh mục", "/admin/danh-muc", "Danh mục", "Nhóm sản phẩm và trạng thái hiển thị tại cửa hàng."],
  [Users, "Khách hàng", "/admin/khach-hang", "Quản lý khách hàng", "Hồ sơ khách hàng và lịch sử mua sắm."],
  [PackageCheck, "Hủy / Đổi / Trả", "/admin/hau-mai", "Duyệt đơn và yêu cầu khách hàng", "Tiếp nhận yêu cầu hủy, đổi, trả hàng và theo dõi hoàn tiền."],
  [MessageSquare, "Tin nhắn", "/admin/tin-nhan", "Tin nhắn khách hàng", ""],
  [FolderTree, "Khuyến mãi", "/admin/khuyen-mai", "Quản lý khuyến mãi", "Quản lý đợt ưu đãi theo sản phẩm và mã giảm giá cho đơn hàng."],
] as const;
type AdminTheme = "light" | "dark";
type PendingSnapshot = Pick<PendingCounts, "orders" | "paymentClaims" | "cancel" | "exchange" | "returns" | "refunds">;
const AUTO_HIDE_MS = 6000;

function getInitialAdminTheme(): AdminTheme {
  try {
    const saved = window.localStorage.getItem("soleva-admin-theme");
    if (saved === "light" || saved === "dark") return saved;
  } catch { /* Storage is optional. */ }
  return window.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

function AdminNav({ close, afterSalesCount = 0, unreadChatCount = 0 }: { close?: boolean; afterSalesCount?: number; unreadChatCount?: number }) {
  const { pathname } = useLocation();
  return <nav className="admin-nav" aria-label="Quản trị">{navItems.map(([Icon, label, href]) => {
    const active = href === "/admin" ? pathname === href : pathname.startsWith(href);
    const rawCount = href === "/admin/hau-mai" ? afterSalesCount : href === "/admin/tin-nhan" ? unreadChatCount : 0;
    const badge = rawCount > 0 ? (rawCount > 99 ? "99+" : rawCount) : null;
    const link = <Link to={href} title={label} data-active={active} aria-current={active ? "page" : undefined}><Icon size={20} aria-hidden="true" /><span>{label}</span>{badge !== null && <span className="admin-nav-badge">{badge}</span>}{active && <ChevronRight className="admin-nav-chevron" size={15} aria-hidden="true" />}</Link>;
    return close ? <Dialog.Close asChild key={href}>{link}</Dialog.Close> : <span key={href}>{link}</span>;
  })}</nav>;
}

export function AdminShell({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const { pathname } = useLocation();
  const [, , , title, description] = navItems.find(([, , href]) => pathname === href || (href !== "/admin" && pathname.startsWith(`${href}/`))) ?? navItems[0];
  const [theme, setTheme] = useState<AdminTheme>(getInitialAdminTheme);
  const [collapsed, setCollapsed] = useState(false);
  const [query, setQuery] = useState("");
  const lastSnapshotRef = useRef<PendingSnapshot | null>(null);
  const lastUserIdRef = useRef<string | number | null>(null);
  const [toastMode, setToastMode] = useState<"initial" | "new" | null>(null);
  const [toastKey, setToastKey] = useState(0);
  const [toastPaused, setToastPaused] = useState(false);
  const remainingRef = useRef(AUTO_HIDE_MS);
  const notifications = useQuery({ queryKey: ["orders", "notifications"], queryFn: () => apiRequest<OrderPage>("/admin/orders?status=PENDING_CONFIRMATION&size=10"), refetchInterval: 10000, refetchIntervalInBackground: true });
  const countsQuery = useQuery({ queryKey: ["after-sales", "pending-counts"], queryFn: () => afterSalesApi.pendingCounts(), refetchInterval: 3000, refetchIntervalInBackground: true });
  const chatUnreadQuery = useQuery({ queryKey: ["support-chat", "admin-unread"], queryFn: () => getAdminSupportUnreadCount(), refetchInterval: 10000, refetchIntervalInBackground: true });
  const unreadChatCount = chatUnreadQuery.data?.unreadCount ?? 0;
  const counts = countsQuery.data;
  const totalUnhandled = counts ? counts.orders + counts.paymentClaims + counts.cancel + counts.exchange + counts.returns + counts.refunds : 0;
  const totalBellCount = totalUnhandled + unreadChatCount;
  const pendingItems = counts ? [
    { key: "orders", count: counts.orders, label: "đơn chờ xác nhận", to: "/admin/hau-mai?tab=orders&status=PENDING_CONFIRMATION", Icon: PackageCheck },
    { key: "paymentClaims", count: counts.paymentClaims, label: "khiếu nại thanh toán QR", to: "/admin/hau-mai?tab=orders&status=&claim=REPORTED", Icon: AlertCircle },
    { key: "cancel", count: counts.cancel, label: "yêu cầu hủy", to: "/admin/hau-mai?tab=cancel&status=REQUESTED", Icon: XCircle },
    { key: "exchange", count: counts.exchange, label: "đổi hàng", to: "/admin/hau-mai?tab=exchange", Icon: RotateCcw },
    { key: "returns", count: counts.returns, label: "trả hàng", to: "/admin/hau-mai?tab=return", Icon: Undo2 },
    { key: "refunds", count: counts.refunds, label: "chờ hoàn tiền", to: "/admin/hau-mai?tab=refunds", Icon: Wallet },
  ].filter(item => item.count > 0) : [];
  const pending = (notifications.data?.content ?? [])
    .filter(v => v.order.paymentMethod === "COD" || v.payment?.status === "PAID")
    .map(v => ({ code: v.order.orderCode, customer: v.order.recipientName, date: v.order.orderedAt }));
  const results = navItems.filter(([, label]) => label.toLocaleLowerCase("vi").includes(query.trim().toLocaleLowerCase("vi")));
  const toggleTheme = () => setTheme(theme === "dark" ? "light" : "dark");

  const closeToast = useCallback(() => {
    setToastMode(null);
    setToastPaused(false);
  }, []);

  const handleCountsUpdate = useCallback((nextCounts: PendingCounts | undefined, currentUserId: string | number | undefined) => {
    if (!currentUserId || !nextCounts) return;
    if (lastUserIdRef.current !== currentUserId) {
      lastUserIdRef.current = currentUserId;
      lastSnapshotRef.current = null;
    }
    const nextTotal = nextCounts.orders + nextCounts.paymentClaims + nextCounts.cancel + nextCounts.exchange + nextCounts.returns + nextCounts.refunds;
    if (nextTotal === 0) {
      lastSnapshotRef.current = { orders: 0, paymentClaims: 0, cancel: 0, exchange: 0, returns: 0, refunds: 0 };
      closeToast();
      return;
    }
    const currentSnapshot: PendingSnapshot = {
      orders: nextCounts.orders,
      paymentClaims: nextCounts.paymentClaims,
      cancel: nextCounts.cancel,
      exchange: nextCounts.exchange,
      returns: nextCounts.returns,
      refunds: nextCounts.refunds,
    };
    const prev = lastSnapshotRef.current;
    const hasIncrease = prev !== null && (
      currentSnapshot.orders > prev.orders
      || currentSnapshot.paymentClaims > prev.paymentClaims
      || currentSnapshot.cancel > prev.cancel
      || currentSnapshot.exchange > prev.exchange
      || currentSnapshot.returns > prev.returns
      || currentSnapshot.refunds > prev.refunds
    );
    lastSnapshotRef.current = currentSnapshot;
    if (prev === null || hasIncrease) {
      remainingRef.current = AUTO_HIDE_MS;
      setToastPaused(false);
      setToastMode(hasIncrease ? "new" : "initial");
      setToastKey(value => value + 1);
    }
  }, [closeToast]);

  useEffect(() => {
    const existing = queryClient.getQueryData<PendingCounts>(["after-sales", "pending-counts"]);
    let initTimer: number | undefined;
    if (user?.id && existing && (lastSnapshotRef.current === null || lastUserIdRef.current !== user.id)) {
      initTimer = window.setTimeout(() => handleCountsUpdate(existing, user.id), 0);
    }
    const unsubscribe = queryClient.getQueryCache().subscribe(event => {
      if (
        event.type === "updated"
        && event.action.type === "success"
        && event.query.queryKey[0] === "after-sales"
        && event.query.queryKey[1] === "pending-counts"
      ) {
        handleCountsUpdate(event.query.state.data as PendingCounts | undefined, user?.id);
      }
    });
    return () => {
      if (initTimer !== undefined) window.clearTimeout(initTimer);
      unsubscribe();
    };
  }, [handleCountsUpdate, queryClient, user?.id]);

  useEffect(() => {
    if (!toastMode || toastPaused) return;
    const startedAt = Date.now();
    const timer = window.setTimeout(closeToast, remainingRef.current);
    return () => {
      window.clearTimeout(timer);
      remainingRef.current = Math.max(0, remainingRef.current - (Date.now() - startedAt));
    };
  }, [closeToast, toastKey, toastMode, toastPaused]);

  useEffect(() => {
    if (!toastMode) return;
    const onEscape = (event: KeyboardEvent) => { if (event.key === "Escape") closeToast(); };
    window.addEventListener("keydown", onEscape);
    return () => window.removeEventListener("keydown", onEscape);
  }, [closeToast, toastMode]);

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
      <div className="admin-sidebar-body"><p className="admin-nav-caption">QUẢN LÝ CỬA HÀNG</p><AdminNav afterSalesCount={totalUnhandled} unreadChatCount={unreadChatCount} /></div>
      <div className="admin-sidebar-bottom">
        <Link to="/" className="admin-exit" title="Về cửa hàng"><ArrowUpRight size={19} aria-hidden="true" /><span>Về cửa hàng</span></Link>
        <button type="button" className="admin-theme-switch" role="switch" aria-checked={theme === "dark"} aria-label="Chế độ tối" title="Chế độ tối" onClick={toggleTheme}><Moon size={19} aria-hidden="true" /><span>Chế độ tối</span><i aria-hidden="true" /></button>
        <small className="admin-sidebar-version">Hệ thống quản trị</small>
      </div>
    </aside>
    <div className="admin-workspace">
      <header className="admin-topbar">
        <Dialog.Root><Dialog.Trigger asChild><button className="admin-icon-button admin-mobile-menu" aria-label="Mở menu quản trị"><Menu size={21} /></button></Dialog.Trigger><Dialog.Portal><Dialog.Overlay className="mobile-drawer-overlay" /><Dialog.Content className="mobile-drawer admin-mobile-drawer" aria-describedby={undefined}><div className="admin-drawer-head"><Dialog.Title>SOLEVA ADMIN</Dialog.Title><Dialog.Close asChild><button className="admin-icon-button" aria-label="Đóng menu"><X size={20} /></button></Dialog.Close></div><AdminNav close afterSalesCount={totalUnhandled} unreadChatCount={unreadChatCount} /><button className="admin-theme-switch" role="switch" aria-checked={theme === "dark"} onClick={toggleTheme}><Moon size={19} /><span>Chế độ tối</span><i aria-hidden="true" /></button><Dialog.Close asChild><Link to="/" className="admin-exit"><ArrowUpRight size={19} />Về cửa hàng</Link></Dialog.Close></Dialog.Content></Dialog.Portal></Dialog.Root>
        <div className="admin-topbar-title"><h1 id="admin-page-title">{title}</h1>{description && <p>{description}</p>}</div>
        <div className="admin-global-search"><label className="admin-search"><Search size={18} aria-hidden="true" /><span className="sr-only">Tìm trang quản trị</span><input type="search" placeholder="Tìm trang quản trị..." value={query} onChange={event => setQuery(event.target.value)} onKeyDown={event => { if (event.key === "Escape") setQuery(""); }} /></label>{query.trim() && <div className="admin-search-results" aria-label="Kết quả tìm trang">{results.length ? results.map(([Icon, label, href]) => <Link key={href} to={href} onClick={() => setQuery("")}><Icon size={17} />{label}<ChevronRight size={15} /></Link>) : <p>Không tìm thấy trang phù hợp.</p>}</div>}</div>
        <div className="admin-topbar-actions">
          <Link className="admin-primary-action admin-topbar-cta" to="/admin/hau-mai?tab=orders" aria-label="Xử lý đơn hàng" title="Xử lý đơn hàng"><PackageCheck size={17} aria-hidden="true" /><span>Xử lý đơn hàng</span></Link>
          <button className="admin-icon-button admin-mobile-theme" title="Đổi giao diện sáng/tối" aria-label="Đổi giao diện sáng/tối" onClick={toggleTheme}>{theme === "dark" ? <Sun size={19} /> : <Moon size={19} />}</button>
          <Dialog.Root><Dialog.Trigger asChild><button className="admin-icon-button admin-notification-trigger" title="Thông báo" aria-label={`Thông báo, ${totalBellCount} mục chờ xử lý`}><Bell size={20} />{totalBellCount > 0 && <span className="admin-bell-badge">{totalBellCount > 99 ? "99+" : totalBellCount}</span>}</button></Dialog.Trigger><Dialog.Portal><Dialog.Overlay className="admin-product-dialog-overlay" /><Dialog.Content className="admin-product-dialog admin-notification-dialog"><header className="admin-product-dialog-head"><div><Dialog.Title>Thông báo xử lý ({totalBellCount})</Dialog.Title><Dialog.Description>Các đơn hàng, tin nhắn và yêu cầu hậu mãi đang chờ xử lý.</Dialog.Description></div><Dialog.Close asChild><button className="admin-icon-button" aria-label="Đóng thông báo"><X size={20} /></button></Dialog.Close></header><div className="admin-notification-list">
            {unreadChatCount > 0 && <Dialog.Close asChild><Link to="/admin/tin-nhan"><span className="admin-notification-icon"><MessageSquare size={20} /></span><span><strong>{unreadChatCount} tin nhắn khách hàng chưa đọc</strong><small>Chuyển tới hộp thư phản hồi trực tiếp</small></span><ChevronRight size={18} /></Link></Dialog.Close>}
            {counts && counts.paymentClaims > 0 && <Dialog.Close asChild><Link to="/admin/hau-mai?tab=orders&status=&claim=REPORTED"><span className="admin-notification-icon"><AlertCircle size={20} /></span><span><strong>{counts.paymentClaims} khiếu nại thanh toán QR</strong><small>Khách báo đã chuyển khoản · Chuyển tới kiểm tra</small></span><ChevronRight size={18} /></Link></Dialog.Close>}
            {counts && counts.cancel > 0 && <Dialog.Close asChild><Link to="/admin/hau-mai?tab=cancel"><span className="admin-notification-icon"><XCircle size={20} /></span><span><strong>{counts.cancel} yêu cầu hủy đơn chờ duyệt</strong><small>Chuyển tới tab Yêu cầu hủy</small></span><ChevronRight size={18} /></Link></Dialog.Close>}
            {counts && counts.exchange > 0 && <Dialog.Close asChild><Link to="/admin/hau-mai?tab=exchange"><span className="admin-notification-icon"><RotateCcw size={20} /></span><span><strong>{counts.exchange} yêu cầu đổi hàng chưa hoàn tất</strong><small>Chuyển tới tab Đổi hàng</small></span><ChevronRight size={18} /></Link></Dialog.Close>}
            {counts && counts.returns > 0 && <Dialog.Close asChild><Link to="/admin/hau-mai?tab=return"><span className="admin-notification-icon"><Undo2 size={20} /></span><span><strong>{counts.returns} yêu cầu trả hàng chưa hoàn tất</strong><small>Chuyển tới tab Trả hàng</small></span><ChevronRight size={18} /></Link></Dialog.Close>}
            {counts && counts.refunds > 0 && <Dialog.Close asChild><Link to="/admin/hau-mai?tab=refunds"><span className="admin-notification-icon"><Wallet size={20} /></span><span><strong>{counts.refunds} khoản tiền đang chờ hoàn</strong><small>Chuyển tới tab Hoàn tiền</small></span><ChevronRight size={18} /></Link></Dialog.Close>}
            {pending.map(order => <Dialog.Close asChild key={order.code}><Link to={`/admin/hau-mai?tab=orders&status=&q=${encodeURIComponent(order.code)}`}><span className="admin-notification-icon"><PackageCheck size={20} /></span><span><strong>Đơn {order.code} chờ xác nhận</strong><small>{order.customer} · {dateTime(order.date)}</small></span><ChevronRight size={18} /></Link></Dialog.Close>)}
            {totalBellCount === 0 && !pending.length && <p>Không có yêu cầu nào đang chờ xử lý.</p>}
          </div></Dialog.Content></Dialog.Portal></Dialog.Root>
          <div className="admin-user"><span className="admin-avatar">{user?.fullName.trim().charAt(0).toLocaleUpperCase("vi")}</span><span><strong>{user?.fullName}</strong><small>Quản trị viên</small></span></div>
        </div>
      </header>
      <main id="admin-content" className="admin-main" aria-labelledby="admin-page-title" tabIndex={-1}>{children}</main>
      <footer className="admin-workspace-footer"><span>Không gian vận hành cửa hàng</span></footer>
    </div>
    {toastMode && totalUnhandled > 0 && (
      <aside
        className="admin-pending-toast"
        role="status"
        aria-live="polite"
        aria-label="Thông báo yêu cầu chờ xử lý"
        data-paused={toastPaused}
        onMouseEnter={() => setToastPaused(true)}
        onMouseLeave={() => setToastPaused(false)}
        onFocus={() => setToastPaused(true)}
        onBlur={event => { if (!event.currentTarget.contains(event.relatedTarget)) setToastPaused(false); }}
      >
        <div className="admin-pending-toast-head">
          <span className="admin-pending-toast-icon" aria-hidden="true"><BellRing size={19} /></span>
          <div className="admin-pending-toast-copy">
            <strong>{toastMode === "new" ? `Vừa có yêu cầu mới (${totalUnhandled} mục chờ xử lý)` : `Có ${totalUnhandled} mục đang chờ xử lý`}</strong>
            <p>Bấm vào từng mục để xử lý ngay. Tự ẩn sau vài giây.</p>
          </div>
          <button type="button" className="admin-pending-toast-close" aria-label="Đóng thông báo" title="Đóng thông báo" onClick={closeToast}><X size={17} aria-hidden="true" /></button>
        </div>
        <div className="admin-pending-toast-pills">
          {pendingItems.map(({ key, count, label, to, Icon }) => (
            <Link key={key} to={to} className="admin-pending-pill" onClick={closeToast}>
              <Icon size={15} aria-hidden="true" />
              <strong className="admin-pending-pill-count">{count}</strong>
              <span>{label}</span>
              <ChevronRight size={13} aria-hidden="true" />
            </Link>
          ))}
        </div>
        <span key={toastKey} className="admin-pending-toast-progress" aria-hidden="true" />
      </aside>
    )}
  </div>;
}
