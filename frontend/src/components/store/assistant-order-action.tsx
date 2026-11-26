import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useAuth } from "@/components/store/auth-provider";
import { ApiError } from "@/services/http";
import { confirmAssistantOrder, loadAssistantOrderDraft, prepareAssistantOrder,
  type AssistantOrderDraft, type AssistantOrderSelection } from "@/services/assistant";
import { formatPrice } from "@/lib/format";

const schema = z.object({
  recipientName: z.string().trim().min(2, "Nhập họ tên.").max(160),
  recipientEmail: z.email("Email chưa hợp lệ.").max(254),
  recipientPhone: z.string().regex(/^(0|\+84)[0-9]{9}$/, "Điện thoại chưa hợp lệ."),
  shippingAddress: z.string().trim().min(6, "Nhập địa chỉ đầy đủ.").max(500),
  customerNote: z.string().max(1000), couponCode: z.string().trim().max(50),
});
type Values = z.infer<typeof schema>;
const buttonClass = "mt-2 min-h-10 w-full rounded-lg bg-black px-3 py-2 text-white disabled:opacity-50 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2";

export function AssistantOrderAction({ selection, disabled, onRevision, onBusyChange, onNavigate }: {
  selection: AssistantOrderSelection; disabled: boolean;
  onRevision: (revision: number) => void; onBusyChange: (busy: boolean) => void; onNavigate?: () => void;
}) {
  const { user } = useAuth();
  const [view, setView] = useState<AssistantOrderDraft | null>(null);
  const [loading, setLoading] = useState(true);
  const [pending, setPending] = useState(false);
  const [attempted, setAttempted] = useState(false);
  const [error, setError] = useState("");
  const busy = useRef(false);
  const { register, handleSubmit, reset, formState: { errors } } = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { recipientName: user?.fullName ?? "", recipientEmail: user?.email ?? "",
      recipientPhone: user?.phone ?? "", shippingAddress: user?.address ?? "", customerNote: "", couponCode: "" },
  });
  const [loadVersion, setLoadVersion] = useState(0);
  const [loadFailed, setLoadFailed] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    loadAssistantOrderDraft(controller.signal).then(result => {
      if (controller.signal.aborted) return;
      if (result?.selectionId === selection.id) {
        setView(result); reset(result.delivery);
      }
      setLoading(false); setLoadFailed(false);
    }).catch(cause => {
      if (controller.signal.aborted) return;
      setLoading(false); setLoadFailed(true);
      setError(cause instanceof Error ? cause.message : "Chưa tải được đơn nháp.");
    });
    return () => controller.abort();
  }, [selection.id, reset, loadVersion]);

  async function run(action: () => Promise<AssistantOrderDraft>, confirming: boolean) {
    if (busy.current || disabled) return;
    busy.current = true; setPending(true); onBusyChange(true); setError("");
    if (confirming) setAttempted(true);
    try {
      const result = await action();
      setView(result); onRevision(result.revision);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Yêu cầu chưa hoàn tất.");
      // Definitive rejections permit a new quote. Network/server failures retry the SAME draft.
      if (cause instanceof ApiError && [400, 404, 409].includes(cause.status)) {
        setAttempted(false);
        if (["QUOTE_CHANGED", "INSUFFICIENT_STOCK", "VARIANT_UNAVAILABLE", "COUPON_UNAVAILABLE", "COUPON_LIMIT"].includes(cause.code)) setView(null);
      }
    } finally { busy.current = false; setPending(false); onBusyChange(false); }
  }

  const product = view?.product ?? selection.product;
  return <section aria-label="Đặt hàng trong chat" className="mt-2 w-full rounded-xl border border-black/20 p-3 text-xs">
    <p className="font-semibold">{view?.status === "CONFIRMED" ? "Đã tạo đơn hàng" : "Chuẩn bị đơn hàng"}</p>
    <p className="mt-1">{product.name}</p>
    <p className="mt-1">{product.color} · Size {product.size} · {product.quantity} đôi</p>
    {loading ? <p role="status" className="mt-2">Đang kiểm tra đơn nháp…</p> : loadFailed ?
      <button type="button" className={buttonClass} onClick={() => { setLoading(true); setError(""); setLoadVersion(v => v + 1); }}>Tải lại đơn nháp</button> : view ? <>
      <dl className="mt-3 grid grid-cols-[1fr_auto] gap-1">
        <dt>Tiền hàng</dt><dd>{formatPrice(Number(view.subtotal))}</dd>
        <dt>Giảm giá</dt><dd>−{formatPrice(Number(view.discountAmount))}</dd>
        <dt>Phí giao hàng</dt><dd>{formatPrice(Number(view.shippingFee))}</dd>
        <dt className="font-semibold">Tổng thanh toán</dt><dd className="font-semibold">{formatPrice(Number(view.totalAmount))}</dd>
      </dl>
      <p className="mt-2">{view.delivery.recipientName} · {view.delivery.recipientPhone}</p>
      <p className="mt-1">{view.delivery.shippingAddress}</p>
      <p className="mt-2">Thanh toán khi nhận hàng (COD). Đơn này chỉ gồm sản phẩm trên, không thay đổi giỏ hàng.</p>
      {view.status === "CONFIRMED" ? <div role="status" className="mt-2">
        <p className="font-semibold">Mã đơn: {view.orderCode}</p><p className="mt-1">Xem trạng thái thanh toán và giao hàng trong chi tiết đơn.</p>
        <Link className="mt-2 inline-flex min-h-10 items-center underline underline-offset-2" to={`/dat-hang-thanh-cong?orderId=${encodeURIComponent(view.orderId!)}`} onClick={onNavigate}>Xem và theo dõi đơn →</Link>
      </div> : <>
        <p className="mt-2 text-black/60">Báo giá đến {new Date(view.expiresAt).toLocaleTimeString("vi-VN")}; giá và tồn được kiểm tra lại khi xác nhận.</p>
        {attempted && <p role="status" className="mt-2">Nếu chưa nhận kết quả, gửi lại cùng xác nhận để kiểm tra. Hệ thống không tạo thêm đơn cho cùng bản nháp.</p>}
        <button type="button" disabled={disabled || pending} className={buttonClass}
          onClick={() => view.status === "EXPIRED" && !attempted ? setView(null) : void run(() => confirmAssistantOrder(view.id), true)}>
          {pending ? "Đang xử lý…" : attempted ? "Kiểm tra lại cùng đơn" : view.status === "EXPIRED" ? "Lấy báo giá mới" : "Xác nhận đặt hàng"}
        </button>
        {!attempted && <button type="button" disabled={disabled || pending} className="mt-2 min-h-9 w-full underline underline-offset-2 disabled:opacity-50" onClick={() => setView(null)}>Sửa thông tin / lấy lại báo giá</button>}
      </>}
    </> : <form className="mt-3 space-y-2" onSubmit={event => { void handleSubmit(values => run(() => prepareAssistantOrder({ ...values, selectionId: selection.id }), false))(event); }}>
      <p>Điền thông tin nhận hàng ở đây; thông tin này không được gửi sang model AI.</p>
      <fieldset disabled={disabled || pending} className="space-y-2">
        <legend className="sr-only">Thông tin nhận hàng</legend>
        {([ ["recipientName", "Họ tên", "text", "name"], ["recipientEmail", "Email", "email", "email"],
          ["recipientPhone", "Điện thoại", "tel", "tel"], ["shippingAddress", "Địa chỉ nhận hàng", "text", "street-address"] ] as const).map(([name, label, type, autoComplete]) =>
          <label key={name} className="block">{label}<input {...register(name)} type={type} autoComplete={autoComplete}
            aria-invalid={!!errors[name]} aria-describedby={errors[name] ? `${selection.id}-${name}-error` : undefined}
            className="mt-1 min-h-10 w-full rounded-lg border border-black/25 bg-white px-2 text-base focus-visible:outline-2 focus-visible:outline-offset-2" />
            {errors[name] && <span id={`${selection.id}-${name}-error`} role="alert" className="mt-1 block text-red-700">{errors[name]?.message}</span>}
          </label>)}
        <label className="block">Mã giảm giá (nếu có)<input {...register("couponCode")} maxLength={50} className="mt-1 min-h-10 w-full rounded-lg border border-black/25 bg-white px-2 text-base" /></label>
        <label className="block">Ghi chú<textarea {...register("customerNote")} maxLength={1000} className="mt-1 min-h-16 w-full rounded-lg border border-black/25 bg-white px-2 py-1 text-base" /></label>
        <p>Thanh toán khi nhận hàng (COD). Xem báo giá trước, chưa tạo đơn ở bước này.</p>
        <button type="submit" className={buttonClass}>{pending ? "Đang lấy báo giá…" : "Xem báo giá đơn hàng"}</button>
      </fieldset>
    </form>}
    {error && <p role="alert" className="mt-2 text-red-700">{error}</p>}
  </section>;
}
