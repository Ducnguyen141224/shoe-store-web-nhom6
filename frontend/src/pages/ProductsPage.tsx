import { Link, useSearchParams } from "react-router-dom";
import { ProductListing } from "@/components/store/product-listing";

export default function ProductsPage() {
  const [searchParams] = useSearchParams();
  return (
    <div className="shell listing-page">
      <nav className="breadcrumb" aria-label="Breadcrumb"><Link to="/">Trang chủ</Link><span>/</span><span aria-current="page">Sản phẩm</span></nav>
      <header className="listing-intro"><h1>GIÀY SOLEVA</h1><p>Chọn phom dáng, chất liệu và nhịp chuyển động phù hợp với bạn.</p></header>
      <ProductListing key={searchParams.toString()} />
    </div>
  );
}
