import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";
import { CartProvider } from "@/components/store/cart-context";
import { AuthProvider } from "@/components/store/auth-provider";
import { ConfirmationProvider } from "@/components/ui/confirmation-provider";

export function Providers({ children }: { children: ReactNode }) {
  const [queryClient] = useState(() => new QueryClient());
  return (
    <QueryClientProvider client={queryClient}>
      <CartProvider><AuthProvider><ConfirmationProvider>{children}</ConfirmationProvider></AuthProvider></CartProvider>
    </QueryClientProvider>
  );
}
