import { Link, useParams } from "react-router-dom";
import { useEffect } from "react";
import { useAuth } from "@/components/store/auth-provider";
import { trackInteraction } from "@/services/interactions";
import { useQuery } from "@tanstack/react-query";
import { apiRequest } from "@/services/http";
import { storefront, type Detail } from "@/services/catalog";
import { ProductDetail } from "@/components/store/product-detail";
import { Button } from "@/components/ui/button";
export default function ProductDetailPage() {
  const { slug } = useParams<{ slug: string }>();
  const { user } = useAuth();
  const query = useQuery({ queryKey: ["catalog", "detail", slug], queryFn: () => apiRequest<Detail>("/products/slug/" + encodeURIComponent(slug ?? "") + "/detail") });
  const productId = query.data?.product.id;
  useEffect(() => {
    if (productId) trackInteraction("PRODUCT_VIEW", productId, user?.id);
  }, [productId, user?.id]);
  if (query.isPending) return <p className="shell page-block" role="status">Đang tải sản phẩm…</p>;
  if (query.error) return <div className="shell page-block page-error" role="alert"><h1 className="page-title">Chưa tải được sản phẩm</h1><p>{query.error.message}</p><div><Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button><Link to="/san-pham">Về danh sách</Link></div></div>;
  return <div className="shell detail-page"><nav className="breadcrumb" aria-label="Đường dẫn"><Link to="/">Trang chủ</Link><span>/</span><Link to="/san-pham">Sản phẩm</Link><span>/</span><span>{query.data.product.name}</span></nav>
    <ProductDetail key={query.data.product.id} product={storefront(query.data)} /></div>;
}
