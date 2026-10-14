import { ArrowRight, Check, MapPin, PackageOpen } from "lucide-react";
import { Link, useLocation } from "react-router-dom";
import { ProductMedia } from "@/components/store/product-media";
import { PurchaseProgress } from "@/components/store/purchase-progress";
import { buttonVariants } from "@/components/ui/button";
import { formatPrice } from "@/data/products";
import type { DemoReceipt } from "@/lib/purchase";

export default function SuccessPage() {
  const { state } = useLocation();
  const receipt = state as DemoReceipt | null;

  if (!receipt?.items?.length) {
    return <div className="shell purchase-page order-success"><div className="empty-state success-empty"><PackageOpen size={48} strokeWidth={1.5} aria-hidden="true" /><h1>Không có thông tin đơn hàng</h1><p>Bản xem trước đơn hàng chỉ hiển thị ngay sau khi hoàn tất biểu mẫu.</p><Link to="/san-pham" className={buttonVariants({ variant: "cobalt", size: "lg" })}>Khám phá sản phẩm <ArrowRight size={18} aria-hidden="true" /></Link></div></div>;
  }

  return (
    <div className="shell purchase-page order-success">
      <PurchaseProgress current={2} />
      <div className="success-heading"><span className="success-icon"><Check size={30} strokeWidth={2.4} aria-hidden="true" /></span><div><h1>Đã hoàn tất bản xem trước</h1><p>Thông tin bạn vừa nhập được tóm tắt bên dưới. Đơn hàng chưa được gửi đến hệ thống.</p></div></div>
      <div className="success-layout">
        <section className="success-main" aria-labelledby="success-products-title">
          <div className="success-section-head"><h2 id="success-products-title">Sản phẩm đã chọn</h2><span>{receipt.items.reduce((sum, item) => sum + item.quantity, 0)} sản phẩm</span></div>
          <div className="success-products">{receipt.items.map((item) => <div className="success-product" key={item.id}><div className="success-product-image"><ProductMedia index={item.product.imageIndex} alt="" /></div><div><strong>{item.product.name}</strong><p>{item.color} · Size EU {item.size} · Số lượng {item.quantity}</p></div><strong className="price">{formatPrice(item.product.price * item.quantity)}</strong></div>)}</div>
          <div className="success-delivery"><MapPin size={20} aria-hidden="true" /><div><h2>Thông tin nhận hàng</h2><p><strong>{receipt.recipient}</strong> · {receipt.phone}</p><p>{receipt.address}</p><p>Thanh toán khi nhận hàng</p></div></div>
        </section>
        <aside className="success-summary" aria-labelledby="success-summary-title"><h2 id="success-summary-title">Tổng kết</h2><dl><div><dt>Tạm tính</dt><dd>{formatPrice(receipt.subtotal)}</dd></div><div><dt>Vận chuyển dự kiến</dt><dd>{receipt.shipping ? formatPrice(receipt.shipping) : "Miễn phí"}</dd></div><div className="summary-total"><dt>Tổng cộng</dt><dd>{formatPrice(receipt.subtotal + receipt.shipping)}</dd></div></dl><Link to="/san-pham" className={buttonVariants({ variant: "cobalt", size: "lg" })}>Tiếp tục mua sắm <ArrowRight size={18} aria-hidden="true" /></Link><p>Đây là bản demo giao diện. Chưa có mã đơn hoặc email xác nhận.</p></aside>
      </div>
    </div>
  );
}
