import { useSearchParams } from "react-router-dom";
import { BadgePercent, TicketPercent } from "lucide-react";
import { PromotionCampaigns } from "@/components/admin/promotion-campaigns";
import { CouponCodes } from "@/components/admin/coupon-codes";
import "@/components/admin/promotion-campaigns.css";

export default function CouponsAdminPage() {
  const [params, setParams] = useSearchParams();
  const codes = params.get("loai") === "ma-giam-gia";
  return <div className="admin-management-page admin-coupons-page">
    <nav className="promotion-tabs" aria-label="Loại khuyến mãi">
      <button type="button" aria-pressed={!codes} onClick={() => setParams({})}><BadgePercent size={23} aria-hidden="true" /><span><strong>Giảm giá sản phẩm</strong><small>Giá tự giảm, khách không cần nhập mã</small></span></button>
      <button type="button" aria-pressed={codes} onClick={() => setParams({ loai: "ma-giam-gia" })}><TicketPercent size={23} aria-hidden="true" /><span><strong>Mã giảm giá</strong><small>Khách nhập mã để giảm tiền đơn hàng</small></span></button>
    </nav>
    {codes ? <CouponCodes /> : <PromotionCampaigns />}
  </div>;
}
