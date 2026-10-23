import { useSearchParams } from "react-router-dom";
import { useState } from "react";

import { useAuth } from "@/components/store/auth-provider";
import { Button } from "@/components/ui/button";
import { confirmEmailChange } from "@/services/auth";
import { ApiError } from "@/services/http";

export default function ConfirmEmailPage() {
  const [params] = useSearchParams();
  const auth = useAuth();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const token = params.get("token");

  const confirm = async () => {
    if (!token) return;
    setBusy(true);
    setError(null);
    try {
      await confirmEmailChange(token);
      auth.clearUser({ message: "Email đã cập nhật. Vui lòng đăng nhập lại.", returnTo: "/" });
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : "Không xác nhận được email.");
      setBusy(false);
    }
  };

  return <section className="shell auth-form page-block max-w-xl">
    <h1>Xác nhận email mới</h1>
    {!token ? <p role="alert">Liên kết thiếu mã xác nhận.</p> : <>
      <p>Xác nhận để cập nhật email tài khoản. Các phiên đang mở sẽ đăng xuất.</p>
      {error && <p className="field-error" role="alert">{error}</p>}
      <Button type="button" variant="cobalt" onClick={confirm} disabled={busy}>
        {busy ? "Đang xác nhận..." : "Xác nhận email"}
      </Button>
    </>}
  </section>;
}
