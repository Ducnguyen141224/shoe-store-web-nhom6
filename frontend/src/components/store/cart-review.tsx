import { useId, useState } from "react";
import { ArrowLeft, ArrowRight, Minus, Plus, ShieldCheck, ShoppingBag, Trash2 } from "lucide-react";
import { Link } from "react-router-dom";
import { useMutation } from "@tanstack/react-query";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { Button, buttonVariants } from "@/components/ui/button";
import { api, money, type Quote } from "@/services/order-api";
import { apiResourceUrl } from "@/services/http";
import { useAuth } from "@/components/store/auth-provider";

const availabilityLabels: Record<string, string> = {
  INSUFFICIENT_STOCK: "Số lượng vượt quá tồn kho. Hãy giảm số lượng để tiếp tục.",
  OUT_OF_STOCK: "Biến thể này đã hết hàng.",
  UNAVAILABLE: "Sản phẩm hoặc biến thể đã ngừng bán.",
  NOT_FOUND: "Biến thể này không còn tồn tại.",
};

export function CartReview({ onQuote, locked = false }: { useServerCart?: boolean; onQuote?: (quote: Quote | undefined) => void; locked?: boolean }) {
  const cart = useCart();
  const { user } = useAuth();
  const couponId = useId();
  const [couponDraft, setCouponDraft] = useState<string | null>(null);
  const [quote, setQuote] = useState<Quote>();
  const [error, setError] = useState("");
  const calculate = useMutation({ mutationFn: () => api<Quote>("/checkout/quote"),
    onMutate: () => { setQuote(undefined); onQuote?.(undefined); },
    onSuccess: value => { setQuote(value); onQuote?.(value); },
    onError: () => { setQuote(undefined); onQuote?.(undefined); } });
  const changed = () => { setQuote(undefined); onQuote?.(undefined); setError(""); calculate.reset(); };
  const act = async (operation: () => Promise<void>) => {
    changed();
    try { await operation(); } catch (e) { setError(e instanceof Error ? e.message : "Không cập nhật được giỏ."); }
  };
  if (cart.loading) return <div className="cart-loading" role="status">Đang tải giỏ hàng…</div>;
  if (cart.error && !cart.items.length) return <div className="empty-state cart-empty" role="alert">
    <ShoppingBag size={42} aria-hidden="true" /><h2>Chưa tải được giỏ hàng</h2><p>{cart.error.message}</p>
    <Button variant="outline" onClick={cart.retry}>Tải lại giỏ</Button>
  </div>;
  if (!cart.items.length) return <div className="empty-state cart-empty">
    <ShoppingBag size={42} aria-hidden="true" /><h2>Giỏ hàng của bạn đang trống</h2>
    <p>Khám phá các mẫu giày và chọn đôi phù hợp với bạn.</p>
    <Link className={buttonVariants({ variant: "cobalt" })} to="/san-pham">Khám phá sản phẩm <ArrowRight size={17} aria-hidden="true" /></Link>
  </div>;
  const disabled = locked || cart.pending || calculate.isPending;
  return <section className="cart-layout" aria-label="Giỏ hàng">
    <div className="cart-products">
      <div className="cart-section-head"><h2>Sản phẩm đã chọn</h2><span>{cart.items.length} loại · {cart.count} sản phẩm</span></div>
      {cart.error && <p className="cart-feedback" role="alert">{cart.error.message}</p>}
      {cart.items.map(line => <article className="cart-item" key={line.variantId} aria-label={line.name}>
        <Link className="cart-item-image" to={line.slug ? "/san-pham/" + line.slug : "/san-pham"} tabIndex={-1} aria-hidden="true">
          <ProductMedia index={line.spriteIndex ?? 0} src={line.mediaKind === "FILE" && line.storageKey ? apiResourceUrl("/media/" + encodeURIComponent(line.storageKey)) : undefined} alt="" />
        </Link>
        <div className="cart-item-main">
          <p className="cart-item-category">{line.sku}</p>
          <Link to={line.slug ? "/san-pham/" + line.slug : "/san-pham"}><h3>{line.name}</h3></Link>
          <dl className="cart-variant"><div><dt>Màu</dt><dd>{line.color}</dd></div><div><dt>Size</dt><dd>{line.size}</dd></div></dl>
          <span className="cart-unit-price">Đơn giá {money(line.unitPrice)}</span>
          {line.availability !== "AVAILABLE" && <p role="alert" className="cart-availability">{availabilityLabels[line.availability] ?? (line.availability.trim() || "Biến thể hiện không khả dụng. Hãy cập nhật hoặc xóa sản phẩm.")}</p>}
        </div>
        <div className="cart-item-actions">
          <strong className="cart-line-price price">{money(line.lineTotal)}</strong>
          <div className="quantity-control" aria-label={"Số lượng " + line.name}>
            <button type="button" aria-label={"Giảm số lượng " + line.name} disabled={disabled || line.quantity <= 1} onClick={() => void act(() => cart.updateQuantity(line.variantId, line.quantity - 1))}><Minus size={15} aria-hidden="true" /></button>
            <input type="number" min={1} max={999} value={line.quantity} aria-label={"Số lượng " + line.sku} disabled={disabled} onChange={e => {
              const quantity = Number(e.target.value);
              if (Number.isInteger(quantity) && quantity > 0 && quantity <= 999) void act(() => cart.updateQuantity(line.variantId, quantity));
            }} />
            <button type="button" aria-label={"Tăng số lượng " + line.name} disabled={disabled || line.quantity >= Math.min(999, line.stock) || line.availability !== "AVAILABLE"} onClick={() => void act(() => cart.updateQuantity(line.variantId, line.quantity + 1))}><Plus size={15} aria-hidden="true" /></button>
          </div>
          <button type="button" className="remove-button" disabled={disabled} onClick={() => void act(() => cart.removeItem(line.variantId))}><Trash2 size={14} aria-hidden="true" /> Xóa sản phẩm</button>
        </div>
      </article>)}
      <Link className="purchase-back-link" to="/san-pham"><ArrowLeft size={17} aria-hidden="true" /> Tiếp tục mua sắm</Link>
      {error && <p role="alert" className="cart-feedback">{error}</p>}
    </div>
    <aside className="order-summary" aria-label="Tóm tắt giỏ hàng">
      <h2>Tóm tắt đơn hàng</h2>
      <form className="cart-coupon" onSubmit={e => { e.preventDefault(); void act(() => cart.applyCoupon(couponDraft ?? cart.couponCode)); }}>
        <label htmlFor={couponId}>Mã giảm giá</label>
        <div><input id={couponId} maxLength={60} placeholder="Nhập mã giảm giá" disabled={disabled} value={couponDraft ?? cart.couponCode} onChange={e => { setCouponDraft(e.target.value); changed(); }} />
          <Button type="submit" variant="outline" disabled={disabled}>Áp dụng</Button></div>
        {cart.couponCode && <button className="cart-coupon-remove" type="button" disabled={disabled} onClick={() => { setCouponDraft(""); void act(() => cart.applyCoupon("")); }}>Bỏ mã {cart.couponCode}</button>}
      </form>
      <dl>
        <div><dt>Tiền hàng</dt><dd>{money(String(cart.subtotal))}</dd></div>
        <div><dt>Giảm giá</dt><dd>{Number(cart.discount) > 0 ? "−" : ""}{money(cart.discount)}</dd></div>
        <div><dt>Vận chuyển</dt><dd>{cart.checkoutAllowed ? money(cart.shipping) : "Chưa xác định"}</dd></div>
        <div className="summary-total"><dt>Tổng cộng</dt><dd>{money(cart.total)}</dd></div>
      </dl>
      {cart.problem && <p className="cart-feedback" role="alert">{cart.problem}</p>}
      {onQuote ? <Button className="w-full" variant="cobalt" disabled={disabled || !cart.checkoutAllowed} onClick={() => calculate.mutate()}>{calculate.isPending ? "Đang kiểm tra giá và tồn kho…" : quote?.cartVersion === cart.version ? "Cập nhật lại báo giá" : "Xác nhận báo giá hiện tại"}</Button>
        : cart.checkoutAllowed ? <Link className={buttonVariants({ variant: "cobalt", className: "w-full" })} to="/thanh-toan">Tiến hành thanh toán <ArrowRight size={17} aria-hidden="true" /></Link>
        : <Button className="w-full" disabled>Chưa thể thanh toán</Button>}
      <div aria-live="polite" aria-atomic="true">
        {quote?.cartVersion === cart.version && <div className="mt-4 rounded-xl border border-[var(--rule)] bg-[var(--surface)] p-4 text-sm leading-relaxed">
          <p className="flex items-center gap-2 font-bold"><ShieldCheck size={18} aria-hidden="true" />Đã xác nhận báo giá</p>
          <p className="mt-2">Tổng thanh toán: <strong>{money(quote.totalAmount)}</strong>.</p>
          <p>Báo giá có hiệu lực đến {new Date(quote.expiresAt).toLocaleTimeString("vi-VN")}.</p>
          <p className="mt-2">Chưa tạo đơn hàng. Hãy điền thông tin nhận hàng rồi bấm <strong>“Xác nhận đặt hàng”</strong>.</p>
          <a href="#checkout-address" className="mt-3 inline-flex min-h-11 items-center gap-2 font-bold underline underline-offset-4">Tiếp tục điền thông tin nhận hàng <ArrowRight size={16} aria-hidden="true" /></a>
        </div>}
      </div>
      {calculate.error && <p role="alert" className="cart-feedback mt-3">Chưa xác nhận được báo giá: {calculate.error.message}</p>}
      {!user && <p className="summary-footnote">Bạn có thể thêm, sửa, xóa sản phẩm và áp dụng mã ngay. Chỉ cần đăng nhập khi thanh toán; giỏ hàng sẽ được giữ nguyên trong phiên này.</p>}
      <p className="secure-note"><ShieldCheck size={15} aria-hidden="true" /> Tổng tiền được kiểm tra lại trước khi đặt hàng.</p>
    </aside>
  </section>;
}
