import { lazy, Suspense } from "react";
import { Navigate, Outlet, Route, Routes, useLocation } from "react-router-dom";

import { AdminShell } from "@/components/admin/admin-shell";
import { Footer } from "@/components/store/footer";
import { Header } from "@/components/store/header";
import { NavigationScroll } from "@/components/store/navigation-scroll";
import { RequireAuth } from "@/components/store/auth-provider";

const AccountPage = lazy(() => import("@/pages/AccountPage"));
const CartPage = lazy(() => import("@/pages/CartPage"));
const CheckoutPage = lazy(() => import("@/pages/CheckoutPage"));
const HomePage = lazy(() => import("@/pages/HomePage"));
const AuthPage = lazy(() => import("@/pages/AuthPage"));
const VerifyRegistrationPage = lazy(() => import("@/pages/VerifyRegistrationPage"));
const ForgotPasswordPage = lazy(() => import("@/pages/ForgotPasswordPage"));
const PasswordActionPage = lazy(() => import("@/pages/PasswordActionPage"));
const AccountSecurityPage = lazy(() => import("@/pages/AccountSecurityPage"));
const ConfirmEmailPage = lazy(() => import("@/pages/ConfirmEmailPage"));
const OrderSuccessPage = lazy(() => import("@/pages/OrderSuccessPage"));
const OrdersPage = lazy(() => import("@/pages/OrdersPage"));
const ProductDetailPage = lazy(() => import("@/pages/ProductDetailPage"));
const ProductsPage = lazy(() => import("@/pages/ProductsPage"));
const CategoriesAdminPage = lazy(() => import("@/pages/admin/CategoriesAdminPage"));
const CustomersAdminPage = lazy(() => import("@/pages/admin/CustomersAdminPage"));
const DashboardPage = lazy(() => import("@/pages/admin/DashboardPage"));
const OrdersAdminPage = lazy(() => import("@/pages/admin/OrdersAdminPage"));
const ProductsAdminPage = lazy(() => import("@/pages/admin/ProductsAdminPage"));
const WishlistPage = lazy(() => import("@/pages/WishlistPage"));
const ContactPage = lazy(() => import("@/pages/ContactPage"));
const ContentPage = lazy(() => import("@/pages/ContentPage"));
const CouponsAdminPage = lazy(() => import("@/pages/admin/CouponsAdminPage"));
const ContactsAdminPage = lazy(() => import("@/pages/admin/ContactsAdminPage"));
const ContentAdminPage = lazy(() => import("@/pages/admin/ContentAdminPage"));
const ReviewsAdminPage = lazy(() => import("@/pages/admin/ReviewsAdminPage"));
const authRoutes = new Set([
  "/dang-nhap", "/dang-ky", "/xac-thuc-dang-ky",
  "/quen-mat-khau", "/dat-lai-mat-khau", "/chap-nhan-loi-moi",
]);

function StoreLayout() {
  const pathname = useLocation().pathname;
  const isHome = pathname === "/";
  const isAuthRoute = authRoutes.has(pathname);
  return (
    <div className={`site-shell${isHome ? " soleva-landing-shell" : ""}${isAuthRoute ? " auth-route-shell" : ""}`}>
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
          <Route path="yeu-thich" element={<WishlistPage />} />
          <Route path="lien-he" element={<ContactPage />} />
          <Route path="chinh-sach/:slug" element={<ContentPage />} />
          <Route path="thanh-toan" element={<RequireAuth><CheckoutPage /></RequireAuth>} />
          <Route path="dat-hang-thanh-cong" element={<RequireAuth><OrderSuccessPage /></RequireAuth>} />
          <Route path="dang-nhap" element={<AuthPage />} />
          <Route path="dang-ky" element={<AuthPage />} />
          <Route path="xac-thuc-dang-ky" element={<VerifyRegistrationPage />} />
          <Route path="quen-mat-khau" element={<ForgotPasswordPage />} />
          <Route path="dat-lai-mat-khau" element={<PasswordActionPage mode="reset" />} />
          <Route path="chap-nhan-loi-moi" element={<PasswordActionPage mode="invite" />} />
          <Route path="tai-khoan" element={<RequireAuth><AccountPage /></RequireAuth>} />
          <Route path="tai-khoan/don-hang" element={<RequireAuth><OrdersPage /></RequireAuth>} />
          <Route path="tai-khoan/mat-khau" element={<RequireAuth><AccountSecurityPage mode="password" /></RequireAuth>} />
          <Route path="tai-khoan/email" element={<RequireAuth><AccountSecurityPage mode="email" /></RequireAuth>} />
          <Route path="xac-nhan-email" element={<RequireAuth><ConfirmEmailPage /></RequireAuth>} />
        </Route>

        <Route path="admin" element={<RequireAuth admin><AdminLayout /></RequireAuth>}>
          <Route index element={<DashboardPage />} />
          <Route path="san-pham" element={<ProductsAdminPage />} />
          <Route path="danh-muc" element={<CategoriesAdminPage />} />
          <Route path="khach-hang" element={<CustomersAdminPage />} />
          <Route path="don-hang" element={<OrdersAdminPage />} />
          <Route path="khuyen-mai" element={<CouponsAdminPage />} />
          <Route path="lien-he" element={<ContactsAdminPage />} />
          <Route path="noi-dung" element={<ContentAdminPage />} />
          <Route path="danh-gia" element={<ReviewsAdminPage />} />
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Suspense>
  );
}
