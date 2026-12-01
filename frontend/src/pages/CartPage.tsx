import { useState } from "react";
import { useLocation } from "react-router-dom";
import { CartReview } from "@/components/store/cart-review";
import { useCart, useCartPreview } from "@/components/store/cart-context";
import { PurchaseProgress } from "@/components/store/purchase-progress";
import type { CartSelection } from "@/services/cart";
export default function CartPage() {
  const cart = useCart();
  const location = useLocation();
  const [checked, setChecked] = useState<CartSelection | null>(null);
  const variantIds = checked?.cartId === cart.cartId
    ? cart.items.filter(line => checked.variantIds.includes(line.variantId)).map(line => line.variantId)
    : [];
  const selection = cart.cartId && variantIds.length ? { cartId: cart.cartId, variantIds } : null;
  const preview = useCartPreview(selection);
  const notice = (location.state as { checkoutNotice?: string } | null)?.checkoutNotice;
  return <div className="shell purchase-page cart-page pb-20">
    <header className="purchase-page-header">
      <div><h1>Giỏ hàng <span>({cart.count})</span></h1><p>Chọn sản phẩm bạn muốn thanh toán.</p></div>
      <PurchaseProgress current={0} />
    </header>
    {notice && <p className="cart-feedback" role="status">{notice}</p>}
    <CartReview selection={selection} preview={preview} onSelectionChange={ids => setChecked({ cartId: cart.cartId, variantIds: ids })} />
  </div>;
}
