import { useRef, useState } from "react";
import { Link } from "react-router-dom";
import { useCart } from "@/components/store/cart-context";
import { useAuth } from "@/components/store/auth-provider";
import { trackInteraction } from "@/services/interactions";
import type { AssistantChatResponse } from "@/services/assistant";
import { formatPrice } from "@/lib/format";

export function AssistantCartAction({ proposal, replying = false, onNavigate }: { proposal: NonNullable<AssistantChatResponse["cartProposal"]>; replying?: boolean; onNavigate?: () => void }) {
  const cart = useCart();
  const { user } = useAuth();
  const [state, setState] = useState<"ready" | "pending" | "done">("ready");
  const [error, setError] = useState("");
  const busy = useRef(false);
  async function confirm() {
    if (busy.current || replying || state === "done") return;
    if (!user) { setError("Vui lòng đăng nhập lại."); return; }
    busy.current = true; setState("pending"); setError("");
    try {
      await cart.addVariant(proposal.variantId, proposal.quantity);
      trackInteraction("CART_ADD", proposal.productId, user.id);
      setState("done");
    } catch (cause) {
      setState("ready");
      setError(cause instanceof Error ? cause.message : "Chưa thêm được sản phẩm. Hãy kiểm tra giỏ trước khi thử lại.");
    } finally { busy.current = false; }
  }
  return <div className="mt-2 w-full rounded-xl border border-black/20 p-3 text-xs">
    <p className="font-semibold">{state === "done" ? "Đã thêm vào giỏ" : "Kiểm tra sản phẩm trước khi thêm"}</p>
    <p className="mt-1">{proposal.name}</p>
    <p className="mt-1">{proposal.color} · Size {proposal.size} · {proposal.quantity} đôi</p>
    <p className="mt-1">{formatPrice(Number(proposal.unitPrice))}/đôi · Giá và tồn được kiểm tra lại khi thêm.</p>
    {error && <p role="alert" className="mt-2 text-red-700">{error}</p>}
    {state !== "done" ? <button type="button" onClick={() => void confirm()} disabled={replying || state === "pending" || cart.pending || cart.loading}
      className="mt-2 min-h-10 w-full rounded-lg bg-black px-3 py-2 text-white disabled:opacity-50 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2">
      {state === "pending" ? "Đang thêm…" : "Xác nhận thêm vào giỏ"}</button>
      : <div role="status" className="mt-2 flex flex-wrap gap-3">
        <Link className="min-h-9 underline underline-offset-2" to="/gio-hang" onClick={onNavigate}>Xem giỏ hàng</Link>
        <Link className="min-h-9 underline underline-offset-2" to="/thanh-toan" onClick={onNavigate}>Kiểm tra và thanh toán</Link>
      </div>}
  </div>;
}
