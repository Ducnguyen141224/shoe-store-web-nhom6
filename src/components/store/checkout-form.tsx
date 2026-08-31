import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useNavigate } from "react-router-dom";
import { z } from "zod";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";
import { formatPrice } from "@/data/products";

const checkoutSchema = z.object({
  name: z.string().min(2, "Vui lòng nhập họ và tên."),
  email: z.email("Email chưa đúng định dạng."),
  phone: z.string().regex(/^(0|\+84)[0-9]{9}$/, "Số điện thoại chưa hợp lệ."),
  city: z.string().min(1, "Vui lòng chọn tỉnh hoặc thành phố."),
  district: z.string().min(2, "Vui lòng nhập quận hoặc huyện."),
  address: z.string().min(8, "Địa chỉ cần có ít nhất 8 ký tự."),
  note: z.string().max(300, "Ghi chú không quá 300 ký tự.").optional(),
});

type CheckoutValues = z.infer<typeof checkoutSchema>;

export function CheckoutForm() {
  const { items, subtotal, clear } = useCart();
  const navigate = useNavigate();
  const shipping = subtotal >= 1500000 ? 0 : 30000;
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<CheckoutValues>({ resolver: zodResolver(checkoutSchema) });
  const onSubmit = async () => { await new Promise((resolve) => setTimeout(resolve, 450)); clear(); navigate("/dat-hang-thanh-cong"); };

  return (
    <form className="checkout-layout" onSubmit={handleSubmit(onSubmit)} noValidate>
      <section className="checkout-form-section" aria-labelledby="shipping-title">
        <h1 id="shipping-title">Thông tin giao hàng</h1><p>Điền thông tin người nhận để SOLEVA chuẩn bị đơn hàng.</p>
        <div className="form-grid">
          <div className="field"><label htmlFor="name">Họ và tên</label><input id="name" autoComplete="name" aria-invalid={!!errors.name} aria-describedby={errors.name ? "name-error" : undefined} {...register("name")} />{errors.name && <span id="name-error" className="field-error">{errors.name.message}</span>}</div>
          <div className="field"><label htmlFor="phone">Số điện thoại</label><input id="phone" inputMode="tel" autoComplete="tel" placeholder="0912345678" aria-invalid={!!errors.phone} aria-describedby={errors.phone ? "phone-error" : undefined} {...register("phone")} />{errors.phone && <span id="phone-error" className="field-error">{errors.phone.message}</span>}</div>
          <div className="field form-span"><label htmlFor="email">Email</label><input id="email" type="email" autoComplete="email" aria-invalid={!!errors.email} aria-describedby={errors.email ? "email-error" : undefined} {...register("email")} />{errors.email && <span id="email-error" className="field-error">{errors.email.message}</span>}</div>
          <div className="field"><label htmlFor="city">Tỉnh / Thành phố</label><select id="city" defaultValue="" aria-invalid={!!errors.city} aria-describedby={errors.city ? "city-error" : undefined} {...register("city")}><option value="" disabled>Chọn khu vực</option><option>TP. Hồ Chí Minh</option><option>Hà Nội</option><option>Đà Nẵng</option><option>Cần Thơ</option></select>{errors.city && <span id="city-error" className="field-error">{errors.city.message}</span>}</div>
          <div className="field"><label htmlFor="district">Quận / Huyện</label><input id="district" autoComplete="address-level2" aria-invalid={!!errors.district} aria-describedby={errors.district ? "district-error" : undefined} {...register("district")} />{errors.district && <span id="district-error" className="field-error">{errors.district.message}</span>}</div>
          <div className="field form-span"><label htmlFor="address">Địa chỉ</label><input id="address" autoComplete="street-address" placeholder="Số nhà, tên đường, phường / xã" aria-invalid={!!errors.address} aria-describedby={errors.address ? "address-error" : undefined} {...register("address")} />{errors.address && <span id="address-error" className="field-error">{errors.address.message}</span>}</div>
          <div className="field form-span"><label htmlFor="note">Ghi chú <span className="muted">(không bắt buộc)</span></label><textarea id="note" {...register("note")} /></div>
        </div>
      </section>
      <aside className="checkout-summary" aria-labelledby="checkout-summary-title"><h2 id="checkout-summary-title">Đơn hàng của bạn</h2><div className="checkout-products">{items.length > 0 ? items.map((item) => <div className="checkout-product" key={item.id}><div className="checkout-thumb"><ProductMedia index={item.product.imageIndex} alt="" /><span>{item.quantity}</span></div><div><strong>{item.product.name}</strong><p>{item.color} · Size {item.size}</p></div><span className="price">{formatPrice(item.product.price * item.quantity)}</span></div>) : <p className="muted">Giỏ hàng đang trống. Bạn có thể thử form bằng dữ liệu demo.</p>}</div><dl><div><dt>Tạm tính</dt><dd>{formatPrice(subtotal)}</dd></div><div><dt>Vận chuyển</dt><dd>{shipping ? formatPrice(shipping) : "Miễn phí"}</dd></div><div className="summary-total"><dt>Tổng cộng</dt><dd>{formatPrice(subtotal + shipping)}</dd></div></dl><Button type="submit" variant="cobalt" size="lg" className="w-full" disabled={isSubmitting} aria-busy={isSubmitting}>{isSubmitting ? "Đang xác nhận..." : "Xác nhận đặt hàng"}</Button><p className="secure-note">Bằng việc đặt hàng, bạn xác nhận thông tin giao nhận là chính xác.</p></aside>
    </form>
  );
}
