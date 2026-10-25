import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import { dateTime } from "@/services/order-api";
type Contact = { id: string; fullName: string; email: string; subject: string; message: string; status: string; createdAt: string };
export default function ContactsAdminPage() {
  const [page, setPage] = useState(0), client = useQueryClient();
  const query = useQuery({ queryKey: ["contacts", page], queryFn: () => apiRequest<Contact[]>("/admin/contact-messages?page=" + page) });
  const update = useMutation({ mutationFn: ({ id, status }: { id: string; status: string }) => json("/admin/contact-messages/" + id, { status }, "PATCH"), onSuccess: () => client.invalidateQueries({ queryKey: ["contacts"] }) });
  return <div className="admin-management-page admin-contacts-page">
    {query.isPending && <p role="status">Đang tải…</p>}{query.data && !query.data.length && <p>Không có liên hệ.</p>}
    {query.data?.map(c => <article key={c.id} className="admin-section admin-message-card"><h2 className="font-bold">{c.subject}</h2><p>{c.fullName} · {c.email} · {dateTime(c.createdAt)}</p><p className="whitespace-pre-wrap break-words">{c.message}</p>
      <label className="field">Trạng thái<select value={c.status} disabled={update.isPending} onChange={e => update.mutate({ id: c.id, status: e.target.value })}><option value="NEW">Mới</option><option value="IN_PROGRESS">Đang xử lý</option><option value="RESOLVED">Đã xử lý</option></select></label></article>)}
    <nav className="store-pagination" aria-label="Phân trang liên hệ"><Button disabled={!page} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={(query.data?.length ?? 0) < 50} onClick={() => setPage(page + 1)}>Sau</Button></nav>
    {(query.error || update.error) && <p role="alert">{(query.error || update.error)?.message}</p>}
  </div>;
}
