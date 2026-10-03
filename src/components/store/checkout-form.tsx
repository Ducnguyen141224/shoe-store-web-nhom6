import { useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import {
  ArrowLeft,
  ArrowRight,
  Check,
  CreditCard,
  Footprints,
  Mail,
  PackageOpen,
  Phone,
  QrCode,
  RotateCcw,
  Shield,
  ShieldCheck,
  Wrench,
} from "lucide-react";
import { useForm } from "react-hook-form";
import { Link, useNavigate } from "react-router-dom";
import { z } from "zod";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { buttonVariants } from "@/components/ui/button";
import { formatPrice } from "@/data/products";
import { shippingFee, type DemoReceipt } from "@/lib/purchase";
import { cn } from "@/lib/utils";

const checkoutSchema = z.object({
  name: z.string().trim().min(2, "Vui lòng nhập họ và tên đầy đủ."),
  phone: z.string().regex(/^(0|\+84)[0-9]{9}$/, "Số điện thoại chưa hợp lệ (ví dụ: 0912345678)."),
  email: z.string().trim().email("Địa chỉ email chưa đúng định dạng."),
  city: z.string().min(1, "Vui lòng chọn tỉnh hoặc thành phố."),
  district: z.string().trim().min(2, "Vui lòng nhập quận / huyện."),
  address: z.string().trim().min(6, "Địa chỉ nhận hàng cần ít nhất 6 ký tự."),
  note: z.string().max(300, "Ghi chú không được quá 300 ký tự.").optional(),
});

type CheckoutValues = z.infer<typeof checkoutSchema>;

export function CheckoutForm() {
  const { items, count, subtotal, clear } = useCart();
  const navigate = useNavigate();
  const shipping = shippingFee(subtotal);
  const [paymentMethod, setPaymentMethod] = useState<"cod" | "qr">("cod");

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<CheckoutValues>({
    resolver: zodResolver(checkoutSchema),
    defaultValues: {
      city: "TP. Hồ Chí Minh",
    },
  });

  const onSubmit = (values: CheckoutValues) => {
    if (items.length === 0) return;
    const receipt: DemoReceipt = {
      items: items.map((item) => ({ ...item })),
      subtotal,
      shipping,
      recipient: values.name,
      phone: values.phone,
      address: `${values.address}, ${values.district}, ${values.city}`,
    };
    clear();
    navigate("/dat-hang-thanh-cong", { state: receipt });
  };

  if (items.length === 0) {
    return (
      <div className="py-16 flex flex-col items-center justify-center text-center">
        <div className="w-20 h-20 rounded-2xl bg-slate-100 flex items-center justify-center text-slate-400 mb-4">
          <PackageOpen size={44} strokeWidth={1.5} aria-hidden="true" />
        </div>
        <h2 className="text-2xl font-bold text-slate-900 mb-2">Chưa có sản phẩm để đặt hàng</h2>
        <p className="text-slate-500 max-w-md mb-6 text-sm sm:text-base">
          Hãy chọn một đôi giày, màu sắc và size phù hợp trong giỏ hàng trước khi tiến hành thanh toán.
        </p>
        <Link to="/san-pham" className={buttonVariants({ variant: "cobalt", size: "lg" })}>
          Khám phá sản phẩm <ArrowRight size={18} aria-hidden="true" />
        </Link>
      </div>
    );
  }

  return (
    <div className="checkout-container">
      {/* Top Header with Stepper */}
      <header className="flex flex-col lg:flex-row lg:items-end justify-between pb-8 mb-8 border-b border-slate-200 gap-6">
        <div className="space-y-1.5 max-w-xl">
          <span className="text-[11px] font-extrabold uppercase tracking-widest text-[var(--cobalt)]">
            Quy trình hoàn tất đơn
          </span>
          <h1 className="text-3xl sm:text-4xl font-extrabold text-slate-900 tracking-tight">
            Thông tin đặt hàng
          </h1>
          <p className="text-sm sm:text-base text-slate-600">
            Điền địa chỉ nhận hàng và kiểm tra lại thông số đôi giày chế tác bạn đã chọn.
          </p>
        </div>

        {/* 3-Step Progression Stepper */}
        <div className="flex items-center gap-2 bg-slate-100/90 px-4 py-2 rounded-full border border-slate-200/60 self-start lg:self-auto select-none">
          <Link
            to="/gio-hang"
            className="flex items-center gap-1.5 py-1 px-2.5 rounded-full text-slate-700 hover:text-slate-900 hover:bg-slate-200/60 transition-colors text-xs font-semibold"
          >
            <span className="w-4 h-4 rounded-full bg-emerald-600 text-white flex items-center justify-center text-[10px]">
              <Check size={11} strokeWidth={3} />
            </span>
            <span>Giỏ hàng</span>
          </Link>

          <span className="w-3 h-[1px] bg-slate-300" />

          <div className="flex items-center gap-1.5 py-1 px-3 rounded-full bg-[var(--cobalt)] text-white shadow-xs text-xs font-bold">
            <span className="w-4 h-4 rounded-full bg-white/20 text-white flex items-center justify-center text-[10px]">
              2
            </span>
            <span>Giao hàng</span>
          </div>

          <span className="w-3 h-[1px] bg-slate-300" />

          <div className="flex items-center gap-1.5 py-1 px-2 text-slate-400 text-xs font-medium">
            <span className="w-4 h-4 rounded-full bg-slate-200 text-slate-600 flex items-center justify-center text-[10px]">
              3
            </span>
            <span className="hidden sm:inline">Hoàn tất</span>
          </div>
        </div>
      </header>

      {/* Main Content Grid: 8 Cols Form + 4 Cols Sticky Summary */}
      <form onSubmit={handleSubmit(onSubmit)} noValidate className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
        {/* Left Column: Form Sections */}
        <div className="lg:col-span-8 space-y-8">
          {/* Section 01: Contact Information */}
          <section className="bg-white p-6 sm:p-7 rounded-xl border border-slate-200 shadow-xs space-y-6">
            <div className="flex items-center gap-3.5 pb-4 border-b border-slate-100">
              <span className="w-7 h-7 rounded-full bg-slate-100 text-slate-900 font-extrabold text-xs flex items-center justify-center border border-slate-200">
                01
              </span>
              <div>
                <h2 className="text-lg font-bold text-slate-900">Thông tin liên hệ</h2>
                <p className="text-xs sm:text-sm text-slate-500">
                  Thông tin xác thực đơn hàng & nhận hóa đơn điện tử
                </p>
              </div>
            </div>

            <div className="space-y-4">
              <div>
                <label htmlFor="name" className="block text-xs font-bold text-slate-800 mb-1.5">
                  Họ và tên <span className="text-rose-500">*</span>
                </label>
                <input
                  id="name"
                  type="text"
                  autoComplete="name"
                  placeholder="Nhập đầy đủ họ và tên người nhận"
                  aria-invalid={!!errors.name}
                  className={cn(
                    "w-full h-11 px-3.5 bg-slate-50 text-slate-900 text-sm rounded-lg border border-slate-200 focus:bg-white focus:outline-none focus:ring-2 focus:ring-[var(--cobalt)] transition-all placeholder:text-slate-400",
                    errors.name && "border-rose-400 bg-rose-50/30 focus:ring-rose-400"
                  )}
                  {...register("name")}
                />
                {errors.name && <p className="text-xs text-rose-600 mt-1 font-medium">{errors.name.message}</p>}
              </div>

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                  <label htmlFor="phone" className="block text-xs font-bold text-slate-800 mb-1.5">
                    Số điện thoại <span className="text-rose-500">*</span>
                  </label>
                  <div className="relative">
                    <Phone size={17} className="absolute left-3.5 top-3 text-slate-400 pointer-events-none" />
                    <input
                      id="phone"
                      type="tel"
                      inputMode="tel"
                      autoComplete="tel"
                      placeholder="0912 345 678"
                      aria-invalid={!!errors.phone}
                      className={cn(
                        "w-full h-11 pl-10 pr-3.5 bg-slate-50 text-slate-900 text-sm rounded-lg border border-slate-200 focus:bg-white focus:outline-none focus:ring-2 focus:ring-[var(--cobalt)] transition-all placeholder:text-slate-400",
                        errors.phone && "border-rose-400 bg-rose-50/30 focus:ring-rose-400"
                      )}
                      {...register("phone")}
                    />
                  </div>
                  {errors.phone && <p className="text-xs text-rose-600 mt-1 font-medium">{errors.phone.message}</p>}
                </div>

                <div>
                  <label htmlFor="email" className="block text-xs font-bold text-slate-800 mb-1.5">
                    Địa chỉ Email <span className="text-rose-500">*</span>
                  </label>
                  <div className="relative">
                    <Mail size={17} className="absolute left-3.5 top-3 text-slate-400 pointer-events-none" />
                    <input
                      id="email"
                      type="email"
                      autoComplete="email"
                      placeholder="email@example.com"
                      aria-invalid={!!errors.email}
                      className={cn(
                        "w-full h-11 pl-10 pr-3.5 bg-slate-50 text-slate-900 text-sm rounded-lg border border-slate-200 focus:bg-white focus:outline-none focus:ring-2 focus:ring-[var(--cobalt)] transition-all placeholder:text-slate-400",
                        errors.email && "border-rose-400 bg-rose-50/30 focus:ring-rose-400"
                      )}
                      {...register("email")}
                    />
                  </div>
                  {errors.email && <p className="text-xs text-rose-600 mt-1 font-medium">{errors.email.message}</p>}
                </div>
              </div>
            </div>
          </section>

          {/* Section 02: Shipping Address */}
          <section className="bg-white p-6 sm:p-7 rounded-xl border border-slate-200 shadow-xs space-y-6">
            <div className="flex items-center gap-3.5 pb-4 border-b border-slate-100">
              <span className="w-7 h-7 rounded-full bg-slate-100 text-slate-900 font-extrabold text-xs flex items-center justify-center border border-slate-200">
                02
              </span>
              <div>
                <h2 className="text-lg font-bold text-slate-900">Địa chỉ giao hàng</h2>
                <p className="text-xs sm:text-sm text-slate-500">
                  Vui lòng cung cấp số nhà, tuyến đường và các chỉ dẫn tiếp cận
                </p>
              </div>
            </div>

            <div className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                  <label htmlFor="city" className="block text-xs font-bold text-slate-800 mb-1.5">
                    Tỉnh / Thành phố <span className="text-rose-500">*</span>
                  </label>
                  <select
                    id="city"
                    aria-invalid={!!errors.city}
                    className={cn(
                      "w-full h-11 px-3.5 bg-slate-50 text-slate-900 text-sm rounded-lg border border-slate-200 focus:bg-white focus:outline-none focus:ring-2 focus:ring-[var(--cobalt)] transition-all cursor-pointer",
                      errors.city && "border-rose-400 bg-rose-50/30"
                    )}
                    {...register("city")}
                  >
                    <option value="TP. Hồ Chí Minh">TP. Hồ Chí Minh</option>
                    <option value="Hà Nội">Hà Nội</option>
                    <option value="Đà Nẵng">Đà Nẵng</option>
                    <option value="Cần Thơ">Cần Thơ</option>
                    <option value="Hải Phòng">Hải Phòng</option>
                    <option value="Bình Dương">Bình Dương</option>
                    <option value="Đồng Nai">Đồng Nai</option>
                    <option value="Khánh Hòa">Khánh Hòa</option>
                    <option value="Lâm Đồng">Lâm Đồng</option>
                  </select>
                  {errors.city && <p className="text-xs text-rose-600 mt-1 font-medium">{errors.city.message}</p>}
                </div>

                <div>
                  <label htmlFor="district" className="block text-xs font-bold text-slate-800 mb-1.5">
                    Quận / Huyện / Thị xã <span className="text-rose-500">*</span>
                  </label>
                  <input
                    id="district"
                    type="text"
                    placeholder="Ví dụ: Quận 1, Quận Gò Vấp..."
                    aria-invalid={!!errors.district}
                    className={cn(
                      "w-full h-11 px-3.5 bg-slate-50 text-slate-900 text-sm rounded-lg border border-slate-200 focus:bg-white focus:outline-none focus:ring-2 focus:ring-[var(--cobalt)] transition-all placeholder:text-slate-400",
                      errors.district && "border-rose-400 bg-rose-50/30 focus:ring-rose-400"
                    )}
                    {...register("district")}
                  />
                  {errors.district && <p className="text-xs text-rose-600 mt-1 font-medium">{errors.district.message}</p>}
                </div>
              </div>

              <div>
                <label htmlFor="address" className="block text-xs font-bold text-slate-800 mb-1.5">
                  Địa chỉ chi tiết (Số nhà, tên đường, tòa nhà) <span className="text-rose-500">*</span>
                </label>
                <input
                  id="address"
                  type="text"
                  autoComplete="street-address"
                  placeholder="Ví dụ: 123 Đường Nguyễn Trãi, Phường Bến Thành"
                  aria-invalid={!!errors.address}
                  className={cn(
                    "w-full h-11 px-3.5 bg-slate-50 text-slate-900 text-sm rounded-lg border border-slate-200 focus:bg-white focus:outline-none focus:ring-2 focus:ring-[var(--cobalt)] transition-all placeholder:text-slate-400",
                    errors.address && "border-rose-400 bg-rose-50/30 focus:ring-rose-400"
                  )}
                  {...register("address")}
                />
                {errors.address && <p className="text-xs text-rose-600 mt-1 font-medium">{errors.address.message}</p>}
              </div>

              <div>
                <div className="flex items-center justify-between mb-1.5">
                  <label htmlFor="note" className="text-xs font-bold text-slate-800">
                    Ghi chú giao hàng
                  </label>
                  <span className="text-xs text-slate-400">Không bắt buộc</span>
                </div>
                <textarea
                  id="note"
                  rows={3}
                  placeholder="Ví dụ: Giao giờ hành chính, gọi điện thoại trước 15 phút..."
                  aria-invalid={!!errors.note}
                  className="w-full p-3.5 bg-slate-50 text-slate-900 text-sm rounded-lg border border-slate-200 focus:bg-white focus:outline-none focus:ring-2 focus:ring-[var(--cobalt)] transition-all placeholder:text-slate-400 resize-none"
                  {...register("note")}
                />
                {errors.note && <p className="text-xs text-rose-600 mt-1 font-medium">{errors.note.message}</p>}
              </div>
            </div>
          </section>

          {/* Section 03: Payment Methods */}
          <section className="bg-white p-6 sm:p-7 rounded-xl border border-slate-200 shadow-xs space-y-6">
            <div className="flex items-center gap-3.5 pb-4 border-b border-slate-100">
              <span className="w-7 h-7 rounded-full bg-slate-100 text-slate-900 font-extrabold text-xs flex items-center justify-center border border-slate-200">
                03
              </span>
              <div>
                <h2 className="text-lg font-bold text-slate-900">Phương thức thanh toán</h2>
                <p className="text-xs sm:text-sm text-slate-500">
                  Lựa chọn giải pháp thanh toán linh hoạt và bảo mật cao
                </p>
              </div>
            </div>

            <div className="space-y-3">
              {/* Option COD */}
              <label
                className={cn(
                  "relative flex items-start p-4 rounded-xl border transition-all cursor-pointer",
                  paymentMethod === "cod"
                    ? "bg-slate-50/80 border-[var(--cobalt)] ring-1 ring-[var(--cobalt)]"
                    : "border-slate-200 hover:bg-slate-50/50"
                )}
              >
                <input
                  type="radio"
                  name="payment"
                  value="cod"
                  checked={paymentMethod === "cod"}
                  onChange={() => setPaymentMethod("cod")}
                  className="mt-1 h-4 w-4 text-[var(--cobalt)] accent-[var(--cobalt)] focus:ring-[var(--cobalt)]"
                />
                <div className="ml-3.5 flex-1">
                  <div className="flex items-center justify-between">
                    <span className="text-sm font-bold text-slate-900">
                      Thanh toán khi nhận hàng (COD)
                    </span>
                    <span className="px-2 py-0.5 rounded-full bg-slate-200/80 text-slate-800 text-[10px] font-extrabold uppercase tracking-wider">
                      Tiện lợi
                    </span>
                  </div>
                  <p className="text-xs text-slate-500 mt-1 leading-relaxed">
                    Kiểm tra đôi giày chế tác và thanh toán bằng tiền mặt trực tiếp cho nhân viên vận chuyển khi nhận kiện hàng.
                  </p>
                </div>
              </label>

              {/* Option VietQR */}
              <label
                className={cn(
                  "relative flex items-start p-4 rounded-xl border transition-all cursor-pointer",
                  paymentMethod === "qr"
                    ? "bg-slate-50/80 border-[var(--cobalt)] ring-1 ring-[var(--cobalt)]"
                    : "border-slate-200 hover:bg-slate-50/50"
                )}
              >
                <input
                  type="radio"
                  name="payment"
                  value="qr"
                  checked={paymentMethod === "qr"}
                  onChange={() => setPaymentMethod("qr")}
                  className="mt-1 h-4 w-4 text-[var(--cobalt)] accent-[var(--cobalt)] focus:ring-[var(--cobalt)]"
                />
                <div className="ml-3.5 flex-1">
                  <div className="flex items-center justify-between">
                    <span className="text-sm font-bold text-slate-900">
                      Chuyển khoản QR Siêu tốc (VietQR 24/7)
                    </span>
                    <span className="flex items-center gap-1 text-[11px] font-bold text-[var(--cobalt)]">
                      <QrCode size={14} />
                      Khuyên dùng
                    </span>
                  </div>
                  <p className="text-xs text-slate-500 mt-1 leading-relaxed">
                    Quét mã QR qua tất cả ứng dụng ngân hàng và ví điện tử, tự động khớp lệnh đơn hàng lập tức.
                  </p>
                </div>
              </label>
            </div>
          </section>

          {/* Footer Back navigation */}
          <div className="flex items-center justify-between pt-2">
            <Link
              to="/gio-hang"
              className="inline-flex items-center gap-2 text-sm font-semibold text-slate-600 hover:text-slate-900 transition-colors group"
            >
              <ArrowLeft size={16} className="transition-transform group-hover:-translate-x-1" />
              <span>Quay lại giỏ hàng</span>
            </Link>

            <div className="flex items-center gap-1.5 text-xs text-slate-500">
              <ShieldCheck size={16} className="text-emerald-600" />
              <span>Mã hóa bảo mật 256-bit SSL</span>
            </div>
          </div>
        </div>

        {/* Right Column: Sticky Order Summary */}
        <div className="lg:col-span-4 sticky top-24 space-y-6">
          <aside className="bg-white rounded-xl border border-slate-200 p-6 shadow-sm space-y-5">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <h2 className="text-lg font-bold text-slate-900">Đơn hàng của bạn</h2>
              <span className="px-2.5 py-0.5 rounded-full bg-slate-100 text-xs font-semibold text-slate-700">
                {count} sản phẩm
              </span>
            </div>

            {/* Product Items List */}
            <div className="space-y-3 max-h-72 overflow-y-auto pr-1">
              {items.map((item) => (
                <div
                  key={item.id}
                  className="flex items-center gap-3.5 p-2.5 rounded-lg bg-slate-50/70 border border-slate-100"
                >
                  <div className="relative w-16 h-16 rounded-lg overflow-hidden bg-white shrink-0 border border-slate-200/60">
                    <ProductMedia index={item.product.imageIndex} alt={item.product.name} />
                    <span className="absolute top-1 right-1 w-5 h-5 rounded-full bg-slate-900 text-white text-[10px] font-bold flex items-center justify-center">
                      {item.quantity}
                    </span>
                  </div>

                  <div className="flex-1 min-w-0">
                    <h3 className="text-xs font-bold text-slate-900 truncate">
                      {item.product.name}
                    </h3>
                    <p className="text-[11px] text-slate-500 truncate mt-0.5">
                      {item.color} · Size EU {item.size}
                    </p>
                    <div className="text-xs font-extrabold text-slate-900 mt-1">
                      {formatPrice(item.product.price * item.quantity)}
                    </div>
                  </div>
                </div>
              ))}
            </div>

            {/* Price Calculations */}
            <div className="space-y-2.5 pt-2 border-t border-slate-100 text-xs sm:text-sm text-slate-600">
              <div className="flex justify-between items-center">
                <span>Tạm tính</span>
                <span className="font-semibold text-slate-900">{formatPrice(subtotal)}</span>
              </div>

              <div className="flex justify-between items-center">
                <span>Vận chuyển dự kiến</span>
                {shipping === 0 ? (
                  <span className="font-bold text-emerald-700">Miễn phí</span>
                ) : (
                  <span className="font-semibold text-slate-900">{formatPrice(shipping)}</span>
                )}
              </div>

              <div className="flex justify-between items-center">
                <span>Bảo hiểm kiện hàng</span>
                <span className="font-medium text-slate-500">Đã bao gồm</span>
              </div>
            </div>

            {/* Total Box */}
            <div className="pt-3 border-t border-slate-200">
              <div className="flex justify-between items-baseline">
                <div>
                  <span className="text-sm font-bold text-slate-900 block">Tổng cộng</span>
                  <p className="text-[11px] text-slate-500">(Đã bao gồm thuế GTGT)</p>
                </div>
                <span className="text-xl sm:text-2xl font-extrabold text-[var(--cobalt)]">
                  {formatPrice(subtotal + shipping)}
                </span>
              </div>
            </div>

            {/* Submit Button */}
            <button
              type="submit"
              disabled={isSubmitting}
              className={cn(
                buttonVariants({ variant: "cobalt", size: "lg" }),
                "w-full h-12 shadow-sm font-bold flex items-center justify-center gap-2 cursor-pointer"
              )}
            >
              <span>{isSubmitting ? "Đang xử lý..." : "Xác nhận đặt hàng"}</span>
              <ArrowRight size={18} />
            </button>

            {/* Reassurance Disclaimer */}
            <div className="bg-slate-50 p-3 rounded-lg flex items-start gap-2 text-slate-600 border border-slate-200/60">
              <Shield size={16} className="text-[var(--cobalt)] shrink-0 mt-0.5" />
              <p className="text-[11px] leading-relaxed">
                Đơn hàng sẽ được nhân viên chăm sóc khách hàng SOLEVA gọi điện xác nhận trong vòng 15 phút trước khi tiến hành đóng gói.
              </p>
            </div>

            {/* Quick Commitments */}
            <div className="grid grid-cols-2 gap-2 pt-1 text-center text-[11px] font-medium text-slate-500">
              <div className="flex items-center gap-1 justify-center">
                <RotateCcw size={13} className="text-[var(--cobalt)]" />
                <span>Đổi size 30 ngày</span>
              </div>
              <div className="flex items-center gap-1 justify-center">
                <Wrench size={13} className="text-[var(--cobalt)]" />
                <span>Bảo hành 1 năm</span>
              </div>
            </div>
          </aside>

          {/* Footwear Engineering Highlight */}
          <div className="bg-slate-50 p-4 rounded-xl border border-slate-200/80 flex items-center gap-3.5">
            <div className="w-11 h-11 rounded-lg bg-white shadow-xs border border-slate-200 flex items-center justify-center text-[var(--cobalt)] shrink-0">
              <Footprints size={20} />
            </div>
            <div>
              <h4 className="text-xs font-bold text-slate-900">Đệm chân Ortho-Form™</h4>
              <p className="text-[11px] text-slate-500 mt-0.5 leading-snug">
                Sản phẩm bao gồm lót đệm hỗ trợ vòm bàn chân chuẩn công thái học.
              </p>
            </div>
          </div>
        </div>
      </form>
    </div>
  );
}
