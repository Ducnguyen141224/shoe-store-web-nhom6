import { useRef, useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router-dom";
import { useCart, useCartPreview } from "@/components/store/cart-context";
import { CartReview } from "@/components/store/cart-review";
import { PurchaseProgress } from "@/components/store/purchase-progress";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/components/store/auth-provider";
import { api, send, ApiError, type OrderView } from "@/services/order-api";
import { cartApi, cartSelectionQuery } from "@/services/cart";

const schema = z.object({
  recipientName: z.string().trim().min(2, "Nhập họ tên.").max(160),
  recipientEmail: z.string().trim().max(254).pipe(z.email("Email chưa hợp lệ.")),
  recipientPhone: z.string().trim().regex(/^(0|\+84)[0-9]{9}$/, "Số điện thoại chưa hợp lệ."),
  shippingAddress: z.string().trim().min(6, "Nhập địa chỉ đầy đủ.").max(500),
  customerNote: z.string().max(1000),
  paymentMethod: z.enum(["COD", "BANK_QR"])
});
type Values = z.infer<typeof schema>;
type Attempt = { body: string; key: string; userId: string; selectionKey?: string };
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
  const cart = useCart();
  const { user } = useAuth();
  const methods = useQuery({ queryKey: ["payment-methods"], queryFn: () => api<{ cod: boolean; bankQr: boolean }>("/payments/methods") });
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const requestedCart = params.get("cartId");
  const requestedIds = params.get("variantIds")?.split(",") ?? [];
  const selectionKey = requestedCart
    ? cartSelectionQuery({ cartId: requestedCart, variantIds: [...requestedIds].sort() }) : "";
  const selection = cart.cartId && requestedCart === cart.cartId && requestedIds.length > 0
    && requestedIds.every(id => cart.items.some(line => line.variantId === id))
    ? { cartId: cart.cartId, variantIds: requestedIds } : null;
  const preview = useCartPreview(selection);
  const summary = preview.data;
  const ready = !!summary?.checkoutAllowed && summary.version === cart.version
    && !preview.isFetching && !preview.error && !cart.loading && !cart.pending && !cart.error;
  const [restored] = useState(() => restoreAttempt(user?.id));
  const attempt = useRef<Attempt | null>(restored);
  const [pendingSelection, setPendingSelection] = useState(() => restored ? restored.selectionKey ?? null : undefined);
  const attempted = pendingSelection !== undefined;
  const pendingDifferentSelection = attempted && pendingSelection !== selectionKey;
  const { register, handleSubmit, formState: { errors, isValid } } = useForm<Values>({
    resolver: zodResolver(schema),
    mode: "onChange",
    defaultValues: restored ? JSON.parse(restored.body) as Values : { recipientName: user?.fullName ?? "", recipientEmail: user?.email ?? "", recipientPhone: user?.phone ?? "", shippingAddress: user?.address ?? "", customerNote: "", paymentMethod: "COD" }
  });
  const submit = useMutation({
    mutationFn: async (values: Values) => {
      if (attempt.current) return send<OrderView>("/orders", JSON.parse(attempt.current.body), "POST", { "Idempotency-Key": attempt.current.key });
      if (!ready || !summary || !selection) throw new Error("Vui lòng kiểm tra lại sản phẩm đã chọn trước khi đặt.");
      const quote = await cartApi.quote(selection);
      const shownLines = new Map(summary.lines.map(line => [line.variantId, line]));
      const linesChanged = quote.lines.length !== shownLines.size || quote.lines.some(line => {
        const shown = shownLines.get(line.variantId);
        return !shown || shown.quantity !== line.quantity || shown.unitPrice !== line.unitPrice;
      });
      if (quote.cartVersion !== summary.version || linesChanged || quote.subtotal !== summary.subtotal
          || quote.discountAmount !== summary.discountAmount || quote.shippingFee !== summary.shippingFee
          || quote.totalAmount !== summary.totalAmount) {
        throw new Error("Giỏ hàng hoặc giá đã được cập nhật. Vui lòng kiểm tra lại tổng tiền rồi đặt hàng.");
      }
      const body = { ...values, quoteToken: quote.token, cartVersion: quote.cartVersion };
      const serialized = JSON.stringify(body);
      attempt.current = { body: serialized, key: crypto.randomUUID(), userId: user!.id, selectionKey };
      try { sessionStorage.setItem(attemptKey, JSON.stringify(attempt.current)); } catch { /* Retry remains available while this page stays open. */ }
      setPendingSelection(selectionKey);
      return send<OrderView>("/orders", body, "POST", { "Idempotency-Key": attempt.current.key });
    },
    onSuccess: view => {
      sessionStorage.removeItem(attemptKey);
      cart.clear();
      navigate("/dat-hang-thanh-cong?orderId=" + encodeURIComponent(view.order.id), { replace: true });
    },
    onError: error => {
      if (error instanceof ApiError && [400, 403, 404, 409, 422].includes(error.status)) {
        attempt.current = null; setPendingSelection(undefined); sessionStorage.removeItem(attemptKey);
      }
      cart.retry();
      if (selection) void preview.refetch();
    }
  });
  if (!attempted && !cart.loading && !cart.error && !selection) {
    return <Navigate to="/gio-hang" replace state={{ checkoutNotice: requestedCart
      ? "Giỏ hàng đã thay đổi. Vui lòng chọn lại sản phẩm muốn thanh toán."
      : "Vui lòng chọn sản phẩm muốn thanh toán trong giỏ hàng." }} />;
  }
  return <div className="checkout-container">
    <header className="purchase-page-header"><div><h1>Thanh toán</h1><p>Hoàn tất thông tin để đặt hàng.</p></div><PurchaseProgress current={1} /></header>
    <p>Kiểm tra thông tin nhận hàng và tổng tiền trước khi đặt. <Link to="/tai-khoan/don-hang">Xem đơn đã đặt</Link></p>
    {restored && attempted && <p role="status">{pendingDifferentSelection
      ? "Có yêu cầu đặt hàng đang chờ từ lượt chọn trước. Kiểm tra đơn đã đặt hoặc hủy yêu cầu đang chờ trước khi thanh toán lượt chọn này."
      : "Có yêu cầu đặt hàng chưa nhận được kết quả. Bạn có thể gửi lại cùng yêu cầu để kiểm tra, hoặc xem danh sách đơn hàng."}</p>}
    {!pendingDifferentSelection && (selection || cart.loading || cart.error) && <CartReview selection={selection} preview={preview} locked={submit.isPending || attempted} />}
    <form onSubmit={handleSubmit(values => submit.mutate(values))} className="checkout-address-form">
      <p>Các mục có dấu * là bắt buộc. Ghi chú có thể để trống.</p>
      <fieldset disabled={submit.isPending || attempted} className="grid gap-4 md:grid-cols-2">
        <legend className="font-bold mb-3">Thông tin nhận hàng</legend>
        {([
          ["recipientName", "Họ và tên", "text"], ["recipientEmail", "Email", "email"],
          ["recipientPhone", "Điện thoại", "tel"], ["shippingAddress", "Địa chỉ đầy đủ", "text"]
        ] as const).map(([name, label, type]) => <label key={name} className="field"><span>{label} <span aria-hidden="true">*</span></span>
          <input type={type} {...register(name)} required maxLength={name === "shippingAddress" ? 500 : name === "recipientEmail" ? 254 : name === "recipientPhone" ? 12 : 160} aria-invalid={!!errors[name]} />
          {errors[name] && <span role="alert">{errors[name]?.message}</span>}
        </label>)}
        <label className="field">Ghi chú (không bắt buộc)<textarea {...register("customerNote")} maxLength={1000} /></label>
        <label className="field"><span>Phương thức thanh toán <span aria-hidden="true">*</span></span><select {...register("paymentMethod")} required>
          <option value="COD">Thanh toán khi nhận hàng</option>{methods.data?.bankQr && <option value="BANK_QR">Chuyển khoản QR</option>}
        </select></label>
      </fieldset>
      {methods.error && <p role="alert">Không tải được các phương thức thanh toán: {methods.error.message}</p>}
      <div className="flex flex-wrap gap-3">
        <Button type="submit" variant="cobalt" disabled={submit.isPending || !attempted && (!isValid || !ready)}>
          {submit.isPending ? "Đang đặt hàng…" : attempted ? "Gửi lại cùng yêu cầu đặt hàng" : "Xác nhận đặt hàng"}
        </Button>
        {attempted && !submit.isPending && (
          <Button type="button" variant="outline" onClick={() => {
            attempt.current = null;
            setPendingSelection(undefined);
            sessionStorage.removeItem(attemptKey);
          }}>
            Hủy yêu cầu đang chờ &amp; sửa thông tin
          </Button>
        )}
      </div>
      {!isValid && !attempted && <p role="status">Vui lòng nhập đầy đủ và đúng thông tin nhận hàng để đặt hàng.</p>}
    </form>
    {submit.error && <p role="alert" className="my-4">{submit.error instanceof ApiError && submit.error.code === "QUOTE_CHANGED"
      ? "Giá hoặc giỏ hàng vừa thay đổi. Vui lòng kiểm tra lại tổng tiền rồi đặt hàng."
      : submit.error.message}</p>}
    <p className="mt-5"><Link to="/tai-khoan/don-hang">Theo dõi đơn hàng</Link> · <Link to="/gio-hang">Về giỏ hàng</Link></p>
  </div>;
}
