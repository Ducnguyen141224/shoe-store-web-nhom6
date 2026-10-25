import { useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
export type Content = { id: number; version: number; slug: string; title: string; body: string; published: boolean };
export default function ContentPage() {
  const { slug } = useParams();
  const query = useQuery({ queryKey: ["content", slug], queryFn: () => apiRequest<Content>("/pages/" + encodeURIComponent(slug!)), retry: false });
  return <article className="shell page-block content-page">
    {query.isPending && <p role="status">Đang tải nội dung…</p>}
    {query.error && <div role="alert"><h1 className="page-title">Nội dung chưa khả dụng</h1><p>{query.error.message}</p><Button onClick={() => void query.refetch()}>Tải lại</Button></div>}
    {query.data && <><h1 className="page-title">{query.data.title}</h1><div className="content-body">{query.data.body}</div></>}
  </article>;
}
