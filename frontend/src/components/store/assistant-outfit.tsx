import { Link } from "react-router-dom";
import type { AssistantOutfit } from "@/services/assistant";
import { formatPrice } from "@/lib/format";

const focus = "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-black focus-visible:ring-offset-2";

export function AssistantOutfitCard({ outfit, onProductClick }: { outfit: AssistantOutfit; onProductClick: (id: number) => void }) {
  return <section aria-label="Gợi ý giày phối outfit" className="mt-2 w-full min-w-0 rounded-xl border border-black/20 p-3 text-xs leading-relaxed">
    <p className="font-semibold">Phối giày cùng outfit</p>
    {outfit.profile.description && <p className="mt-1 text-black/70">{outfit.profile.description}</p>}
    {outfit.profile.style && <p className="mt-1 text-black/65">Phong cách: {outfit.profile.style}</p>}
    {outfit.suggestions.length > 0 && <ul className="mt-3 space-y-3">{outfit.suggestions.map(item => <li key={item.product.id} className="rounded-lg border border-black/15 p-3">
      <Link to={`/san-pham/${encodeURIComponent(item.product.slug)}`} onClick={() => onProductClick(item.product.id)}
        className={`inline-flex min-h-9 items-center font-semibold underline underline-offset-2 ${focus}`}>{item.product.name}</Link>
      <p>{formatPrice(Number(item.product.price))} · {item.color} · Size {item.size}</p>
      <p className="mt-2">{item.reason}</p>
      <details className="mt-1"><summary className={`min-h-9 cursor-pointer underline underline-offset-2 ${focus}`}>Thông tin từ catalog</summary>
        <p>Chất liệu: {item.product.material || "Chưa có thông tin"}</p>
        <ul className="mt-1 list-disc space-y-1 pl-4">{item.evidence.map((fact, i) => <li key={i}>{fact}</li>)}</ul>
      </details>
    </li>)}</ul>}
    {outfit.questions.length > 0 && <ul className="mt-3 list-disc space-y-1 pl-4">{outfit.questions.map(q => <li key={q}>{q}</li>)}</ul>}
    {outfit.notices.length > 0 && <ul className="mt-3 space-y-1">{outfit.notices.map(n => <li key={n}>{n}</li>)}</ul>}
    {outfit.suggestions.length > 0 && <p className="mt-2 text-[11px] text-black/60">Gợi ý phối đồ để bạn tham khảo. Giá và tồn kho được kiểm tra tại thời điểm tư vấn.</p>}
  </section>;
}
