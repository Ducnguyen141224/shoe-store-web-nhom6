import { useQuery } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { OrderDetail } from "@/components/store/order-detail";
import { PurchaseProgress } from "@/components/store/purchase-progress";
import { Check } from "lucide-react";
import { api, type OrderView } from "@/services/order-api";

export default function OrderSuccessPage() {
  const [params] = useSearchParams();
  const id = params.get("orderId");
  const query = useQuery({ queryKey: ["orders", "detail", id],
    queryFn: () => api<OrderView>("/me/orders/" + encodeURIComponent(id!)), enabled: !!id, retry: false });
  return <div className="shell purchase-page order-success">
    <PurchaseProgress current={2} />
    {!id && <p role="alert">Thiếu mã định danh đơn. <Link to="/tai-khoan/don-hang">Xem đơn của tôi</Link></p>}
    {query.isPending && id && <p role="status">Đang tải đơn hàng…</p>}
    {query.error && <p role="alert">{query.error.message} <Link to="/dang-nhap">Đăng nhập</Link></p>}
    {query.data && <><div className="success-heading"><span className="success-icon"><Check size={30} aria-hidden="true" /></span>
      <div><h1>Đã đặt hàng thành công</h1><p className="break-all">{query.data.order.orderCode}</p>
      <p>Thông tin đơn đã được lưu. Email xác nhận đang chờ hệ thống gửi.</p></div></div><OrderDetail view={query.data} standalone /></>}
    <Link to="/tai-khoan/don-hang">Theo dõi đơn hàng</Link>
  </div>;
}
