import * as Dialog from "@radix-ui/react-dialog";
import { CircleAlert, Info, X } from "lucide-react";
import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { useLocation } from "react-router-dom";
import { Button } from "@/components/ui/button";
import "./confirmation.css";

type Confirmation = {
  title: string;
  description: string;
  confirmLabel?: string;
  variant?: "danger" | "primary";
};
type Confirm = (options: Confirmation) => Promise<boolean>;
const ConfirmationContext = createContext<Confirm | null>(null);

export function ConfirmationProvider({ children }: { children: ReactNode }) {
  const [pendingRequest, setRequest] = useState<(Confirmation & { locationKey: string }) | null>(null);
  const resolve = useRef<((confirmed: boolean) => void) | null>(null);
  const trigger = useRef<HTMLElement | null>(null);
  const cancelButton = useRef<HTMLButtonElement>(null);
  const location = useLocation();
  const request = pendingRequest?.locationKey === location.key ? pendingRequest : null;
  const settle = useCallback((confirmed: boolean) => {
    const finish = resolve.current;
    resolve.current = null;
    setRequest(null);
    finish?.(confirmed);
  }, []);
  const confirm = useCallback<Confirm>(options => {
    // Keep a single decision active; a second action must not replace it.
    if (resolve.current) return Promise.resolve(false);
    trigger.current = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    setRequest({ ...options, locationKey: location.key });
    return new Promise<boolean>(finish => { resolve.current = finish; });
  }, [location.key]);
  useEffect(() => () => {
    resolve.current?.(false);
    resolve.current = null;
  }, [location.key]);
  const danger = request?.variant !== "primary";
  const Icon = danger ? CircleAlert : Info;
  return <ConfirmationContext.Provider value={confirm}>
    {children}
    <Dialog.Root open={request !== null} onOpenChange={open => { if (!open) settle(false); }}>
      <Dialog.Portal>
        <Dialog.Overlay className="confirmation-overlay" />
        <Dialog.Content className="confirmation-dialog" data-tone={danger ? "danger" : "primary"}
          onOpenAutoFocus={event => { event.preventDefault(); cancelButton.current?.focus(); }}
          onCloseAutoFocus={event => { event.preventDefault(); if (trigger.current?.isConnected) trigger.current.focus(); }}>
          <header className="confirmation-heading">
            <span className="confirmation-symbol"><Icon size={25} aria-hidden="true" /></span>
            <Dialog.Title>{request?.title}</Dialog.Title>
            <Dialog.Close asChild><button type="button" className="confirmation-close" aria-label="Đóng xác nhận"><X size={20} aria-hidden="true" /></button></Dialog.Close>
          </header>
          <Dialog.Description className="confirmation-description">{request?.description}</Dialog.Description>
          <footer className="confirmation-actions">
            <button ref={cancelButton} type="button" className="confirmation-cancel" onClick={() => settle(false)}>Quay lại</button>
            <Button variant={danger ? "danger" : "cobalt"} onClick={() => settle(true)}>{request?.confirmLabel ?? "Xác nhận"}</Button>
          </footer>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  </ConfirmationContext.Provider>;
}

export function useConfirmation() {
  const confirm = useContext(ConfirmationContext);
  if (!confirm) throw new Error("useConfirmation requires ConfirmationProvider");
  return confirm;
}
