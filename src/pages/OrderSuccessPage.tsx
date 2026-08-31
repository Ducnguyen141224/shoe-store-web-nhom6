import { CheckCircle2 } from "lucide-react";
import { Link } from "react-router-dom";
import { buttonVariants } from "@/components/ui/button";

export default function SuccessPage() {
  return <div className="shell order-success"><CheckCircle2 size={58} strokeWidth={1.5} aria-hidden="true" /><p className="technical-label">Mã đơn SLV-260831</p><h1>Đặt hàng thành công!</h1><p>Đơn hàng đã được ghi nhận. Chúng tôi sẽ gửi email xác nhận và cập nhật trạng thái giao hàng cho bạn.</p><div><Link to="/tai-khoan/don-hang" className={buttonVariants({ variant: "cobalt", size: "lg" })}>Xem đơn hàng</Link><Link to="/san-pham" className={buttonVariants({ variant: "outline", size: "lg" })}>Tiếp tục mua sắm</Link></div></div>;
}
