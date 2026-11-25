import { useCallback, useEffect, useState } from "react";

export type OutfitAttachment = { file: File; previewUrl: string; imageId?: string };

export function useOutfitAttachment() {
  const [attachment, setAttachment] = useState<OutfitAttachment | null>(null);
  const preview = attachment?.previewUrl;
  useEffect(() => () => { if (preview) URL.revokeObjectURL(preview); }, [preview]);
  const clear = useCallback(() => setAttachment(null), []);
  const select = useCallback((file: File) => {
    if (!["image/jpeg", "image/png", "image/webp"].includes(file.type)) throw new Error("Chọn ảnh PNG, JPEG hoặc WebP nhé.");
    if (!file.size || file.size > 8 * 1024 * 1024) throw new Error("Mỗi ảnh outfit tối đa 8 MB.");
    setAttachment({ file, previewUrl: URL.createObjectURL(file) });
  }, []);
  const uploaded = useCallback((imageId: string) => setAttachment(previous => previous ? { ...previous, imageId } : null), []);
  return { attachment, select, clear, uploaded };
}
