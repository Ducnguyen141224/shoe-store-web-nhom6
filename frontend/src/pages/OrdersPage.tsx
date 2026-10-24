import { AccountNav } from "@/components/store/account-nav";
import { OrderWorkspace } from "@/components/store/order-workspace";
export default function OrdersPage() {
  return <div className="shell account-page"><AccountNav /><OrderWorkspace /></div>;
}
