import { useRef, useState } from "react";
import { Shirt, X } from "lucide-react";
import { Link } from "react-router-dom";
import { apiResourceUrl } from "@/services/http";
import type { AssistantOutfit } from "@/services/assistant";
import type { OutfitAttachment } from "@/hooks/use-outfit-attachment";
import { formatPrice } from "@/lib/format";
import { assistantBudgetLabel } from "@/lib/assistant-budget";

const focus = "focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-black focus-visible:ring-offset-2";

export function OutfitAttachButton({ disabled, onSelect }: { disabled: boolean; onSelect: (file: File) => void }) {
  const input = useRef<HTMLInputElement>(null);
  return <>
    <input ref={input} type="file" accept="image/png,image/jpeg,image/webp" hidden disabled={disabled}
      onChange={event => { const file = event.target.files?.[0]; event.target.value = ""; if (file) onSelect(file); }} />
    <button type="button" disabled={disabled} onClick={() => input.current?.click()} aria-label="Đính kèm ảnh outfit"
      title="Đính kèm ảnh outfit để gợi ý giày phối (PNG, JPEG hoặc WebP, tối đa 8 MB)"
      className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-lg hover:bg-neutral-100 disabled:opacity-30 ${focus}`}>
      <Shirt size={18} aria-hidden="true" />
    </button>
  </>;
}

export function OutfitAttachmentPreview({ attachment, disabled, onRemove }: { attachment: OutfitAttachment; disabled: boolean; onRemove: () => void }) {
  return <div className="mb-2 flex items-center gap-3 rounded-xl border border-black/15 bg-neutral-50 p-2">
    <img src={attachment.previewUrl} alt="Ảnh outfit đang chờ gửi" className="h-20 w-16 rounded-lg bg-white object-contain" />
    <div className="min-w-0 flex-1 text-xs"><p className="truncate font-medium">{attachment.file.name}</p>
      <p className="mt-1 text-black/65">Gửi ảnh cùng ngân sách, size và dịp sử dụng để Sole gợi ý mẫu phối.</p></div>
    <button type="button" aria-label="Bỏ ảnh outfit" disabled={disabled} onClick={onRemove}
      className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-lg hover:bg-neutral-200 disabled:opacity-40 ${focus}`}><X size={17} aria-hidden="true" /></button>
  </div>;
}

export function AssistantOutfitPhoto({ imageId, previewUrl }: { imageId?: string | null; previewUrl?: string }) {
  const [failedSource, setFailedSource] = useState<string | null>(null);
  const source = imageId ? apiResourceUrl(`/assistant/outfit-images/${encodeURIComponent(imageId)}`) : previewUrl;
  const failed = Boolean(source && failedSource === source);
  if (!source) return null;
  return failed ? <div className="mt-2 text-xs text-black/60"><p>Chưa tải được ảnh outfit.</p>
    <button type="button" onClick={() => setFailedSource(null)} className={`min-h-9 underline underline-offset-2 ${focus}`}>Thử tải ảnh lại</button></div>
    : <a href={source} target="_blank" rel="noreferrer" className={`mt-2 inline-block rounded-xl ${focus}`} aria-label="Mở ảnh outfit đã gửi">
      <img src={source} crossOrigin={imageId ? "use-credentials" : undefined} alt="Outfit bạn đã gửi cho Sole"
        onError={() => setFailedSource(source)} loading="lazy" className="max-h-56 max-w-48 rounded-xl border border-black/15 object-contain" />
    </a>;
}

export function AssistantOutfitCard({ outfit, onProductClick }: { outfit: AssistantOutfit; onProductClick: (id: number) => void }) {
  return <section aria-label="Gợi ý giày, dép phối outfit" className="mt-2 w-full min-w-0 rounded-xl border border-black/20 p-3 text-xs leading-relaxed">
    <p className="font-semibold">Phối giày, dép cùng outfit</p>
    {outfit.profile.description && <p className="mt-1 text-black/70">{outfit.profile.description}</p>}
    {outfit.profile.style && <p className="mt-1 text-black/65">Phong cách bộ đồ: {outfit.profile.style}</p>}
    {outfit.stylingPreference && <p className="mt-1 text-black/65">Hướng phối bạn chọn: {{ ELEGANT: "Gọn gàng, thanh lịch", SPORTY: "Năng động, thể thao", ANY: "Không giới hạn phong cách" }[outfit.stylingPreference]}</p>}
    {assistantBudgetLabel(outfit.needs) && <p className="mt-1 text-black/65">Ngân sách: {assistantBudgetLabel(outfit.needs)}</p>}
    {outfit.suggestions.length > 0 && <ul className="mt-3 space-y-3">{outfit.suggestions.map(item => <li key={item.product.id} className="rounded-lg border border-black/15 p-3">
      <Link to={`/san-pham/${encodeURIComponent(item.product.slug)}`} onClick={() => onProductClick(item.product.id)}
        className={`inline-flex min-h-9 items-center font-semibold underline underline-offset-2 ${focus}`}>{item.product.name}</Link>
      <p>{item.product.price != null ? formatPrice(Number(item.product.price)) : "Chưa có giá"} · {item.color} · Size {item.size}</p>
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
