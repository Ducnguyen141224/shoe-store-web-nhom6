import { useState } from "react";
import { Link } from "react-router-dom";
import { useCart } from "@/components/store/cart-context";
import { CartReview } from "@/components/store/cart-review";
import { buttonVariants } from "@/components/ui/button";
import type { Quote } from "@/services/order-api";
export default function CartPage() {
  const { items } = useCart();
  const [quote, setQuote] = useState<Quote>();
  return <div className="shell purchase-page cart-page pb-20">
    <h1 className="text-3xl font-bold">Giỏ hàng</h1>
    <CartReview useServerCart={items.length === 0} onQuote={setQuote} />
    {quote && <Link className={buttonVariants({ variant: "cobalt" })} to="/thanh-toan?source=session">Tiến hành đặt hàng</Link>}
    <Link className="block mt-5" to="/san-pham">Tiếp tục mua sắm</Link>
  </div>;
}
