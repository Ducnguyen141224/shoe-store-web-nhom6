import { useQuery } from "@tanstack/react-query";
import { useWishlist } from "@/services/wishlist";
import { apiRequest, ApiError } from "@/services/http";
import { storefront, type Detail } from "@/services/catalog";
import { ProductCard } from "@/components/store/product-card";
import { Button } from "@/components/ui/button";
export default function WishlistPage() {
  const wishes = useWishlist();
  const ids = wishes.data?.map(p => p.id) ?? [];
  const query = useQuery({ queryKey: ["wishlist-cards", ids], enabled: wishes.isSuccess,
    queryFn: async () => Promise.all(ids.map(async id => {
      try { return await apiRequest<Detail>("/products/" + id + "/detail").then(storefront); }
      catch(error) { if(error instanceof ApiError && error.status===404) return null; throw error; }
    })) });
  return <div className="shell page-block wishlist-page"><h1 className="page-title">Sản phẩm yêu thích</h1>
    {(wishes.isPending || query.isFetching) && <p role="status">Đang tải…</p>}
    {(wishes.error || query.error) && <p role="alert">{(wishes.error || query.error)?.message}<Button onClick={() => { void wishes.refetch(); void query.refetch(); }}>Thử lại</Button></p>}
    {wishes.data && !ids.length && <div className="empty-state"><h2>Chưa có sản phẩm yêu thích</h2><p>Nhấn vào biểu tượng trái tim trên sản phẩm để lưu vào đây.</p></div>}
    <div className="listing-grid">{query.data?.map((p,index) => p ? <ProductCard key={p.id} product={p} /> : <article key={ids[index]} className="border rounded-xl p-5 grid gap-3"><h2>{wishes.data?.find(w=>w.id===ids[index])?.name}</h2><p>Sản phẩm hiện ngừng bán.</p><Button variant="outline" disabled={wishes.pending} onClick={() => void wishes.toggle({id:Number(ids[index]),add:false}).catch(()=>undefined)}>Bỏ yêu thích</Button></article>)}</div>
    {wishes.mutationError && <p role="alert">{wishes.mutationError.message}</p>}
  </div>;
}
