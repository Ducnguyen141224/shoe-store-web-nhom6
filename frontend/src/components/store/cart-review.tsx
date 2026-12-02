import { useId, useState } from "react";
import { ArrowLeft, ArrowRight, Minus, Plus, ShieldCheck, ShoppingBag, Trash2 } from "lucide-react";
import { Link } from "react-router-dom";
import { useCart, type useCartPreview } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { Button, buttonVariants } from "@/components/ui/button";
import { money } from "@/services/order-api";
import { apiResourceUrl } from "@/services/http";
import { useAuth } from "@/components/store/auth-provider";
import { cartSelectionQuery, type CartSelection } from "@/services/cart";

const availabilityLabels: Record<string, string> = {
  INSUFFICIENT_STOCK: "Số lượng vượt quá tồn kho. Hãy giảm số lượng để tiếp tục.",
  OUT_OF_STOCK: "Biến thể này đã hết hàng.",
  UNAVAILABLE: "Sản phẩm hoặc biến thể đã ngừng bán.",
  NOT_FOUND: "Biến thể này không còn tồn tại.",
};

type CartReviewProps = {
  selection: CartSelection | null;
  preview: ReturnType<typeof useCartPreview>;
  onSelectionChange?: (variantIds: string[]) => void;
  locked?: boolean;
};

export function CartReview({ selection, preview, onSelectionChange, locked = false }: CartReviewProps) {
  const cart = useCart();
  const { user } = useAuth();
  const couponId = useId();
  const [couponDraft, setCouponDraft] = useState<string | null>(null);
  const [error, setError] = useState("");
  const changed = () => setError("");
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
  const disabled = locked || cart.pending;
  const selected = new Set(selection?.variantIds);
  const visibleLines = onSelectionChange ? cart.items : cart.items.filter(line => selected.has(line.variantId));
  const selectable = cart.items.filter(line => line.availability === "AVAILABLE");
  const allSelected = selectable.length > 0 && selectable.every(line => selected.has(line.variantId));
  const summary = preview.data?.version === cart.version ? preview.data : undefined;
  const ready = summary?.checkoutAllowed && !preview.isFetching && !preview.error && !cart.error && !disabled;
  return <section className="cart-layout" aria-label="Giỏ hàng">
    <div className="cart-products">
      <div className="cart-section-head">
        <h2>{onSelectionChange ? "Sản phẩm trong giỏ" : "Sản phẩm thanh toán"}</h2>
        {onSelectionChange ? <label className="cart-selection-control">
          <input type="checkbox" checked={allSelected} disabled={disabled || !selectable.length}
            onChange={e => onSelectionChange(e.target.checked ? selectable.map(line => line.variantId) : [])} />
          Chọn tất cả
        </label> : <span>{visibleLines.length} loại · {summary?.totalQuantity ?? visibleLines.reduce((count, line) => count + line.quantity, 0)} sản phẩm</span>}
      </div>
      {cart.error && <p className="cart-feedback" role="alert">{cart.error.message}</p>}
      {visibleLines.map(line => <article className="cart-item" key={line.variantId} aria-label={line.name}>
        <Link className="cart-item-image" to={line.slug ? "/san-pham/" + line.slug : "/san-pham"} tabIndex={-1} aria-hidden="true">
          <ProductMedia index={line.spriteIndex ?? 0} src={line.mediaKind === "FILE" && line.storageKey ? apiResourceUrl("/media/" + encodeURIComponent(line.storageKey)) : undefined} alt="" />
        </Link>
        <div className="cart-item-main">
          {onSelectionChange ? <label className="cart-item-category cart-selection-control">
            <input type="checkbox" checked={selected.has(line.variantId)}
              disabled={disabled || (!selected.has(line.variantId) && line.availability !== "AVAILABLE")}
              aria-label={`Chọn ${line.name}, ${line.color ?? ""} ${line.size ?? ""}`}
              onChange={e => {
                if (e.target.checked) selected.add(line.variantId); else selected.delete(line.variantId);
                onSelectionChange([...selected]);
              }} />
            {line.sku}
          </label> : <p className="cart-item-category">{line.sku}</p>}
          <Link to={line.slug ? "/san-pham/" + line.slug : "/san-pham"}><h3>{line.name}</h3></Link>
          <dl className="cart-variant"><div><dt>Màu</dt><dd>{line.color}</dd></div><div><dt>Size</dt><dd>{line.size}</dd></div></dl>
          <span className="cart-unit-price">Đơn giá {money(line.unitPrice)}</span>
          {line.availability !== "AVAILABLE" && <p role="alert" className="cart-availability">{availabilityLabels[line.availability] ?? (line.availability.trim() || "Biến thể hiện không khả dụng. Hãy cập nhật hoặc xóa sản phẩm.")}</p>}
        </div>
        <div className="cart-item-actions">
          <strong className="cart-line-price price">{money(line.lineTotal)}</strong>
          <div className="quantity-control" aria-label={"Số lượng " + line.name}>
            <button type="button" aria-label={"Giảm số lượng " + line.name} disabled={disabled || line.quantity <= 1} onClick={() => void act(() => cart.updateQuantity(line.variantId, Math.min(999, line.quantity - 1)))}><Minus size={15} aria-hidden="true" /></button>
            <input type="number" min={1} max={999} value={line.quantity} aria-label={"Số lượng " + line.sku} disabled={disabled} onChange={e => {
              const quantity = Number(e.target.value);
              if (Number.isInteger(quantity) && quantity > 0 && quantity <= 999) void act(() => cart.updateQuantity(line.variantId, quantity));
            }} />
            <button type="button" aria-label={"Tăng số lượng " + line.name} disabled={disabled || line.quantity >= Math.min(999, line.stock) || line.availability !== "AVAILABLE"} onClick={() => void act(() => cart.updateQuantity(line.variantId, line.quantity + 1))}><Plus size={15} aria-hidden="true" /></button>
          </div>
          {onSelectionChange && <button type="button" className="remove-button" disabled={disabled} onClick={() => void act(() => cart.removeItem(line.variantId))}><Trash2 size={14} aria-hidden="true" /> Xóa sản phẩm</button>}
        </div>
      </article>)}
      {onSelectionChange && <Link className="purchase-back-link" to="/san-pham"><ArrowLeft size={17} aria-hidden="true" /> Tiếp tục mua sắm</Link>}
      {error && <p role="alert" className="cart-feedback">{error}</p>}
    </div>
    <aside className="order-summary" aria-label="Tóm tắt giỏ hàng">
      <h2>Tóm tắt đơn hàng</h2>
      <form className="cart-coupon" onSubmit={e => { e.preventDefault(); if (selection) void act(() => cart.applyCoupon(couponDraft ?? cart.couponCode, selection)); }}>
        <label htmlFor={couponId}>Mã giảm giá</label>
        <div><input id={couponId} maxLength={40} placeholder="Nhập mã giảm giá" disabled={disabled} value={couponDraft ?? cart.couponCode} onChange={e => { setCouponDraft(e.target.value); changed(); }} />
          <Button type="submit" variant="outline" disabled={disabled || !selection}>Áp dụng</Button></div>
        {cart.couponCode && <button className="cart-coupon-remove" type="button" disabled={disabled} onClick={() => { setCouponDraft(""); void act(() => cart.applyCoupon("")); }}>Bỏ mã {cart.couponCode}</button>}
      </form>
      <dl>
        <div><dt>Tiền hàng đã chọn</dt><dd>{money(summary?.subtotal ?? "0")}</dd></div>
        <div><dt>Giảm giá</dt><dd>{Number(summary?.discountAmount) > 0 ? "−" : ""}{money(summary?.discountAmount ?? "0")}</dd></div>
        <div><dt>Vận chuyển</dt><dd>{summary?.checkoutAllowed ? money(summary.shippingFee) : "Chưa xác định"}</dd></div>
        <div className="summary-total"><dt>Tổng cộng</dt><dd>{money(summary?.totalAmount ?? "0")}</dd></div>
      </dl>
      {preview.error && <p className="cart-feedback" role="alert">{preview.error.message}</p>}
      {summary?.problem && <p className="cart-feedback" role="alert">{summary.problem}</p>}
      {onSelectionChange && (ready && selection
        ? <Link className={buttonVariants({ variant: "cobalt", className: "w-full" })} to={"/thanh-toan" + cartSelectionQuery(selection)}>
          Thanh toán ({summary?.totalQuantity}) <ArrowRight size={17} aria-hidden="true" />
        </Link>
        : <Button className="w-full" disabled>{preview.isFetching ? "Đang tính tổng…" : selection ? "Chưa thể thanh toán" : "Chọn sản phẩm để thanh toán"}</Button>)}
      {!user && <p className="summary-footnote">Giỏ khách được gộp vào giỏ tài khoản khi đăng nhập. Nếu dùng giỏ đã gộp, bạn sẽ chọn lại món muốn thanh toán.</p>}
      <p className="secure-note"><ShieldCheck size={15} aria-hidden="true" /> Tổng tiền được kiểm tra lại trước khi đặt hàng.</p>
    </aside>
  </section>;
}
