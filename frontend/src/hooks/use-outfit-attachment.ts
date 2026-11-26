import { useCallback, useEffect, useState } from "react";
import { validateAssistantImage } from "@/services/assistant";

export type OutfitAttachment = { file: File; previewUrl: string; imageId?: string };

export function useOutfitAttachment() {
  const [attachment, setAttachment] = useState<OutfitAttachment | null>(null);
  const preview = attachment?.previewUrl;
  useEffect(() => () => { if (preview) URL.revokeObjectURL(preview); }, [preview]);
  const clear = useCallback(() => setAttachment(null), []);
  const select = useCallback((file: File) => {
    const error = validateAssistantImage(file);
    if (error) throw new Error(error);
    setAttachment({ file, previewUrl: URL.createObjectURL(file) });
  }, []);
  const uploaded = useCallback((imageId: string) => setAttachment(previous => previous ? { ...previous, imageId } : null), []);
  return { attachment, select, clear, uploaded };
}
