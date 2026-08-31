import { Navigate, Link, useParams } from "react-router-dom";
import { ProductDetail } from "@/components/store/product-detail";
import { ProductCard } from "@/components/store/product-card";
import { findProduct, products } from "@/data/products";

export default function ProductDetailPage() {
  const { slug } = useParams<{ slug: string }>();
  const product = findProduct(slug ?? "");
  if (!product) return <Navigate to="/san-pham" replace />;
  const related = products.filter((item) => item.id !== product.id && item.category === product.category).slice(0, 4);
  return (
    <div className="shell detail-page">
      <nav className="breadcrumb" aria-label="Breadcrumb"><Link to="/">Trang chủ</Link><span>/</span><Link to="/san-pham">Sản phẩm</Link><span>/</span><span aria-current="page">{product.name}</span></nav>
      <ProductDetail product={product} />
      <section className="related-products" aria-labelledby="related-title"><h2 id="related-title" className="section-title">Có thể bạn cũng thích</h2><div className="product-grid">{related.map((item) => <ProductCard product={item} key={item.id} />)}</div></section>
    </div>
  );
}
