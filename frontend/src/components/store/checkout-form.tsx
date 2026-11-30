import { useRef, useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { Link, useNavigate } from "react-router-dom";
import { useCart } from "@/components/store/cart-context";
import { CartReview } from "@/components/store/cart-review";
import { PurchaseProgress } from "@/components/store/purchase-progress";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/components/store/auth-provider";
import { api, send, ApiError, type Quote, type OrderView } from "@/services/order-api";

const schema = z.object({
  recipientName: z.string().trim().min(2, "Nhập họ tên.").max(160),
  recipientEmail: z.email("Email chưa hợp lệ.").max(254),
  recipientPhone: z.string().regex(/^(0|\+84)[0-9]{9}$/, "Số điện thoại chưa hợp lệ."),
  shippingAddress: z.string().trim().min(6, "Nhập địa chỉ đầy đủ.").max(500),
  customerNote: z.string().max(1000),
  paymentMethod: z.enum(["COD", "BANK_QR"])
});
type Values = z.infer<typeof schema>;
type Attempt = { body: string; key: string; userId: string };
const attemptKey = "soleva:checkout-attempt";
function restoreAttempt(userId: string | undefined): Attempt | null {
  try {
    const value = JSON.parse(sessionStorage.getItem(attemptKey) ?? "null") as Attempt | null;
    if (!value || value.userId !== userId || !/^[A-Za-z0-9_-]{8,100}$/.test(value.key)) return null;
    const body = JSON.parse(value.body);
    schema.parse(body);
    return typeof body.quoteToken === "string" && Number.isInteger(body.cartVersion) ? value : null;
  } catch { return null; }
}

export function CheckoutForm() {
  const { clear, version: cartVersion, count: cartCount } = useCart();
  const { user } = useAuth();
  const methods = useQuery({ queryKey: ["payment-methods"], queryFn: () => api<{ cod: boolean; bankQr: boolean }>("/payments/methods") });
  const navigate = useNavigate();
  const [quote, setQuote] = useState<Quote>();
  const [restored] = useState(() => restoreAttempt(user?.id));
  const attempt = useRef<Attempt | null>(restored);
  const [attempted, setAttempted] = useState(!!restored);
  const { register, handleSubmit, formState: { errors } } = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: restored ? JSON.parse(restored.body) as Values : { recipientName: user?.fullName ?? "", recipientEmail: user?.email ?? "", recipientPhone: user?.phone ?? "", shippingAddress: user?.address ?? "", customerNote: "", paymentMethod: "COD" }
  });
  const submit = useMutation({
    mutationFn: async (values: Values) => {
      if (attempt.current) return send<OrderView>("/orders", JSON.parse(attempt.current.body), "POST", { "Idempotency-Key": attempt.current.key });
      if (!quote) throw new Error("Hãy lấy báo giá trước khi đặt hàng.");
      if (!attempt.current && quote.cartVersion !== cartVersion) throw new Error("Giỏ hàng đã thay đổi. Hãy lấy báo giá mới.");
      if (Date.parse(quote.expiresAt) <= Date.now()) throw new Error("Báo giá đã hết hạn. Hãy xác nhận lại báo giá.");
      const body = { ...values, quoteToken: quote.token, cartVersion: quote.cartVersion };
      const serialized = JSON.stringify(body);
      attempt.current = { body: serialized, key: crypto.randomUUID(), userId: user!.id };
      try { sessionStorage.setItem(attemptKey, JSON.stringify(attempt.current)); } catch { /* Retry remains available while this page stays open. */ }
      setAttempted(true);
      return send<OrderView>("/orders", body, "POST", { "Idempotency-Key": attempt.current.key });
    },
    onSuccess: view => {
      sessionStorage.removeItem(attemptKey);
      clear();
      navigate("/dat-hang-thanh-cong?orderId=" + encodeURIComponent(view.order.id), { replace: true });
    },
    onError: error => {
      if (error instanceof ApiError && [400, 403, 404, 409, 422].includes(error.status)) {
        setQuote(undefined); attempt.current = null; setAttempted(false); sessionStorage.removeItem(attemptKey);
      }
    }
  });
  return <div className="checkout-container">
    <header className="purchase-page-header"><div><h1>Thanh toán</h1><p>Hoàn tất thông tin để đặt hàng.</p></div><PurchaseProgress current={1} /></header>
    <p>Kiểm tra thông tin nhận hàng và tổng tiền trước khi đặt. <Link to="/tai-khoan/don-hang">Xem đơn đã đặt</Link></p>
    {restored && <p role="status">Có yêu cầu đặt hàng chưa nhận được kết quả. Bạn có thể gửi lại cùng yêu cầu để kiểm tra, hoặc xem danh sách đơn hàng.</p>}
    <CartReview onQuote={setQuote} locked={submit.isPending || attempted} />
    <form id="checkout-address" onSubmit={handleSubmit(values => submit.mutate(values))} className="checkout-address-form scroll-mt-28">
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
          <option value="COD">Thanh toán khi nhận hàng</option>{methods.data?.bankQr && <option value="BANK_QR">Chuyển khoản QR</option>}
        </select></label>
      </fieldset>
      {methods.error && <p role="alert">Không tải được các phương thức thanh toán: {methods.error.message}</p>}
      {cartCount > 0 && !attempted && (!quote || quote.cartVersion !== cartVersion) && <p role="status" className="text-sm">Bấm “Xác nhận báo giá hiện tại” trong phần tóm tắt đơn hàng để mở nút đặt hàng.</p>}
      <div className="flex flex-wrap gap-3">
        <Button type="submit" variant="cobalt" disabled={submit.isPending || !attempted && (!quote || quote.cartVersion !== cartVersion)}>
          {submit.isPending ? "Đang đặt hàng…" : attempted ? "Gửi lại cùng yêu cầu đặt hàng" : "Xác nhận đặt hàng"}
        </Button>
        {attempted && !submit.isPending && (
          <Button type="button" variant="outline" onClick={() => {
            attempt.current = null;
            setAttempted(false);
            setQuote(undefined);
            sessionStorage.removeItem(attemptKey);
          }}>
            Hủy yêu cầu đang chờ &amp; sửa thông tin
          </Button>
        )}
      </div>
    </form>
    {submit.error && <p role="alert" className="my-4">{submit.error.message}</p>}
    <p className="mt-5"><Link to="/tai-khoan/don-hang">Theo dõi đơn hàng</Link> · <Link to="/gio-hang">Về giỏ hàng</Link></p>
  </div>;
}
