import { useQuery, useQueryClient } from "@tanstack/react-query";
import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { Navigate, useLocation } from "react-router-dom";

import * as authService from "@/services/auth";
import { AUTH_LOST_EVENT, clearCsrfToken } from "@/services/http";
import { useCart } from "@/components/store/cart-context";
import type { AuthUser, LoginRequest, RegisterRequest } from "@/types/auth";

const authKey = ["auth", "me"] as const;
type AuthExit = { message: string; returnTo: string };

type AuthContextValue = {
  user: AuthUser | null;
  isLoading: boolean;
  error: Error | null;
  authExit: AuthExit | null;
  retry: () => void;
  login: (request: LoginRequest) => Promise<AuthUser>;
  register: (request: RegisterRequest) => Promise<void>;
  logout: (exit?: AuthExit) => Promise<void>;
  setUser: (user: AuthUser) => void;
  clearUser: (exit?: AuthExit) => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const cart = useCart();
  const me = useQuery({ queryKey: authKey, queryFn: authService.getCurrentUser, retry: false });
  const [authExit, setAuthExit] = useState<AuthExit | null>(null);

  useEffect(() => {
    const authLost = () => {
      if (!queryClient.getQueryData(authKey)) return;
      setAuthExit(null);
      clearCsrfToken();
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== "auth" && query.queryKey[0] !== "cart" });
      queryClient.setQueryData(authKey, null);
      cart.clear();
    };
    window.addEventListener(AUTH_LOST_EVENT, authLost);
    return () => window.removeEventListener(AUTH_LOST_EVENT, authLost);
  }, [cart, queryClient]);

  const value: AuthContextValue = {
    user: me.data ?? null,
    isLoading: me.isPending,
    error: me.error,
    authExit,
    retry: () => { void me.refetch(); },
    login: async (request) => {
      const user = await authService.login(request);
      setAuthExit(null);
      // The server restores a nonempty account cart, otherwise adopts the guest cart.
      // Await its refresh before continuing to checkout with the selected account.
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== "auth" && query.queryKey[0] !== "cart" });
      queryClient.setQueryData(authKey, user);
      await queryClient.invalidateQueries({ queryKey: ["cart"] });
      return user;
    },
    register: authService.registerAccount,
    logout: async (exit) => {
      await authService.logout();
      sessionStorage.removeItem("soleva:checkout-attempt");
      setAuthExit(exit ?? null);
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== "auth" && query.queryKey[0] !== "cart" });
      queryClient.setQueryData(authKey, null);
      cart.clear();
    },
    setUser: (user) => queryClient.setQueryData(authKey, user),
    clearUser: (exit) => {
      setAuthExit(exit ?? null);
      clearCsrfToken();
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== "auth" && query.queryKey[0] !== "cart" });
      queryClient.setQueryData(authKey, null);
      cart.clear();
    },
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used inside AuthProvider");
  return context;
}

export function RequireAuth({ children, admin = false }: { children: ReactNode; admin?: boolean }) {
  const { user, isLoading, error, retry, authExit } = useAuth();
  const location = useLocation();

  if (isLoading) return <div className="shell page-block" role="status">Đang kiểm tra tài khoản...</div>;
  if (error) {
    return <div className="shell page-block" role="alert">
      <p>Không kiểm tra được phiên đăng nhập: {error.message}</p>
      <button type="button" onClick={retry}>Thử lại</button>
    </div>;
  }
  if (!user) return <Navigate to="/dang-nhap" state={authExit
    ? { from: authExit.returnTo, message: authExit.message }
    : { from: location.pathname + location.search }} replace />;
  if (admin && user.role === "STAFF") {
    if (location.pathname === "/admin" || location.pathname === "/admin/") return <Navigate to="/admin/hau-mai?tab=orders" replace />;
    if (!["/admin/don-hang", "/admin/doi-hang", "/admin/hau-mai"].some(path => location.pathname === path || location.pathname.startsWith(path + "/")))
      return <div className="shell page-block" role="alert">Nhân viên chỉ được xử lý đơn hàng và yêu cầu hủy, đổi, trả hàng.</div>;
  }
  if (admin && user.role !== "ADMIN" && user.role !== "STAFF") {
    return <div className="shell page-block" role="alert">Bạn không có quyền truy cập khu vực quản trị.</div>;
  }
  return <>{children}</>;
}
