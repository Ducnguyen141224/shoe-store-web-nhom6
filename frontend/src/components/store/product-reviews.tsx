import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useAuth } from "@/components/store/auth-provider";
import { Button } from "@/components/ui/button";
import { apiRequest } from "@/services/http";
import { json, type Page } from "@/services/catalog";
import { dateTime, type OrderPage } from "@/services/order-api";
import type { Product } from "@/types/product";
type Review = { id: number; rating: number; content: string; createdAt: string; verifiedPurchase: boolean };
export function ProductReviews({ product }: { product: Product }) {
  const { user } = useAuth(), client = useQueryClient();
  const [page, setPage] = useState(0), [orderItemId, setOrderItemId] = useState(""), [rating, setRating] = useState(5), [content, setContent] = useState("");
  const path = "/products/" + product.id + "/reviews";
  const query = useQuery({ queryKey: ["reviews", product.id, page], queryFn: () => apiRequest<Page<Review>>(path + "?page=" + page) });
  const orders = useQuery({ queryKey: ["orders", "review-eligible"], queryFn: async () => {
    const first = await apiRequest<OrderPage>("/me/orders?status=COMPLETED&size=50");
    const content = [...first.content];
    for (let page=1; page*50<first.totalElements; page++) {
      const next = await apiRequest<OrderPage>("/me/orders?status=COMPLETED&size=50&page=" + page);
      content.push(...next.content);
    }
    return { ...first, content };
  }, enabled: !!user && user.role === "CUSTOMER" });
  const eligible = orders.data?.content.flatMap(v => v.order.items.filter(i =>
    product.variants?.some(p => String(p.variantId) === String(i.variantId))
    || (product.api?.code && i.sku.startsWith(product.api.code + "-"))
    || i.productName === product.name
  ).map(i => ({ ...i, code: v.order.orderCode }))) ?? [];
  const post = useMutation({ mutationFn: () => json(path, { orderItemId: Number(orderItemId), rating, content }),
    onSuccess: () => { setContent(""); void client.invalidateQueries({ queryKey: ["reviews", product.id] }); } });
  return <section className="product-reviews" aria-label="Đánh giá sản phẩm">
    <h2 className="text-2xl font-bold">Đánh giá từ người mua</h2>
    {query.isPending && <p role="status">Đang tải đánh giá…</p>}
    {query.error && <p role="alert">{query.error.message}</p>}
    {query.data && !query.data.items.length && <p>Chưa có đánh giá được duyệt.</p>}
    {query.data?.items.map(r => <article key={r.id} className="border-b pb-4"><p>{r.rating}/5 sao · {dateTime(r.createdAt)}{r.verifiedPurchase && " · Đã mua hàng"}</p><p className="whitespace-pre-wrap break-words">{r.content}</p></article>)}
    {!!query.data?.totalPages && query.data.totalPages > 1 && <nav className="flex gap-3" aria-label="Phân trang đánh giá"><Button disabled={!page} onClick={() => setPage(page - 1)}>Trước</Button><span>Trang {page + 1}</span><Button disabled={page + 1 >= query.data.totalPages} onClick={() => setPage(page + 1)}>Sau</Button></nav>}
    {eligible.length > 0 && <form className="grid gap-3 max-w-xl" onSubmit={e => { e.preventDefault(); post.mutate(); }}>
      <h3 className="font-bold">Viết đánh giá cho sản phẩm đã nhận</h3>
      <label className="field">Lần mua<select required value={orderItemId} onChange={e => setOrderItemId(e.target.value)}><option value="">Chọn đơn hàng</option>{eligible.map(i => <option key={i.id} value={i.id}>{i.code} · {i.colorName} · {i.sizeLabel}</option>)}</select></label>
      <label className="field">Số sao<select value={rating} onChange={e => setRating(Number(e.target.value))}>{[5,4,3,2,1].map(n => <option key={n} value={n}>{n} sao</option>)}</select></label>
      <label className="field">Nội dung<textarea required maxLength={2000} value={content} onChange={e => setContent(e.target.value)} /></label>
      <Button type="submit" disabled={post.isPending || !content.trim() || !orderItemId}>Gửi đánh giá</Button>
    </form>}
    {orders.error && <p role="alert">{orders.error.message}</p>}
    {post.error && <p role="alert">{post.error.message}</p>}
    {post.isSuccess && <p role="status">Đã gửi đánh giá.</p>}
  </section>;
}
