import { Minus, PackageOpen, Plus, Trash2 } from "lucide-react";
import { Link } from "react-router-dom";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { buttonVariants } from "@/components/ui/button";
import { formatPrice } from "@/data/products";
import { cn } from "@/lib/utils";

export default function CartPage() {
  const { items, subtotal, updateQuantity, removeItem } = useCart();
  const shipping = subtotal >= 1500000 ? 0 : 30000;
  if (items.length === 0) return <div className="shell empty-state cart-empty"><PackageOpen size={54} strokeWidth={1.5} aria-hidden="true" /><h1>Giỏ hàng của bạn đang trống</h1><p>Khám phá các thiết kế mới và chọn đôi giày phù hợp với chuyển động của bạn.</p><Link to="/san-pham" className={buttonVariants({ variant: "cobalt", size: "lg" })}>Tiếp tục mua sắm</Link></div>;
  return (
    <div className="shell cart-page">
      <h1>Giỏ hàng <span>{items.length}</span></h1>
      <div className="cart-layout">
        <section className="cart-items" aria-label="Sản phẩm trong giỏ hàng">
          {items.map((item) => (
            <article className="cart-item" key={item.id}>
              <Link to={`/san-pham/${item.product.slug}`} className="cart-item-image"><ProductMedia index={item.product.imageIndex} alt={item.product.name} /></Link>
              <div className="cart-item-main"><Link to={`/san-pham/${item.product.slug}`}><h2>{item.product.name}</h2></Link><p>{item.color} · Size {item.size}</p><strong className="price">{formatPrice(item.product.price)}</strong></div>
              <div className="cart-item-actions"><div className="quantity-control"><button aria-label={`Giảm số lượng ${item.product.name}`} disabled={item.quantity === 1} onClick={() => updateQuantity(item.id, item.quantity - 1)}><Minus size={16} aria-hidden="true" /></button><output>{item.quantity}</output><button aria-label={`Tăng số lượng ${item.product.name}`} disabled={item.quantity === item.product.stock} onClick={() => updateQuantity(item.id, item.quantity + 1)}><Plus size={16} aria-hidden="true" /></button></div><button className="remove-button" onClick={() => removeItem(item.id)}><Trash2 size={16} aria-hidden="true" /> Xóa</button></div>
            </article>
          ))}
        </section>
        <aside className="order-summary" aria-labelledby="summary-title"><h2 id="summary-title">Tóm tắt đơn hàng</h2><dl><div><dt>Tạm tính</dt><dd>{formatPrice(subtotal)}</dd></div><div><dt>Phí vận chuyển</dt><dd>{shipping === 0 ? "Miễn phí" : formatPrice(shipping)}</dd></div><div><dt>Khuyến mãi</dt><dd>0đ</dd></div><div className="summary-total"><dt>Tổng cộng</dt><dd>{formatPrice(subtotal + shipping)}</dd></div></dl><Link to="/thanh-toan" className={cn(buttonVariants({ variant: "cobalt", size: "lg" }), "w-full")}>Tiến hành thanh toán</Link><p>Giá đã bao gồm thuế. Phí vận chuyển được xác nhận tại bước tiếp theo.</p></aside>
      </div>
    </div>
  );
}
