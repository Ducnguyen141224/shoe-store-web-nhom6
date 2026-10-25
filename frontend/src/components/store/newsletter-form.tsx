import { ArrowRight } from "lucide-react";
import { useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { json } from "@/services/catalog";
export function NewsletterForm() {
  const [email, setEmail] = useState(""), [consent, setConsent] = useState(false);
  const mutation = useMutation({ mutationFn: () => json<{ message: string }>("/newsletter/subscriptions", { email, consent }) });
  return <form className="newsletter-signup" onSubmit={e => { e.preventDefault(); mutation.mutate(); }}>
    <label className="sr-only" htmlFor="footer-newsletter-email">Email nhận tin</label>
    <div className="newsletter"><input id="footer-newsletter-email" placeholder="Email của bạn" required type="email" maxLength={254} value={email} onChange={e => setEmail(e.target.value)} autoComplete="email" /><button type="submit" aria-label="Đăng ký nhận tin" disabled={mutation.isPending || !consent}><ArrowRight size={19} aria-hidden="true" /></button></div>
    <label className="newsletter-consent"><input required type="checkbox" checked={consent} onChange={e => setConsent(e.target.checked)} /> Tôi đồng ý nhận bản tin qua email và có thể hủy đăng ký.</label>
    {mutation.error && <p role="alert">{mutation.error.message}</p>}
    {mutation.data && <p role="status">{mutation.data.message}</p>}
  </form>;
}
