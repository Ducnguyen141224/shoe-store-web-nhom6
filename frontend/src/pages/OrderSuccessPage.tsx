import { useQuery } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { OrderDetail } from "@/components/store/order-detail";
import { PurchaseProgress } from "@/components/store/purchase-progress";
import { Check, Clock3, XCircle } from "lucide-react";
import { api, type OrderView } from "@/services/order-api";

export default function OrderSuccessPage() {
  const [params] = useSearchParams();
  const id = params.get("orderId");
  const query = useQuery({ queryKey: ["orders", "detail", id],
    queryFn: () => api<OrderView>("/me/orders/" + encodeURIComponent(id!)), enabled: !!id, retry: false,
    refetchInterval: q => {
      const st = q.state.data?.order.status;
      return st && st !== "COMPLETED" && st !== "CANCELLED" ? 3000 : false;
    },
    refetchIntervalInBackground: true });
  const order = query.data?.order;
  const payment = query.data?.payment;
  const latestNote = query.data?.history.at(-1)?.reason;
  const waitingQrPayment = order?.paymentMethod === "BANK_QR" && payment?.status === "UNPAID" && order?.status === "PENDING_CONFIRMATION";
  const heading = order?.status === "CANCELLED" ? "Đơn hàng đã hủy"
    : order?.status === "COMPLETED" ? "Đơn hàng đã hoàn thành"
    : order?.status === "SHIPPING" ? "Đơn hàng đang được giao"
    : order?.status === "CONFIRMED" ? "Đơn hàng đã được xác nhận"
    : waitingQrPayment
      ? (payment?.claim_status === "REPORTED" ? "Đang chờ cửa hàng kiểm tra chuyển khoản" : "Vui lòng quét mã QR để hoàn tất thanh toán")
      : "Đã đặt hàng thành công";
  return <div className="shell purchase-page order-success">
    <PurchaseProgress current={2} />
    {!id && <p role="alert">Thiếu mã định danh đơn. <Link to="/tai-khoan/don-hang">Xem đơn của tôi</Link></p>}
    {query.isPending && id && <p role="status">Đang tải đơn hàng…</p>}
    {query.error && <p role="alert">{query.error.message} <Link to="/dang-nhap">Đăng nhập</Link></p>}
    {query.data && <><div className="success-heading"><span className="success-icon" style={order?.status === "CANCELLED"
      ? { background: "color-mix(in srgb, var(--danger) 12%, var(--lab-white))", color: "var(--danger)" }
      : waitingQrPayment
        ? { background: "color-mix(in srgb, var(--warning) 15%, var(--lab-white))", color: "var(--warning)" }
        : undefined}>
      {order?.status === "CANCELLED" ? <XCircle size={30} aria-hidden="true" /> : waitingQrPayment ? <Clock3 size={30} aria-hidden="true" /> : <Check size={30} aria-hidden="true" />}</span>
      <div><h1>{heading}</h1><p className="break-all">{query.data.order.orderCode}</p>
      <p>{order?.status === "CANCELLED"
        ? (latestNote || "Đơn hàng đã hủy. Xem chi tiết thanh toán và hoàn tiền bên dưới.")
        : waitingQrPayment
          ? "Đơn hàng đã được tạo và giữ tồn kho cho bạn. Quét mã VietQR ngay bên dưới để hệ thống tự động xác nhận đơn."
          : "Thông tin đơn đã được lưu và cập nhật theo tiến trình xử lý."}</p></div></div><OrderDetail view={query.data} standalone /></>}
    <Link to="/tai-khoan/don-hang">Theo dõi đơn hàng</Link>
  </div>;
}
