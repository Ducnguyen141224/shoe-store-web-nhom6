import { useState, type ChangeEvent } from "react";
import * as Dialog from "@radix-ui/react-dialog";
import { ChevronLeft, ChevronRight, ImagePlus, Trash2, X, ZoomIn } from "lucide-react";
import { afterSalesApi } from "@/services/after-sales";
import { apiResourceUrl } from "@/services/http";

const MAX_BYTES = 8 * 1024 * 1024;
const ACCEPTED_TYPES = new Set(["image/png", "image/jpeg", "image/webp"]);

function mediaUrl(key: string) {
  return apiResourceUrl("/media/" + encodeURIComponent(key));
}

export function EvidenceImageGallery({ keys, heading = "Ảnh minh chứng khách đính kèm" }: {
  keys?: string[] | null;
  heading?: string;
}) {
  const images = keys?.filter(Boolean) ?? [];
  const [openIndex, setOpenIndex] = useState<number | null>(null);
  if (!images.length) return null;

  const activeIndex = openIndex !== null && openIndex < images.length ? openIndex : null;

  return <div className="grid gap-2">
    <strong className="text-xs font-bold uppercase tracking-wide text-[var(--order-text)]">
      {heading} ({images.length})
    </strong>
    <div className="flex flex-wrap gap-2">
      {images.map((key, index) => (
        <button
          key={key}
          type="button"
          onClick={() => setOpenIndex(index)}
          className="group relative size-20 overflow-hidden rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-[var(--cobalt)]"
          title="Bấm để phóng to ảnh"
          aria-label={`Xem ảnh minh chứng ${index + 1}`}
        >
          <img
            src={mediaUrl(key)}
            alt={`Ảnh minh chứng ${index + 1}`}
            className="size-full object-cover transition-transform duration-150 group-hover:scale-105"
          />
          <span className="pointer-events-none absolute right-1 bottom-1 rounded bg-black/55 p-0.5 text-white opacity-80 group-hover:opacity-100">
            <ZoomIn size={12} aria-hidden="true" />
          </span>
        </button>
      ))}
    </div>

    <EvidenceLightboxDialog
      images={images}
      activeIndex={activeIndex}
      onSelectIndex={setOpenIndex}
      onClose={() => setOpenIndex(null)}
      titlePrefix={heading}
      showCounter
      description="Xem chi tiết ảnh minh chứng tình trạng sản phẩm"
    />
  </div>;
}

export function EvidenceImageUploader({
  value,
  onChange,
  disabled = false,
  label = "Ảnh chụp tình trạng sản phẩm (bắt buộc 1–5 ảnh)",
  maxFiles = 5,
}: {
  value: string[];
  onChange: (next: string[]) => void;
  disabled?: boolean;
  label?: string;
  maxFiles?: number;
}) {
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [previewKey, setPreviewKey] = useState<string | null>(null);

  const handleFiles = async (event: ChangeEvent<HTMLInputElement>) => {
    const picked = Array.from(event.target.files ?? []);
    event.target.value = "";
    if (!picked.length) return;
    if (value.length + picked.length > maxFiles) {
      setError(`Tối đa ${maxFiles} ảnh minh chứng cho mỗi yêu cầu.`);
      return;
    }
    setError(null);
    setUploading(true);
    const next = [...value];
    try {
      for (const file of picked) {
        if (file.size > MAX_BYTES) {
          throw new Error(`Ảnh "${file.name}" vượt quá 8 MB.`);
        }
        if (file.type && !ACCEPTED_TYPES.has(file.type.toLowerCase())) {
          throw new Error(`Ảnh "${file.name}" không đúng định dạng PNG, JPEG hoặc WebP.`);
        }
        const uploaded = await afterSalesApi.uploadEvidence(file);
        if (!next.includes(uploaded.key)) next.push(uploaded.key);
      }
      onChange(next);
    } catch (err) {
      onChange(next);
      setError(err instanceof Error ? err.message : "Không tải được ảnh minh chứng. Vui lòng thử lại.");
    } finally {
      setUploading(false);
    }
  };

  return <div className="grid gap-2 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3">
    <div className="flex flex-wrap items-center justify-between gap-2">
      <strong className="text-xs font-bold">{label}</strong>
      <span className="text-xs text-[var(--order-text)]">{value.length}/{maxFiles} ảnh</span>
    </div>
    <p className="text-xs text-[var(--order-text)] m-0">
      Chụp rõ đôi giày, tem mác hoặc lỗi sản phẩm (PNG, JPEG, WebP · tối đa 8 MB/ảnh). Cửa hàng sẽ xem ảnh này trước khi duyệt.
    </p>

    <div className="flex flex-wrap items-center gap-2.5">
      {value.map((key, idx) => (
        <div key={key} className="relative size-20 overflow-hidden rounded-lg border border-[var(--order-border)] bg-[var(--order-panel)]">
          <button
            type="button"
            onClick={() => setPreviewKey(key)}
            className="size-full p-0 border-0 bg-transparent cursor-pointer"
            aria-label={`Phóng to ảnh ${idx + 1}`}
          >
            <img src={mediaUrl(key)} alt={`Ảnh minh chứng ${idx + 1}`} className="size-full object-cover" />
          </button>
          {!disabled && !uploading && (
            <button
              type="button"
              onClick={() => onChange(value.filter(item => item !== key))}
              className="absolute top-1 right-1 inline-flex size-6 items-center justify-center rounded-full bg-black/70 text-white border-0 cursor-pointer"
              aria-label={`Xóa ảnh ${idx + 1}`}
              title="Xóa ảnh này"
            >
              <Trash2 size={12} aria-hidden="true" />
            </button>
          )}
        </div>
      ))}

      {value.length < maxFiles && (
        <label className={`flex size-20 flex-col items-center justify-center gap-1 rounded-lg border border-dashed border-[var(--cobalt)] bg-[var(--order-panel)] text-[var(--cobalt)] text-[11px] font-bold ${disabled || uploading ? "opacity-50 pointer-events-none" : "cursor-pointer"}`}>
          <ImagePlus size={18} aria-hidden="true" />
          <span>{uploading ? "Đang tải…" : "Thêm ảnh"}</span>
          <input
            type="file"
            multiple
            accept="image/png,image/jpeg,image/webp"
            className="sr-only"
            disabled={disabled || uploading}
            onChange={e => void handleFiles(e)}
          />
        </label>
      )}
    </div>

    {value.length === 0 && <small className="text-xs text-[var(--order-warning)]">Cần tải lên ít nhất 1 ảnh để gửi yêu cầu.</small>}
    {error && <p role="alert" className="text-xs text-[var(--danger)] m-0">{error}</p>}

    <EvidenceLightboxDialog
      images={previewKey ? [previewKey] : []}
      activeIndex={previewKey ? 0 : null}
      onClose={() => setPreviewKey(null)}
      titlePrefix="Xem trước ảnh minh chứng"
      description="Xem trước ảnh bạn đã tải lên"
    />
  </div>;
}

function EvidenceLightboxDialog({
  images,
  activeIndex,
  onSelectIndex,
  onClose,
  titlePrefix,
  showCounter = false,
  description,
}: {
  images: string[];
  activeIndex: number | null;
  onSelectIndex?: (nextIndex: number) => void;
  onClose: () => void;
  titlePrefix: string;
  showCounter?: boolean;
  description: string;
}) {
  const safeIndex = activeIndex ?? 0;
  const currentKey = activeIndex !== null ? (images[safeIndex] ?? null) : null;

  return (
    <Dialog.Root open={currentKey !== null} onOpenChange={open => { if (!open) onClose(); }}>
      <Dialog.Portal>
        <Dialog.Overlay className="admin-product-dialog-overlay" />
        <Dialog.Content
          className="admin-product-dialog evidence-lightbox-dialog w-[min(calc(100%-32px),720px)] max-h-[calc(100dvh-32px)] p-4"
          style={{
            display: "flex",
            flexDirection: "column",
            gap: "12px",
            width: "min(calc(100% - 32px), 720px)",
            maxHeight: "min(90dvh, 860px)",
            padding: "18px",
            overflow: "hidden",
          }}
        >
          <div className="flex items-center justify-between gap-3 border-b border-[var(--rule)] pb-2">
            <Dialog.Title className="text-sm font-bold m-0">
              {showCounter ? `${titlePrefix} · Ảnh ${safeIndex + 1}/${images.length}` : titlePrefix}
            </Dialog.Title>
            <Dialog.Description className="sr-only">{description}</Dialog.Description>
            <Dialog.Close asChild>
              <button
                type="button"
                className="inline-flex size-8 items-center justify-center rounded-md border border-[var(--order-border,rgba(148,163,184,0.3))] bg-transparent text-[var(--order-ink)] cursor-pointer"
                aria-label="Đóng ảnh"
              >
                <X size={16} aria-hidden="true" />
              </button>
            </Dialog.Close>
          </div>
          {currentKey && (
            <div className="relative flex min-h-[240px] w-full flex-auto items-center justify-center overflow-hidden rounded-lg border border-[var(--order-border,rgba(148,163,184,0.22))] bg-[rgba(148,163,184,0.08)] p-3">
              <img
                src={mediaUrl(currentKey)}
                alt={`Ảnh minh chứng ${safeIndex + 1}`}
                className="max-h-[60dvh] w-auto max-w-full rounded object-contain"
              />
            </div>
          )}
          {images.length > 1 && activeIndex !== null && onSelectIndex && (
            <div className="flex items-center justify-between gap-2">
              <button
                type="button"
                onClick={() => onSelectIndex((activeIndex - 1 + images.length) % images.length)}
                className="inline-flex items-center gap-1 rounded-md border border-[var(--order-border,rgba(148,163,184,0.3))] px-3 py-1.5 text-xs font-semibold cursor-pointer"
              >
                <ChevronLeft size={14} aria-hidden="true" />Ảnh trước
              </button>
              <button
                type="button"
                onClick={() => onSelectIndex((activeIndex + 1) % images.length)}
                className="inline-flex items-center gap-1 rounded-md border border-[var(--order-border,rgba(148,163,184,0.3))] px-3 py-1.5 text-xs font-semibold cursor-pointer"
              >
                Ảnh tiếp theo<ChevronRight size={14} aria-hidden="true" />
              </button>
            </div>
          )}
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
