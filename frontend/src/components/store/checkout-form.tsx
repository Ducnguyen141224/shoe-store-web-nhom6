import { useRef, useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { useCart } from "@/components/store/cart-context";
import { CartReview } from "@/components/store/cart-review";
import { PurchaseProgress } from "@/components/store/purchase-progress";
import { Button } from "@/components/ui/button";
import { send, ApiError, type Quote, type OrderView } from "@/services/order-api";

const schema = z.object({
  recipientName: z.string().trim().min(2, "Nhập họ tên.").max(160),
  recipientEmail: z.email("Email chưa hợp lệ.").max(254),
  recipientPhone: z.string().regex(/^(0|\+84)[0-9]{9}$/, "Số điện thoại chưa hợp lệ."),
  shippingAddress: z.string().trim().min(6, "Nhập địa chỉ đầy đủ.").max(500),
  customerNote: z.string().max(1000),
  paymentMethod: z.enum(["COD", "BANK_QR"])
});
type Values = z.infer<typeof schema>;

export function CheckoutForm() {
  const { items, clear } = useCart();
  const [params] = useSearchParams();
  const source = params.get("source");
  const useServerCart = source === "reorder" || source === "session" || items.length === 0;
  const navigate = useNavigate();
  const [quote, setQuote] = useState<Quote>();
  const attempt = useRef<{ body: string; key: string } | null>(null);
  const [attempted, setAttempted] = useState(false);
  const { register, handleSubmit, formState: { errors } } = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { recipientName: "", recipientEmail: "", recipientPhone: "", shippingAddress: "", customerNote: "", paymentMethod: "COD" }
  });
  const submit = useMutation({
    mutationFn: async (values: Values) => {
      if (!quote) throw new Error("Hãy lấy báo giá trước khi đặt hàng.");
      const body = { ...values, quoteToken: quote.token, cartVersion: quote.cartVersion };
      const serialized = JSON.stringify(body);
      if (attempt.current && attempt.current.body !== serialized)
        throw new Error("Nội dung đã đổi sau lần gửi trước. Hãy kiểm tra danh sách đơn trước khi đặt lại.");
      attempt.current ??= { body: serialized, key: crypto.randomUUID() };
      setAttempted(true);
      return send<OrderView>("/orders", body, "POST", { "Idempotency-Key": attempt.current.key });
    },
    onSuccess: view => {
      clear();
      navigate("/dat-hang-thanh-cong?orderId=" + encodeURIComponent(view.order.id), { replace: true });
    },
    onError: error => {
      if (error instanceof ApiError && ["QUOTE_CHANGED", "STALE_CART", "INSUFFICIENT_STOCK", "COUPON_UNAVAILABLE", "COUPON_LIMIT"].includes(error.code)) {
        setQuote(undefined); attempt.current = null; setAttempted(false);
      }
    }
  });
  return <div className="checkout-container">
    <PurchaseProgress current={1} />
    <h1 className="text-3xl font-bold my-6">Thanh toán</h1>
    <p>Kiểm tra thông tin nhận hàng và tổng tiền trước khi đặt. <Link to="/tai-khoan/don-hang">Xem đơn đã đặt</Link></p>
    <CartReview useServerCart={useServerCart} onQuote={setQuote} locked={submit.isPending || attempted} />
    <form onSubmit={handleSubmit(values => submit.mutate(values))} className="grid gap-5">
      <fieldset disabled={submit.isPending || attempted} className="grid gap-4 md:grid-cols-2">
        <legend className="font-bold mb-3">Thông tin nhận hàng</legend>
        {([
          ["recipientName", "Họ và tên", "text"], ["recipientEmail", "Email", "email"],
          ["recipientPhone", "Điện thoại", "tel"], ["shippingAddress", "Địa chỉ đầy đủ", "text"]
        ] as const).map(([name, label, type]) => <label key={name} className="field">{label}
          <input type={type} {...register(name)} aria-invalid={!!errors[name]} />
          {errors[name] && <span role="alert">{errors[name]?.message}</span>}
        </label>)}
        <label className="field">Ghi chú<textarea {...register("customerNote")} maxLength={1000} /></label>
        <label className="field">Phương thức thanh toán<select {...register("paymentMethod")}>
          <option value="COD">Thanh toán khi nhận hàng</option><option value="BANK_QR">Chuyển khoản QR</option>
        </select></label>
      </fieldset>
      <Button type="submit" variant="cobalt" disabled={submit.isPending || !quote}>
        {submit.isPending ? "Đang đặt hàng…" : attempted ? "Gửi lại cùng yêu cầu đặt hàng" : "Xác nhận đặt hàng"}
      </Button>
    </form>
    {submit.error && <p role="alert" className="my-4">{submit.error.message}</p>}
    <p className="mt-5">Cần đăng nhập để đặt hàng. <Link to="/dang-nhap">Đăng nhập</Link> · <Link to="/gio-hang">Về giỏ hàng</Link></p>
  </div>;
}
