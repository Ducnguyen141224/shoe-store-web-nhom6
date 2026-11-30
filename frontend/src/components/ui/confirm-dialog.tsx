import * as Dialog from "@radix-ui/react-dialog";
import { Button, buttonVariants } from "@/components/ui/button";

export type ConfirmDialogDetail = { label: string; value: string };

export function ConfirmActionDialog({
  open,
  onOpenChange,
  busy = false,
  eyebrow = "XÁC NHẬN THAO TÁC",
  title,
  description,
  details,
  effect,
  confirmLabel = "Xác nhận",
  cancelLabel = "Quay lại",
  variant = "primary",
  onConfirm,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  busy?: boolean;
  eyebrow?: string;
  title: string;
  description?: string;
  details?: ConfirmDialogDetail[];
  effect?: string;
  confirmLabel?: string;
  cancelLabel?: string;
  variant?: "primary" | "danger";
  onConfirm: () => void;
}) {
  return (
    <Dialog.Root open={open} onOpenChange={next => { if (!busy) onOpenChange(next); }}>
      <Dialog.Portal>
        <Dialog.Overlay className="admin-product-dialog-overlay" />
        <Dialog.Content
          role="alertdialog"
          className="admin-product-dialog order-confirm-dialog"
          onInteractOutside={event => event.preventDefault()}
        >
          <div className="order-confirm-copy">
            <span className="order-confirm-eyebrow">{eyebrow}</span>
            <Dialog.Title>{title}</Dialog.Title>
            {description && <Dialog.Description>{description}</Dialog.Description>}
            {details && details.length > 0 && (
              <dl className="order-confirm-summary">
                {details.map(row => (
                  <div key={row.label}><dt>{row.label}</dt><dd>{row.value}</dd></div>
                ))}
              </dl>
            )}
            {effect && <p className="order-confirm-effect">{effect}</p>}
          </div>
          <div className="order-confirm-actions">
            <Dialog.Close asChild>
              <button type="button" className={buttonVariants({ variant: "outline" })} disabled={busy}>{cancelLabel}</button>
            </Dialog.Close>
            <Button type="button" variant={variant} disabled={busy} onClick={onConfirm}>
              {busy ? "Đang xử lý…" : confirmLabel}
            </Button>
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
