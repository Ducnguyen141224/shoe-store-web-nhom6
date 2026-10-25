import { useMutation } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import { json } from "@/services/catalog";
const schema = z.object({ fullName: z.string().trim().min(2, "Nhập họ tên.").max(120), email: z.email("Email chưa hợp lệ.").max(254), subject: z.string().trim().min(1, "Nhập tiêu đề.").max(160), message: z.string().trim().min(1, "Nhập nội dung.").max(4000) });
type Values = z.infer<typeof schema>;
export default function ContactPage() {
  const { register, handleSubmit, reset, formState: { errors } } = useForm<Values>({ resolver: zodResolver(schema) });
  const mutation = useMutation({ mutationFn: (v: Values) => json("/contact-messages", v), onSuccess: () => reset() });
  return <div className="shell page-block contact-page"><h1 className="page-title">Liên hệ SOLEVA</h1><p>Gửi câu hỏi về sản phẩm hoặc đơn hàng. Cửa hàng sẽ tiếp nhận thông tin của bạn.</p>
    <form className="grid gap-4 mt-6" onSubmit={handleSubmit(v => mutation.mutate(v))}>
      {(["fullName", "email", "subject"] as const).map((name, i) => <label className="field" key={name}>{["Họ tên", "Email", "Tiêu đề"][i]}<input type={name === "email" ? "email" : "text"} {...register(name)} aria-invalid={!!errors[name]} />{errors[name] && <span className="field-error" role="alert">{errors[name]?.message}</span>}</label>)}
      <label className="field">Nội dung<textarea rows={6} maxLength={4000} {...register("message")} aria-invalid={!!errors.message} />{errors.message && <span className="field-error" role="alert">{errors.message.message}</span>}</label>
      <Button type="submit" disabled={mutation.isPending}>Gửi liên hệ</Button>
    </form>{mutation.error && <p role="alert">{mutation.error.message}</p>}{mutation.isSuccess && <p role="status">Đã gửi liên hệ. Cảm ơn bạn!</p>}
  </div>;
}
