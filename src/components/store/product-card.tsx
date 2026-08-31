import { Check, Heart, Plus } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { formatPrice } from "@/data/products";
import type { Product } from "@/types/product";

const badgeLabels = { new: "Mới", bestseller: "Bán chạy", sale: "Giảm giá", standard: "" };

export function ProductCard({ product }: { product: Product }) {
  const [liked, setLiked] = useState(false);
  const [added, setAdded] = useState(false);
  const addedTimer = useRef<number | null>(null);
  const { addItem } = useCart();
  const firstSize = product.sizes.find((size) => !product.unavailableSizes.includes(size)) ?? product.sizes[0];

  useEffect(() => () => {
    if (addedTimer.current) window.clearTimeout(addedTimer.current);
  }, []);

  const handleQuickAdd = () => {
    addItem(product, firstSize, product.colors[0].name);
    setAdded(true);
    if (addedTimer.current) window.clearTimeout(addedTimer.current);
    addedTimer.current = window.setTimeout(() => setAdded(false), 1400);
  };

  return (
    <article className="product-card">
      {badgeLabels[product.status] && <span className="product-badge">{badgeLabels[product.status]}</span>}
      <button className="icon-button wish-button" data-active={liked} aria-label={liked ? `Bỏ ${product.name} khỏi yêu thích` : `Thêm ${product.name} vào yêu thích`} onClick={() => setLiked((value) => !value)}>
        <Heart size={19} fill={liked ? "currentColor" : "none"} aria-hidden="true" />
      </button>
      <Link to={`/san-pham/${product.slug}`} className="product-image-link" aria-label={`Xem chi tiết ${product.name}`}>
        <ProductMedia index={product.imageIndex} alt={`${product.name}, ảnh sản phẩm nhìn ngang`} />
      </Link>
      <div className="product-card-info">
        <Link to={`/san-pham/${product.slug}`} className="product-card-title">{product.name}</Link>
        <div className="product-meta">{product.category} · {product.gender} · +{product.colors.length} màu</div>
        <div className="product-prices">
          <span className="price">{formatPrice(product.price)}</span>
          {product.oldPrice && <span className="old-price">{formatPrice(product.oldPrice)}</span>}
        </div>
        <Button variant="outline" size="sm" className="quick-add" data-added={added} onClick={handleQuickAdd} aria-live="polite">{added ? <Check size={16} aria-hidden="true" /> : <Plus size={16} aria-hidden="true" />} {added ? "Đã thêm" : "Thêm nhanh"}</Button>
      </div>
    </article>
  );
}
