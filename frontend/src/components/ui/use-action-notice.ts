import { useCallback, useRef, useState } from "react";

export function useActionNotice() {
  const [notice, setNotice] = useState<{ id: number; message: string; type: "error" | "success" } | null>(null);
  const sequence = useRef(0);
  const notify = useCallback((message: string, type: "error" | "success" = "success") => {
    setNotice({ id: ++sequence.current, message, type });
  }, []);
  const dismiss = useCallback(() => setNotice(null), []);
  return { notice, notify, dismiss };
}
