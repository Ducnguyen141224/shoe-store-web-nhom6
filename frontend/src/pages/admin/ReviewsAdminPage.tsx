import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json, type Page } from "@/services/catalog";
import { dateTime } from "@/services/order-api";
type Review = { id: number; productName: string; customerId: number; rating: number; content: string; status: string; createdAt: string };
const names: Record<string,string> = { APPROVED: "Hiển thị", PENDING: "Chờ duyệt", REJECTED: "Ẩn" };
export default function ReviewsAdminPage() {
  const [page,setPage] = useState(0), [status,setStatus] = useState(""), client=useQueryClient();
  const query=useQuery({ queryKey:["admin-reviews",page,status],queryFn:()=>apiRequest<Page<Review>>("/admin/reviews?page="+page+(status?"&status="+status:"")) });
  const update=useMutation({ mutationFn:({r,status}:{r:Review;status:string})=>json("/admin/reviews/"+r.id,{status,expectedStatus:r.status},"PATCH"),
    onSuccess:()=>{void client.invalidateQueries({queryKey:["admin-reviews"]});void client.invalidateQueries({queryKey:["reviews"]});void client.invalidateQueries({queryKey:["catalog"]});},onError:()=>client.invalidateQueries({queryKey:["admin-reviews"]}) });
  return <div className="admin-management-page admin-reviews-page">
    <label className="field">Trạng thái<select value={status} onChange={e=>{setStatus(e.target.value);setPage(0);}}><option value="">Tất cả</option>{Object.entries(names).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label>
    {query.isPending&&<p role="status">Đang tải…</p>}{query.data&&!query.data.items.length&&<p>Không có đánh giá phù hợp.</p>}
    {query.data?.items.map(r=><article className="admin-section admin-message-card" key={r.id}><h2 className="font-bold">{r.productName} · {r.rating}/5</h2><p>Khách #{r.customerId} · {dateTime(r.createdAt)}</p><p className="whitespace-pre-wrap break-words">{r.content}</p>
      <label className="field">Hiển thị<select value={r.status} disabled={update.isPending} onChange={e=>update.mutate({r,status:e.target.value})}>{Object.entries(names).map(([k,v])=><option key={k} value={k}>{v}</option>)}</select></label></article>)}
    <nav className="store-pagination" aria-label="Phân trang đánh giá"><Button disabled={!page} onClick={()=>setPage(page-1)}>Trước</Button><span>Trang {page+1}</span><Button disabled={page+1>=(query.data?.totalPages??0)} onClick={()=>setPage(page+1)}>Sau</Button></nav>
    {(query.error||update.error)&&<p role="alert">{(query.error||update.error)?.message}</p>}
  </div>;
}
