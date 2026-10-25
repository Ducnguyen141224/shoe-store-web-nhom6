import { CartReview } from "@/components/store/cart-review";
import { useCart } from "@/components/store/cart-context";
import { PurchaseProgress } from "@/components/store/purchase-progress";
export default function CartPage() {
  const cart = useCart();
  return <div className="shell purchase-page cart-page pb-20">
    <header className="purchase-page-header">
      <div><h1>Giỏ hàng <span>({cart.count})</span></h1><p>Kiểm tra sản phẩm, màu sắc và kích cỡ trước khi thanh toán.</p></div>
      <PurchaseProgress current={0} />
    </header>
    <CartReview />
  </div>;
}
