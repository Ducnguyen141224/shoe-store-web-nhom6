import { useState } from "react";
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Minus,
  PackageOpen,
  Plus,
  ReceiptText,
  ShieldCheck,
  Trash2,
  Truck,
  RotateCcw,
  Sparkles,
  Lock,
  CreditCard,
  Tag,
} from "lucide-react";
import { Link } from "react-router-dom";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { buttonVariants } from "@/components/ui/button";
import { formatPrice } from "@/data/products";
import { shippingFee, FREE_SHIPPING_THRESHOLD } from "@/lib/purchase";
import { cn } from "@/lib/utils";

export default function CartPage() {
  const { items, count, subtotal, updateQuantity, removeItem } = useCart();
  const [couponCode, setCouponCode] = useState("");
  const [discountPercent, setDiscountPercent] = useState(0);
  const [couponMessage, setCouponMessage] = useState<{ text: string; error?: boolean } | null>(null);

  const baseShipping = shippingFee(subtotal);
  const discountAmount = Math.round(subtotal * (discountPercent / 100));
  const finalTotal = Math.max(0, subtotal - discountAmount + baseShipping);
  const isFreeShipping = baseShipping === 0;
  const neededForFreeShip = Math.max(0, FREE_SHIPPING_THRESHOLD - subtotal);
  const freeShipProgress = Math.min(100, Math.round((subtotal / FREE_SHIPPING_THRESHOLD) * 100));

  const handleApplyCoupon = (e: React.FormEvent) => {
    e.preventDefault();
    const code = couponCode.trim().toUpperCase();
    if (!code) {
      setCouponMessage({ text: "Vui lòng nhập mã khuyến mại", error: true });
      return;
    }
    if (code === "SOLEVA2025" || code === "SOLEVA10" || code === "GIAM10") {
      setDiscountPercent(10);
      setCouponMessage({ text: `Đã áp dụng mã ${code}: Giảm 10% đơn hàng!`, error: false });
    } else {
      setCouponMessage({ text: "Mã khuyến mại không hợp lệ hoặc đã hết hạn.", error: true });
    }
  };

  return (
    <div className="shell purchase-page cart-page pb-20">
      {/* Header Section with Stepper */}
      <header className="flex flex-col md:flex-row md:items-end justify-between pb-8 mb-8 border-b border-slate-200 gap-6">
        <div>
          <div className="flex items-baseline gap-2">
            <h1 className="text-3xl sm:text-4xl font-extrabold tracking-tight text-slate-900">
              Giỏ hàng
            </h1>
            <span className="text-xl sm:text-2xl font-bold text-slate-500">
              ({count})
            </span>
          </div>
          <p className="text-sm sm:text-base text-slate-600 mt-2">
            Kiểm tra mẫu giày, màu sắc và size trước khi đặt hàng.
          </p>
        </div>

        {/* 3-Step Progress Indicator */}
        <div className="flex items-center gap-2 select-none self-start md:self-end bg-slate-100/80 px-4 py-2 rounded-full border border-slate-200/60">
          <div className="flex items-center gap-2">
            <div className="w-6 h-6 rounded-full bg-[var(--cobalt)] text-white text-xs flex items-center justify-center font-bold shadow-sm">
              1
            </div>
            <span className="text-xs sm:text-sm font-bold text-slate-900">Giỏ hàng</span>
          </div>
          <div className="w-6 h-[2px] bg-[var(--cobalt)]" />
          <div className="flex items-center gap-2 opacity-50">
            <div className="w-6 h-6 rounded-full bg-slate-300 text-slate-700 text-xs flex items-center justify-center font-medium">
              2
            </div>
            <span className="text-xs sm:text-sm font-medium text-slate-700 hidden sm:inline">Giao hàng</span>
          </div>
          <div className="w-6 h-[2px] bg-slate-200" />
          <div className="flex items-center gap-2 opacity-40">
            <div className="w-6 h-6 rounded-full bg-slate-300 text-slate-700 text-xs flex items-center justify-center font-medium">
              3
            </div>
            <span className="text-xs sm:text-sm font-medium text-slate-700 hidden sm:inline">Hoàn tất</span>
          </div>
        </div>
      </header>

      {items.length === 0 ? (
        <div className="empty-state cart-empty py-16 flex flex-col items-center justify-center text-center">
          <div className="w-20 h-20 rounded-2xl bg-slate-100 flex items-center justify-center text-slate-400 mb-4">
            <PackageOpen size={44} strokeWidth={1.5} aria-hidden="true" />
          </div>
          <h2 className="text-2xl font-bold text-slate-900 mb-2">Giỏ hàng của bạn đang trống</h2>
          <p className="text-slate-500 max-w-md mb-6 text-sm sm:text-base">
            Khám phá các mẫu giày thể thao, running và lifestyle chế tác tinh xảo để chọn đôi giày ưng ý nhất.
          </p>
          <Link to="/san-pham" className={buttonVariants({ variant: "cobalt", size: "lg" })}>
            Khám phá sản phẩm <ArrowRight size={18} aria-hidden="true" />
          </Link>
        </div>
      ) : (
        <div>
          {/* Free Shipping Notice Banner */}
          <div className="rounded-xl border border-slate-200/80 bg-slate-50 p-4 sm:p-5 mb-8 flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-sm">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-lg bg-[var(--cobalt)]/10 text-[var(--cobalt)] flex items-center justify-center shrink-0">
                <Truck size={22} />
              </div>
              <div>
                {isFreeShipping ? (
                  <p className="text-sm font-medium text-slate-800">
                    <strong className="font-bold text-slate-900">Đơn hàng đủ điều kiện Freeship!</strong> Bạn được miễn phí giao hàng tiêu chuẩn toàn quốc.
                  </p>
                ) : (
                  <div>
                    <p className="text-sm font-medium text-slate-800">
                      Mua thêm <strong className="font-bold text-[var(--cobalt)]">{formatPrice(neededForFreeShip)}</strong> để được <strong className="font-bold text-emerald-700">Miễn phí giao hàng</strong> toàn quốc.
                    </p>
                    <div className="w-48 sm:w-64 h-1.5 bg-slate-200 rounded-full mt-2 overflow-hidden">
                      <div
                        className="h-full bg-[var(--cobalt)] rounded-full transition-all duration-300"
                        style={{ width: `${freeShipProgress}%` }}
                      />
                    </div>
                  </div>
                )}
              </div>
            </div>
            {isFreeShipping && (
              <div className="flex items-center gap-1.5 text-[var(--cobalt)] text-xs sm:text-sm font-bold bg-[var(--cobalt)]/10 px-3 py-1.5 rounded-full shrink-0 self-start sm:self-auto">
                <CheckCircle2 size={16} />
                <span>Tiết kiệm 30.000₫</span>
              </div>
            )}
          </div>

          {/* Main Grid: Items (8 cols) & Sticky Summary (4 cols) */}
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
            {/* Left Column: Item List & Services */}
            <div className="lg:col-span-8 flex flex-col gap-6">
              <div className="flex items-center justify-between pb-2 border-b border-slate-200">
                <span className="text-xs uppercase font-extrabold tracking-wider text-slate-500">
                  Sản phẩm đã chọn
                </span>
                <span className="text-sm font-semibold text-slate-700">{count} sản phẩm</span>
              </div>

              {/* Items List */}
              <div className="space-y-4">
                {items.map((item) => (
                  <article
                    key={item.id}
                    className="bg-white rounded-xl border border-slate-200 p-4 sm:p-6 shadow-sm hover:shadow transition-shadow flex flex-col sm:flex-row items-start sm:items-center justify-between gap-5"
                  >
                    {/* Image & Details */}
                    <div className="flex items-center gap-4 sm:gap-5 w-full sm:w-auto">
                      <Link
                        to={`/san-pham/${item.product.slug}`}
                        className="w-24 h-24 sm:w-28 sm:h-28 rounded-xl bg-slate-100 shrink-0 overflow-hidden relative group border border-slate-100"
                        aria-label={`Xem ${item.product.name}`}
                      >
                        <ProductMedia index={item.product.imageIndex} alt={item.product.name} />
                        {item.product.status && item.product.status !== "standard" && (
                          <span className="absolute top-1.5 left-1.5 bg-slate-900 text-white text-[9px] font-bold px-1.5 py-0.5 rounded uppercase tracking-wider">
                            {item.product.status === "new" ? "Mới" : item.product.status === "bestseller" ? "Hot" : "Sale"}
                          </span>
                        )}
                      </Link>

                      <div className="flex flex-col gap-1 min-w-0">
                        <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
                          {item.product.category}
                        </span>
                        <Link
                          to={`/san-pham/${item.product.slug}`}
                          className="text-base sm:text-lg font-bold text-slate-900 hover:text-[var(--cobalt)] transition-colors truncate"
                        >
                          {item.product.name}
                        </Link>

                        <div className="flex flex-wrap items-center gap-1.5 text-xs text-slate-600 mt-1">
                          <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-slate-100 font-medium text-slate-700">
                            Màu: <strong className="ml-1 text-slate-900">{item.color}</strong>
                          </span>
                          <span className="inline-flex items-center px-2 py-0.5 rounded-md bg-slate-100 font-medium text-slate-700">
                            Size: <strong className="ml-1 text-slate-900">EU {item.size}</strong>
                          </span>
                        </div>

                        <div className="text-xs text-slate-500 mt-1">
                          Đơn giá: <span className="font-semibold text-slate-800">{formatPrice(item.product.price)}</span>
                        </div>
                      </div>
                    </div>

                    {/* Quantity & Actions */}
                    <div className="flex sm:flex-col items-center sm:items-end justify-between w-full sm:w-auto gap-4 pt-3 sm:pt-0 border-t sm:border-t-0 border-slate-100">
                      <div className="text-left sm:text-right">
                        <div className="text-base sm:text-lg font-extrabold text-slate-900">
                          {formatPrice(item.product.price * item.quantity)}
                        </div>
                        <span className="text-[11px] font-medium text-slate-500">
                          Còn {item.product.stock} đôi
                        </span>
                      </div>

                      <div className="flex items-center gap-3">
                        {/* Quantity Counter */}
                        <div className="flex items-center bg-slate-100 rounded-lg p-0.5 border border-slate-200/80">
                          <button
                            type="button"
                            aria-label={`Giảm số lượng ${item.product.name}`}
                            disabled={item.quantity === 1}
                            onClick={() => updateQuantity(item.id, item.quantity - 1)}
                            className="w-8 h-8 rounded-md flex items-center justify-center text-slate-700 hover:bg-white hover:shadow-xs transition-all disabled:opacity-30 disabled:hover:bg-transparent"
                          >
                            <Minus size={14} />
                          </button>
                          <span className="w-8 text-center text-xs font-bold text-slate-900 select-none">
                            {item.quantity}
                          </span>
                          <button
                            type="button"
                            aria-label={`Tăng số lượng ${item.product.name}`}
                            disabled={item.quantity >= item.product.stock}
                            onClick={() => updateQuantity(item.id, item.quantity + 1)}
                            className="w-8 h-8 rounded-md flex items-center justify-center text-slate-700 hover:bg-white hover:shadow-xs transition-all disabled:opacity-30 disabled:hover:bg-transparent"
                          >
                            <Plus size={14} />
                          </button>
                        </div>

                        {/* Trash Button */}
                        <button
                          type="button"
                          onClick={() => removeItem(item.id)}
                          className="text-slate-400 hover:text-rose-600 p-2 rounded-lg hover:bg-rose-50 transition-colors flex items-center gap-1 text-xs"
                          title="Xóa sản phẩm"
                          aria-label={`Xóa ${item.product.name}`}
                        >
                          <Trash2 size={16} />
                          <span className="hidden sm:inline">Xóa</span>
                        </button>
                      </div>
                    </div>
                  </article>
                ))}
              </div>

              {/* Navigation Back */}
              <div className="flex items-center justify-between pt-2">
                <Link
                  to="/san-pham"
                  className="inline-flex items-center gap-2 text-sm font-bold text-slate-800 hover:text-[var(--cobalt)] transition-colors group"
                >
                  <ArrowLeft size={16} className="transition-transform group-hover:-translate-x-1" />
                  <span>Tiếp tục mua sắm</span>
                </Link>
              </div>

              {/* Reassurance Matrix */}
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 mt-6 pt-6 border-t border-slate-200">
                <div className="flex items-start gap-3 p-4 rounded-xl bg-slate-50 border border-slate-200/60">
                  <div className="w-9 h-9 rounded-lg bg-white shadow-xs border border-slate-200 flex items-center justify-center text-[var(--cobalt)] shrink-0">
                    <RotateCcw size={18} />
                  </div>
                  <div>
                    <h4 className="text-xs font-bold text-slate-900">Đổi trả 30 ngày</h4>
                    <p className="text-xs text-slate-500 mt-0.5 leading-relaxed">
                      Đổi size tận nơi miễn phí hoàn toàn nếu chưa ưng ý.
                    </p>
                  </div>
                </div>

                <div className="flex items-start gap-3 p-4 rounded-xl bg-slate-50 border border-slate-200/60">
                  <div className="w-9 h-9 rounded-lg bg-white shadow-xs border border-slate-200 flex items-center justify-center text-[var(--cobalt)] shrink-0">
                    <ShieldCheck size={18} />
                  </div>
                  <div>
                    <h4 className="text-xs font-bold text-slate-900">Chính hãng 100%</h4>
                    <p className="text-xs text-slate-500 mt-0.5 leading-relaxed">
                      Bảo hành đế giày và chỉ may 12 tháng từ SOLEVA.
                    </p>
                  </div>
                </div>

                <div className="flex items-start gap-3 p-4 rounded-xl bg-slate-50 border border-slate-200/60">
                  <div className="w-9 h-9 rounded-lg bg-white shadow-xs border border-slate-200 flex items-center justify-center text-[var(--cobalt)] shrink-0">
                    <Sparkles size={18} />
                  </div>
                  <div>
                    <h4 className="text-xs font-bold text-slate-900">Chuẩn bảo quản</h4>
                    <p className="text-xs text-slate-500 mt-0.5 leading-relaxed">
                      Hộp 2 lớp cao cấp kèm túi vải canvas chống ẩm.
                    </p>
                  </div>
                </div>
              </div>
            </div>

            {/* Right Column: Sticky Order Summary */}
            <div className="lg:col-span-4 sticky top-24">
              <aside className="bg-white rounded-xl border border-slate-200 p-6 shadow-sm flex flex-col gap-6">
                <div className="flex items-center justify-between pb-3 border-b border-slate-100">
                  <h2 className="text-lg font-bold text-slate-900">Tóm tắt đơn hàng</h2>
                  <ReceiptText size={20} className="text-slate-400" />
                </div>

                {/* Calculations */}
                <div className="space-y-3 text-sm text-slate-600">
                  <div className="flex items-center justify-between">
                    <span>Tạm tính</span>
                    <span className="font-semibold text-slate-900">{formatPrice(subtotal)}</span>
                  </div>

                  <div className="flex items-center justify-between">
                    <span>Vận chuyển dự kiến</span>
                    {isFreeShipping ? (
                      <span className="inline-flex items-center px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 text-xs font-bold border border-emerald-200">
                        Miễn phí
                      </span>
                    ) : (
                      <span className="font-semibold text-slate-900">{formatPrice(baseShipping)}</span>
                    )}
                  </div>

                  {discountAmount > 0 && (
                    <div className="flex items-center justify-between text-emerald-700 font-medium">
                      <span>Giảm giá ({discountPercent}%)</span>
                      <span>-{formatPrice(discountAmount)}</span>
                    </div>
                  )}

                  {/* Voucher Input */}
                  <form onSubmit={handleApplyCoupon} className="pt-2">
                    <label htmlFor="coupon" className="block text-[11px] font-bold uppercase tracking-wider text-slate-500 mb-1.5">
                      Mã khuyến mại
                    </label>
                    <div className="flex gap-2">
                      <div className="relative flex-1">
                        <Tag size={15} className="absolute left-3 top-3 text-slate-400" />
                        <input
                          id="coupon"
                          type="text"
                          value={couponCode}
                          onChange={(e) => setCouponCode(e.target.value)}
                          placeholder="SOLEVA2025"
                          className="w-full h-10 pl-9 pr-3 rounded-lg border border-slate-200 bg-slate-50 text-xs font-semibold uppercase tracking-wider focus:bg-white focus:outline-none focus:ring-2 focus:ring-[var(--cobalt)] transition-all"
                        />
                      </div>
                      <button
                        type="submit"
                        className="h-10 px-4 bg-slate-900 hover:bg-slate-800 text-white rounded-lg text-xs font-bold transition-colors shrink-0"
                      >
                        Áp dụng
                      </button>
                    </div>
                    {couponMessage && (
                      <p className={cn("text-xs mt-1.5", couponMessage.error ? "text-rose-600" : "text-emerald-700 font-medium")}>
                        {couponMessage.text}
                      </p>
                    )}
                  </form>
                </div>

                {/* Total Box */}
                <div className="rounded-xl bg-slate-50 border border-slate-200/80 p-4">
                  <div className="flex items-baseline justify-between">
                    <div>
                      <span className="text-sm font-bold text-slate-900 block">Tổng cộng</span>
                      <span className="text-[11px] text-slate-500">Đã bao gồm thuế GTGT (VAT)</span>
                    </div>
                    <span className="text-xl sm:text-2xl font-extrabold text-[var(--cobalt)] tracking-tight">
                      {formatPrice(finalTotal)}
                    </span>
                  </div>
                </div>

                {/* CTA */}
                <div className="flex flex-col gap-2.5">
                  <Link
                    to="/thanh-toan"
                    className={cn(
                      buttonVariants({ variant: "cobalt", size: "lg" }),
                      "w-full h-12 shadow-sm font-bold flex items-center justify-center gap-2"
                    )}
                  >
                    <span>Tiếp tục đặt hàng</span>
                    <ArrowRight size={18} />
                  </Link>
                  <p className="text-xs text-center text-slate-500">
                    Kiểm tra thông tin giao hàng ở bước tiếp theo.
                  </p>
                </div>

                {/* Secure Trust Marks */}
                <div className="flex items-center justify-center gap-3 pt-2 border-t border-slate-100 text-slate-400 text-xs">
                  <div className="flex items-center gap-1">
                    <Lock size={13} className="text-slate-500" />
                    <span className="text-[11px]">Bảo mật SSL 256-bit</span>
                  </div>
                  <span>•</span>
                  <div className="flex items-center gap-1">
                    <CreditCard size={13} className="text-slate-500" />
                    <span className="text-[11px]">COD / Chuyển khoản</span>
                  </div>
                </div>
              </aside>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
