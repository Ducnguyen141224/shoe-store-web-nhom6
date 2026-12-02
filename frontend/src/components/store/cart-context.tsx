import { createContext, useCallback, useContext, useMemo, type ReactNode } from "react";
import { skipToken, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { cartApi, type CartLine, type CartSelection } from "@/services/cart";
import type { Product } from "@/types/product";
import type { AuthUser } from "@/types/auth";
import { trackInteraction } from "@/services/interactions";

type Value = {
  cartId: string; items: CartLine[]; count: number; version: number; loading: boolean; pending: boolean; error: Error | null;
  couponCode: string;
  addItem: (product: Product, size: number, color: string, quantity?: number) => Promise<void>;
  addVariant: (id: string | number, quantity?: number) => Promise<void>;
  updateQuantity: (id: string, quantity: number) => Promise<void>; removeItem: (id: string) => Promise<void>;
  applyCoupon: (code: string, selection?: CartSelection) => Promise<void>; clearCart: () => Promise<void>; clear: () => void; retry: () => void;
};
const CartContext = createContext<Value | null>(null);
export function CartProvider({ children }: { children: ReactNode }) {
  const client = useQueryClient();
  const query = useQuery({ queryKey: ["cart", "detail"], queryFn: cartApi.get, retry: false });
  const mutation = useMutation({
    mutationFn: async (operation: () => Promise<unknown>) => { await operation(); },
    onSuccess: async () => { await client.invalidateQueries({ queryKey: ["cart"] }); },
    onError: async () => { await client.invalidateQueries({ queryKey: ["cart"] }); }
  });
  const { mutateAsync, isPending, reset: resetMutation } = mutation;
  const cart = query.data;
  const { refetch } = query;
  const clear = useCallback(() => {
    resetMutation();
    // The previous checkout selection may already have been consumed by the order.
    void client.invalidateQueries({ queryKey: ["cart"], refetchType: "none" });
    void refetch();
  }, [client, refetch, resetMutation]);
  const value = useMemo<Value>(() => {
    const requireCart = () => { if (!cart) throw new Error("Giỏ hàng chưa tải xong. Vui lòng thử lại."); return cart; };
    const addVariant = async (id: string | number, quantity = 1) => {
      const current = requireCart();
      const existing = current.lines.find(line => line.variantId === String(id));
      await mutateAsync(() => cartApi.put(String(id), (existing?.quantity ?? 0) + quantity, current.version));
    };
    return { cartId: cart?.cartId ?? "", items: cart?.lines ?? [], count: cart?.totalQuantity ?? 0, version: cart?.version ?? 0,
      couponCode: cart?.couponCode ?? "",
      loading: query.isPending, pending: isPending, error: query.error, clear,
      retry: () => { void refetch(); }, addVariant,
      addItem: async (product, size, color, quantity = 1) => {
        const variant = product.variants?.find(v => v.color.name === color && Number(v.size.label) === size && v.available);
        if (!variant) throw new Error("Tổ hợp màu và size không còn khả dụng. Hãy chọn lại.");
        await addVariant(variant.variantId, quantity);
        trackInteraction("CART_ADD", product.id, client.getQueryData<AuthUser>(["auth", "me"])?.id);
      },
      updateQuantity: async (id, quantity) => { const c = requireCart(); await mutateAsync(() => cartApi.put(id, quantity, c.version)); },
      removeItem: async id => { const c = requireCart(); await mutateAsync(() => cartApi.remove(id, c.version)); },
      clearCart: async () => { const c = requireCart(); await mutateAsync(() => cartApi.clear(c.version)); },
      applyCoupon: async (code, selection) => { const c = requireCart(); await mutateAsync(() => cartApi.coupon(code, c.version, selection)); }
    };
  }, [cart, query.isPending, query.error, refetch, isPending, mutateAsync, clear, client]);
  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}
export function useCart() {
  const value = useContext(CartContext);
  if (!value) throw new Error("useCart must be used inside CartProvider");
  return value;
}
export function useCartPreview(selection: CartSelection | null) {
  return useQuery({
    queryKey: ["cart", "selection", selection?.cartId, selection?.variantIds],
    queryFn: selection ? () => cartApi.preview(selection) : skipToken,
    retry: false
  });
}
