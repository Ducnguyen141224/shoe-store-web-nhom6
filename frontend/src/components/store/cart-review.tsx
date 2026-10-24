import { useState } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import { useCart } from "@/components/store/cart-context";
import { Button } from "@/components/ui/button";
import { api, send, money, type Cart, type Variant, type Quote } from "@/services/order-api";

export function CartReview({ useServerCart, onQuote, locked = false }: {
  useServerCart: boolean; onQuote: (quote: Quote | undefined) => void; locked?: boolean;
}) {
  const { items, updateQuantity, removeItem } = useCart();
  const [selected, setSelected] = useState<Record<string, string>>({});
  const [couponDraft, setCoupon] = useState<string | null>(null);
  const client = useQueryClient();
  const sessionCart = useQuery({ queryKey: ["cart"], queryFn: () => api<Cart>("/cart"), enabled: useServerCart, retry: false });
  const coupon = couponDraft ?? sessionCart.data?.couponCode ?? "";
  const [quote, setQuote] = useState<Quote>();
  const catalog = useQuery({
    queryKey: ["checkout-variants", items.map(i => i.product.id)],
    queryFn: async () => Object.fromEntries(await Promise.all([...new Set(items.map(i => i.product.id))].map(async id =>
      [id, await api<Variant[]>("/checkout/variants/" + id)] as const))),
    enabled: !useServerCart, retry: false
  });
  const invalidate = () => { setQuote(undefined); onQuote(undefined); };
  const mutation = useMutation({
    mutationFn: async () => {
      const cart = await api<Cart>("/cart");
      if (!useServerCart) {
        const merged = new Map<string, number>();
        for (const item of items) {
          const id = selected[item.id];
          if (!id) throw new Error("Chọn màu và size cho từng mặt hàng trước khi kiểm tra giá.");
          merged.set(id, (merged.get(id) ?? 0) + item.quantity);
        }
        await send("/cart", { version: cart.version, lines: [...merged].map(([variantId, quantity]) => ({ variantId, quantity })), couponCode: coupon }, "PUT");
      } else if (couponDraft !== null && coupon !== (cart.couponCode ?? "")) {
        await send("/cart", { ...cart, couponCode: coupon }, "PUT");
      }
      return api<Quote>("/checkout/quote");
    },
    onSuccess: value => { setQuote(value); onQuote(value); void client.invalidateQueries({ queryKey: ["cart"] }); },
    onError: invalidate
  });
  return <section className="grid gap-4 my-6" aria-label="Giỏ hàng và báo giá">
    {sessionCart.error && <p role="alert">{sessionCart.error.message}</p>}
    {!useServerCart && <>
      <p>Kiểm tra màu, size và số lượng có sẵn trước khi đặt hàng.</p>
      {catalog.isPending && <p role="status">Đang tải biến thể…</p>}
      {catalog.error && <p role="alert">{catalog.error.message}</p>}
      {items.map(item => <div key={item.id} className="grid gap-3 border-b border-[var(--rule)] pb-4">
        <label className="field">{item.product.name} · {item.color} · Size {item.size}
          <select value={selected[item.id] ?? ""} disabled={locked || mutation.isPending}
            onChange={e => { setSelected(current => ({ ...current, [item.id]: e.target.value })); invalidate(); }}>
            <option value="">Chọn màu và size</option>
            {catalog.data?.[item.product.id]?.map(v => <option key={v.id} value={v.id} disabled={v.stock_quantity < item.quantity}>
              {v.sku} · {v.color_name} · {v.size_label} · còn {v.stock_quantity}
            </option>)}
          </select>
        </label>
        <div className="flex flex-wrap items-end gap-3">
          <label className="field">Số lượng<input type="number" min={1} max={999} value={item.quantity} disabled={locked || mutation.isPending}
            onChange={e => { const value = Number(e.target.value); if (Number.isInteger(value) && value > 0) updateQuantity(item.id, value); invalidate(); }} /></label>
          <Button variant="outline" disabled={locked || mutation.isPending} onClick={() => { removeItem(item.id); invalidate(); }}>Xóa dòng</Button>
        </div>
      </div>)}
    </>}
    <div className="flex flex-wrap items-end gap-3">
      <label className="field">Mã giảm giá<input maxLength={60} value={coupon} disabled={locked || mutation.isPending}
        onChange={e => { setCoupon(e.target.value); invalidate(); }} /></label>
      <Button variant="outline" disabled={locked || mutation.isPending} onClick={() => mutation.mutate()}>
        {mutation.isPending ? "Đang kiểm tra…" : "Kiểm tra giá và khả dụng"}
      </Button>
    </div>
    {mutation.error && <p role="alert">{mutation.error.message}</p>}
    {quote && <section className="success-summary" aria-label="Báo giá chính thức">
      <h2>Chi tiết thanh toán</h2>
      <ul>{quote.lines.map(line => <li key={line.variantId}>{line.name} · {line.color} · {line.size} × {line.quantity} · {money(line.unitPrice)}</li>)}</ul>
      <dl><div><dt>Tiền hàng</dt><dd>{money(quote.subtotal)}</dd></div>
        <div><dt>Giảm giá</dt><dd>{money(quote.discountAmount)}</dd></div>
        <div><dt>Vận chuyển</dt><dd>{money(quote.shippingFee)}</dd></div>
        <div className="summary-total"><dt>Tổng cộng</dt><dd>{money(quote.totalAmount)}</dd></div></dl>
      <p>Báo giá có hạn đến {new Date(quote.expiresAt).toLocaleTimeString("vi-VN")}.</p>
    </section>}
  </section>;
}
