import { lazy, Suspense } from "react";
import { Navigate, Outlet, Route, Routes, useLocation } from "react-router-dom";

import { AdminShell } from "@/components/admin/admin-shell";
import { Footer } from "@/components/store/footer";
import { Header } from "@/components/store/header";
import { NavigationScroll } from "@/components/store/navigation-scroll";

const AccountPage = lazy(() => import("@/pages/AccountPage"));
const CartPage = lazy(() => import("@/pages/CartPage"));
const CheckoutPage = lazy(() => import("@/pages/CheckoutPage"));
const HomePage = lazy(() => import("@/pages/HomePage"));
const AuthPage = lazy(() => import("@/pages/AuthPage"));
const OrderSuccessPage = lazy(() => import("@/pages/OrderSuccessPage"));
const OrdersPage = lazy(() => import("@/pages/OrdersPage"));
const ProductDetailPage = lazy(() => import("@/pages/ProductDetailPage"));
const ProductsPage = lazy(() => import("@/pages/ProductsPage"));
const CategoriesAdminPage = lazy(() => import("@/pages/admin/CategoriesAdminPage"));
const CustomersAdminPage = lazy(() => import("@/pages/admin/CustomersAdminPage"));
const DashboardPage = lazy(() => import("@/pages/admin/DashboardPage"));
const OrdersAdminPage = lazy(() => import("@/pages/admin/OrdersAdminPage"));
const ProductsAdminPage = lazy(() => import("@/pages/admin/ProductsAdminPage"));

function StoreLayout() {
  const isHome = useLocation().pathname === "/";
  return (
    <div className={isHome ? "site-shell soleva-landing-shell" : "site-shell"}>
      <NavigationScroll />
      <Header />
      <main id="main-content">
        <Outlet />
      </main>
      {!isHome && <Footer />}
    </div>
  );
}

function AdminLayout() {
  return (
    <AdminShell>
      <Outlet />
    </AdminShell>
  );
}

export function App() {
  return (
    <Suspense fallback={<div className="shell page-block">Đang tải...</div>}>
      <Routes>
        <Route element={<StoreLayout />}>
          <Route index element={<HomePage />} />
          <Route path="san-pham" element={<ProductsPage />} />
          <Route path="san-pham/:slug" element={<ProductDetailPage />} />
          <Route path="gio-hang" element={<CartPage />} />
          <Route path="thanh-toan" element={<CheckoutPage />} />
          <Route path="dat-hang-thanh-cong" element={<OrderSuccessPage />} />
          <Route path="dang-nhap" element={<AuthPage />} />
          <Route path="dang-ky" element={<AuthPage />} />
          <Route path="tai-khoan" element={<AccountPage />} />
          <Route path="tai-khoan/don-hang" element={<OrdersPage />} />
        </Route>

        <Route path="admin" element={<AdminLayout />}>
          <Route index element={<DashboardPage />} />
          <Route path="san-pham" element={<ProductsAdminPage />} />
          <Route path="danh-muc" element={<CategoriesAdminPage />} />
          <Route path="khach-hang" element={<CustomersAdminPage />} />
          <Route path="don-hang" element={<OrdersAdminPage />} />
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Suspense>
  );
}
