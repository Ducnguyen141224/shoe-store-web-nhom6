import { CircleAlert, CircleCheck, X } from "lucide-react";
import { useEffect } from "react";
import { createPortal } from "react-dom";
import "./action-notice.css";

type Props = { message: string; type: "error" | "success"; onClose: () => void };

export function ActionNotice({ message, type, onClose }: Props) {
  useEffect(() => {
    const timer = window.setTimeout(onClose, type === "error" ? 7000 : 4500);
    const escape = (event: KeyboardEvent) => { if (event.key === "Escape") onClose(); };
    window.addEventListener("keydown", escape);
    return () => { window.clearTimeout(timer); window.removeEventListener("keydown", escape); };
  }, [onClose, type]);

  const Icon = type === "error" ? CircleAlert : CircleCheck;
  return createPortal(<div className="action-notice" data-type={type} role={type === "error" ? "alert" : "status"} aria-atomic="true">
    <Icon className="action-notice-icon" size={24} aria-hidden="true" />
    <div className="action-notice-content"><strong>{type === "error" ? "Vui lòng kiểm tra" : "Thành công"}</strong><p>{message}</p></div>
    <button className="action-notice-close" type="button" onClick={onClose} aria-label="Đóng thông báo"><X size={20} aria-hidden="true" /></button>
  </div>, document.body);
}
