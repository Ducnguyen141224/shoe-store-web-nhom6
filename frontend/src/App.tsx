import { lazy, Suspense } from "react";
import { Navigate, Outlet, Route, Routes, useLocation } from "react-router-dom";

import { AdminShell } from "@/components/admin/admin-shell";
import { Footer } from "@/components/store/footer";
import { Header } from "@/components/store/header";
import { NavigationScroll } from "@/components/store/navigation-scroll";
import { RequireAuth, useAuth, } from "@/components/store/auth-provider";

import { sendAssistantMessage, type AssistantChatRequest, } from "@/services/assistant";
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
const StaffAdminPage = lazy(() => import("@/pages/admin/StaffAdminPage"));
const AfterSalesAdminPage = lazy(() => import("@/pages/admin/AfterSalesAdminPage"));
const DashboardPage = lazy(() => import("@/pages/admin/DashboardPage"));
const ProductsAdminPage = lazy(() => import("@/pages/admin/ProductsAdminPage"));
const WishlistPage = lazy(() => import("@/pages/WishlistPage"));
const ContactPage = lazy(() => import("@/pages/ContactPage"));
const ContentPage = lazy(() => import("@/pages/ContentPage"));
const CouponsAdminPage = lazy(() => import("@/pages/admin/CouponsAdminPage"));
const ContactsAdminPage = lazy(() => import("@/pages/admin/ContactsAdminPage"));
const ContentAdminPage = lazy(() => import("@/pages/admin/ContentAdminPage"));
const ReviewsAdminPage = lazy(() => import("@/pages/admin/ReviewsAdminPage"));
const SneakerMascotChatbot = lazy(() => import("@/components/store/soleva-assistant"));
const authRoutes = new Set([
  "/dang-nhap", "/dang-ky", "/xac-thuc-dang-ky",
  "/quen-mat-khau", "/dat-lai-mat-khau", "/chap-nhan-loi-moi",
]);

function StoreLayout() {
  const pathname = useLocation().pathname;
  const isHome = pathname === "/";
  const isAuthRoute = authRoutes.has(pathname);
  const { user, isLoading } = useAuth();

  async function handleAssistantSend(
    request: AssistantChatRequest,
  ) {
    if (isLoading) {
      throw new Error("Đang kiểm tra phiên đăng nhập. Bạn chờ một chút nhé.");
    }

    if (!user) {
      throw new Error("Vui lòng đăng nhập để trò chuyện với Sole.");
    }

    if (user.role !== "CUSTOMER" && user.role !== "ADMIN") {
      throw new Error("Tài khoản của bạn không có quyền sử dụng trợ lý.");
    }

    return sendAssistantMessage(request);
  }
  return (
    <>
      <div className={`site-shell${isHome ? " soleva-landing-shell" : ""}${isAuthRoute ? " auth-route-shell" : ""}`}>
        <NavigationScroll />
        <Header />
        <main id="main-content">
          <Outlet />
        </main>
        {!isHome && <Footer />}
      </div>
      <Suspense fallback={null}>
        <SneakerMascotChatbot
          key={user?.id ?? "guest"}
          onSend={handleAssistantSend}
          showDemoControls={false}
        />
      </Suspense>
    </>
  );
}

function AdminLayout() {
  return (
    <AdminShell>
      <Outlet />
    </AdminShell>
  );
}

function LegacyAdminOrdersRedirect() {
  const { search } = useLocation();
  const params = new URLSearchParams(search);
  params.set("tab", "orders");
  if (!params.has("status")) params.set("status", "");
  return <Navigate to={`/admin/hau-mai?${params.toString()}`} replace />;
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
          <Route path="tai-khoan/mat-khau" element={<RequireAuth><AccountSecurityPage key="password" mode="password" /></RequireAuth>} />
          <Route path="tai-khoan/email" element={<RequireAuth><AccountSecurityPage key="email" mode="email" /></RequireAuth>} />
          <Route path="xac-nhan-email" element={<RequireAuth><ConfirmEmailPage /></RequireAuth>} />
        </Route>

        <Route path="admin" element={<RequireAuth admin><AdminLayout /></RequireAuth>}>
          <Route index element={<DashboardPage />} />
          <Route path="san-pham" element={<ProductsAdminPage />} />
          <Route path="danh-muc" element={<CategoriesAdminPage />} />
          <Route path="khach-hang" element={<CustomersAdminPage />} />
          <Route path="nhan-vien" element={<StaffAdminPage />} />
          <Route path="hau-mai" element={<AfterSalesAdminPage />} />
          <Route path="doi-hang" element={<Navigate to="/admin/hau-mai?tab=exchange" replace />} />
          <Route path="don-hang" element={<LegacyAdminOrdersRedirect />} />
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
