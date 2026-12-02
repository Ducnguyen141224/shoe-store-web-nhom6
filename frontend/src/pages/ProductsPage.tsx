import { Link, useSearchParams } from "react-router-dom";
import { ProductListing } from "@/components/store/product-listing";

export default function ProductsPage() {
  const [params] = useSearchParams();
  const onSale = params.get("giam-gia") === "true";
  return (
    <div className="shell listing-page">
      <nav className="breadcrumb" aria-label="Breadcrumb"><Link to="/">Trang chủ</Link><span>/</span><span aria-current="page">{onSale ? "Sản phẩm giảm giá" : "Sản phẩm"}</span></nav>
      <header className="listing-intro"><h1>{onSale ? "SẢN PHẨM GIẢM GIÁ" : "GIÀY SOLEVA"}</h1><p>{onSale ? "Khám phá các mẫu giày đang có giá ưu đãi. Chọn màu, size và mức giá phù hợp với bạn." : "Chọn phom dáng, chất liệu và nhịp chuyển động phù hợp với bạn."}</p></header>
      <ProductListing />
    </div>
  );
}
