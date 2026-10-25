import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json } from "@/services/catalog";
import type { Content } from "@/pages/ContentPage";
export default function ContentAdminPage() {
  const client = useQueryClient(), query = useQuery({ queryKey: ["admin-content"], queryFn: () => apiRequest<Content[]>("/admin/pages") });
  const [editing, setEditing] = useState<Content | null | undefined>();
  const { register, reset, handleSubmit } = useForm<{ slug: string; title: string; body: string; published: boolean }>();
  const edit = (page: Content | null) => { setEditing(page); reset(page ?? { slug: "", title: "", body: "", published: false }); };
  const mutation = useMutation({ mutationFn: (v: { slug: string; title: string; body: string; published: boolean }) => json("/admin/pages/" + encodeURIComponent(v.slug), { title: v.title, body: v.body, published: v.published, version: editing?.version }, "PUT"),
    onSuccess: () => { setEditing(undefined); void client.invalidateQueries({ queryKey: ["admin-content"] }); void client.invalidateQueries({ queryKey: ["content"] }); } });
  return <div className="admin-management-page admin-content-page"><header className="admin-page-head"><Button className="admin-primary-action" onClick={() => edit(null)}>Thêm trang</Button></header>
    {query.data?.map(p => <div key={p.id} className="admin-section admin-record-row"><div><strong>{p.title}</strong><p>{p.slug} · {p.published ? "Đã công bố" : "Bản nháp"}</p></div><Button onClick={() => edit(p)}>Biên tập</Button></div>)}
    {editing !== undefined && <form className="admin-form-section admin-content-form" onSubmit={handleSubmit(v => mutation.mutate(v))}>
      <label className="field">Slug<input required readOnly={!!editing} pattern="[a-z0-9]+(-[a-z0-9]+)*" maxLength={80} {...register("slug")} /></label>
      <label className="field">Tiêu đề<input required maxLength={200} {...register("title")} /></label>
      <label className="field">Nội dung văn bản<textarea required rows={12} maxLength={20000} {...register("body")} /></label>
      <label><input type="checkbox" {...register("published")} /> Công bố trên cửa hàng</label>
      <div className="flex gap-3"><Button type="submit" disabled={mutation.isPending}>Lưu nội dung</Button><Button type="button" variant="outline" onClick={() => setEditing(undefined)}>Đóng</Button></div>
    </form>}
    {query.isPending && <p role="status">Đang tải…</p>}{(query.error || mutation.error) && <p role="alert">{(query.error || mutation.error)?.message}</p>}
  </div>;
}
