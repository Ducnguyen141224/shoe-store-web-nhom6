import { Check, Heart, Minus, Plus, Ruler, ShoppingBag } from "lucide-react";
import { useState } from "react";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";
import { formatPrice } from "@/data/products";
import type { Product } from "@/types/product";

export function ProductDetail({ product }: { product: Product }) {
  const [selectedColor, setSelectedColor] = useState(product.colors[0].name);
  const [selectedSize, setSelectedSize] = useState<number | null>(null);
  const [quantity, setQuantity] = useState(1);
  const [liked, setLiked] = useState(false);
  const [message, setMessage] = useState("");
  const { addItem } = useCart();

  const handleAdd = () => {
    if (!selectedSize) {
      setMessage("Vui lòng chọn size trước khi thêm vào giỏ hàng.");
      return;
    }
    addItem(product, selectedSize, selectedColor, quantity);
    setMessage(`${product.name}, size ${selectedSize} đã được thêm vào giỏ hàng.`);
  };

  return (
    <div className="product-detail-layout">
      <section className="product-gallery" aria-label="Ảnh sản phẩm">
        <div className="gallery-main"><ProductMedia index={product.imageIndex} alt={`${product.name}, màu ${selectedColor}, nhìn ngang`} /><span className="gallery-index">1 / 3</span></div>
        <div className="gallery-thumbs" aria-label="Chọn ảnh"><button aria-label="Ảnh nhìn ngang" data-active="true"><ProductMedia index={product.imageIndex} alt="" /></button><button aria-label="Ảnh chi tiết vật liệu"><ProductMedia index={product.imageIndex} alt="" /></button><button aria-label="Ảnh chi tiết đế"><ProductMedia index={product.imageIndex} alt="" /></button></div>
      </section>

      <section className="product-info" aria-labelledby="product-name">
        <p className="technical-label">{product.category} / {product.gender}</p>
        <h1 id="product-name">{product.name}</h1>
        <div className="detail-price"><span className="price">{formatPrice(product.price)}</span>{product.oldPrice && <span className="old-price">{formatPrice(product.oldPrice)}</span>}{product.oldPrice && <span className="discount-label">-{Math.round((1 - product.price / product.oldPrice) * 100)}%</span>}</div>
        <p className="body-copy">{product.description}</p>

        <div className="variant-group">
          <div className="variant-head"><strong>Màu sắc</strong><span>{selectedColor}</span></div>
          <div className="color-options">{product.colors.map((color) => <button type="button" key={color.name} aria-label={`Chọn màu ${color.name}`} aria-pressed={selectedColor === color.name} onClick={() => setSelectedColor(color.name)}><span style={{ background: color.value }} />{selectedColor === color.name && <Check size={13} aria-hidden="true" />}</button>)}</div>
        </div>

        <div className="variant-group">
          <div className="variant-head"><strong>Chọn size</strong><button className="size-guide"><Ruler size={16} aria-hidden="true" /> Hướng dẫn size</button></div>
          <div className="size-options">{product.sizes.map((size) => { const disabled = product.unavailableSizes.includes(size); return <button type="button" key={size} disabled={disabled} aria-label={disabled ? `Size ${size} đã hết hàng` : `Chọn size ${size}`} aria-pressed={selectedSize === size} onClick={() => { setSelectedSize(size); setMessage(""); }}>{size}</button>; })}</div>
        </div>

        <div className="purchase-row">
          <div className="quantity-control" aria-label="Số lượng"><button aria-label="Giảm số lượng" onClick={() => setQuantity((value) => Math.max(1, value - 1))} disabled={quantity === 1}><Minus size={17} aria-hidden="true" /></button><output aria-live="polite">{quantity}</output><button aria-label="Tăng số lượng" onClick={() => setQuantity((value) => Math.min(product.stock, value + 1))} disabled={quantity === product.stock}><Plus size={17} aria-hidden="true" /></button></div>
          <span className="stock-note">Còn {product.stock} sản phẩm</span>
        </div>
        <div className="purchase-actions"><Button variant="cobalt" size="lg" onClick={handleAdd}><ShoppingBag size={19} aria-hidden="true" /> Thêm vào giỏ hàng</Button><Button variant="outline" size="lg" onClick={() => setLiked((value) => !value)} aria-pressed={liked}><Heart size={19} fill={liked ? "currentColor" : "none"} aria-hidden="true" /> {liked ? "Đã lưu" : "Yêu thích"}</Button></div>
        <p className={message.startsWith("Vui") ? "detail-message error" : "detail-message success"} aria-live="polite">{message}</p>

        <div className="product-accordions">
          <details open><summary>Mô tả</summary><p>{product.description}</p></details>
          <details><summary>Chất liệu</summary><p>{product.material}. Vệ sinh nhẹ bằng khăn mềm, tránh ngâm nước.</p></details>
          <details><summary>Giao hàng và đổi trả</summary><p>Miễn phí vận chuyển cho đơn từ 1.500.000đ. Hỗ trợ đổi size trong 14 ngày.</p></details>
        </div>
      </section>
    </div>
  );
}
