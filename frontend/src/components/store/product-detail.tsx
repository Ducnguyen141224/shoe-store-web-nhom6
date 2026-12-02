import { Check, Heart, MessageCircle, Minus, Plus, ShoppingBag } from "lucide-react";
import { useCallback, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { useAuth } from "@/components/store/auth-provider";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";
import { ActionNotice } from "@/components/ui/action-notice";
import { formatPrice } from "@/lib/format";
import { useWishlist } from "@/services/wishlist";
import { apiAsset } from "@/services/http";
import { openSupportChatWithProduct } from "@/services/support-chat";
import { productDetailForColor } from "@/services/catalog";
import type { Product } from "@/types/product";
import { imagesForColor, initialColorName } from "@/lib/product-images";

export function ProductDetail({ product }: { product: Product }) {
  const { user } = useAuth();
  const [selectedColor, setSelectedColor] = useState(() => initialColorName(product));
  const [selectedSize, setSelectedSize] = useState<number | null>(null);
  const [imageIndex, setImageIndex] = useState(0);
  const [quantity, setQuantity] = useState(1);
  const [message, setMessage] = useState("");
  const [messageError, setMessageError] = useState(false);
  const [notice, setNotice] = useState<{ id: number; message: string; type: "error" | "success" } | null>(null);
  const noticeId = useRef(0);
  const dismissNotice = useCallback(() => setNotice(null), []);
  const colorOptions = useRef<HTMLDivElement>(null);
  const sizeOptions = useRef<HTMLDivElement>(null);
  const wishes = useWishlist();
  const liked = wishes.data?.some(p => String(p.id) === String(product.id)) ?? false;
  const { addItem, pending, loading } = useCart();
  const colorId = product.variants?.find(v => v.color.name === selectedColor)?.color.id;
  const colorImages = useQuery({ queryKey: ["catalog", "gallery", product.id, colorId], enabled: !!colorId,
    queryFn: () => productDetailForColor(product.id, colorId!), staleTime: 30000 });
  const variant = product.variants?.find(v => v.color.name === selectedColor && Number(v.size.label) === selectedSize);
  const stock = variant?.available ? variant.availableQuantity : 0;
  const gallery = imagesForColor(colorImages.data?.gallery ?? product.gallery, colorId);
  const image = gallery[imageIndex] ?? gallery[0];
  const notify = (text: string, type: "error" | "success") => {
    setMessageError(type === "error"); setMessage(text);
    setNotice({ id: ++noticeId.current, message: text, type });
  };
  const reportError = (text: string) => notify(text, "error");
  const add = async () => {
    if (!product.variants?.some(v => v.available && v.availableQuantity > 0)) {
      reportError("Sản phẩm hiện đã hết hàng."); return;
    }
    if (!selectedColor || !product.colors.some(color => color.name === selectedColor)) {
      reportError("Vui lòng chọn màu sắc trước khi thêm vào giỏ hàng.");
      colorOptions.current?.focus(); return;
    }
    if (!product.variants.some(v => v.color.name === selectedColor && v.available && v.availableQuantity > 0)) {
      reportError(`Màu ${selectedColor} hiện đã hết hàng. Vui lòng chọn màu khác.`); return;
    }
    if (selectedSize === null) {
      reportError("Vui lòng chọn size trước khi thêm vào giỏ hàng.");
      sizeOptions.current?.focus(); return;
    }
    if (!stock) { reportError("Màu và size đã chọn hiện đã hết hàng. Vui lòng chọn lại."); return; }
    if (quantity > stock) { reportError(`Chỉ còn ${stock} sản phẩm cho màu và size đã chọn. Vui lòng giảm số lượng.`); return; }
    try {
      await addItem(product, selectedSize, selectedColor, quantity);
      notify("Đã thêm vào giỏ hàng.", "success");
    }
    catch (error) { reportError((error as Error).message); }
  };
  const like = async () => {
    try { await wishes.toggle({ id: product.id, add: !liked }); notify(liked ? "Đã bỏ yêu thích." : "Đã lưu yêu thích.", "success"); }
    catch (error) { reportError((error as Error).message); }
  };
  return <>
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={dismissNotice} />}
    <div className="product-detail-layout">
      <section className="product-gallery" aria-label="Ảnh sản phẩm">
        {colorImages.error && <p role="alert">{colorImages.error.message}</p>}
        <div className="gallery-main">{(!product.api || image) ? <ProductMedia index={image?.spriteIndex ?? product.imageIndex} src={image ? apiAsset(image.url) : product.imageUrl} alt={`${image?.altText || product.name}, màu ${selectedColor}`} />
          : <p role="status" className="px-4 text-center text-sm text-black/60">{colorImages.isFetching ? "Đang tải ảnh màu…" : `Chưa có ảnh cho màu ${selectedColor}.`}</p>}
          <span className="gallery-index">{gallery.length ? Math.min(imageIndex + 1, gallery.length) : 0} / {gallery.length}</span></div>
        <div className="gallery-thumbs" aria-label="Chọn ảnh">{gallery.map((photo, index) => <button key={photo.id} aria-label={`Ảnh ${index + 1}`} aria-pressed={index === imageIndex} data-active={index === imageIndex} onClick={() => setImageIndex(index)}>
          <ProductMedia index={photo.spriteIndex ?? 0} src={apiAsset(photo.url)} alt={photo.altText} /></button>)}</div>
      </section>
      <section className="product-info" aria-labelledby="product-name">
        <p className="technical-label">{product.category} / {product.gender}</p>
        <h1 id="product-name">{product.name}</h1>
        <div className="detail-price"><span className="price">{formatPrice(variant?.unitPrice ?? product.price)}</span>{product.oldPrice && <span className="old-price">{formatPrice(product.oldPrice)}</span>}</div>
        <p className="body-copy">{product.description}</p>
        <div className="variant-group">
          <div className="variant-head"><strong>Màu sắc</strong><span>{selectedColor || "Chưa có biến thể"}</span></div>
          <div className="color-options" ref={colorOptions} tabIndex={-1} role="group" aria-label="Chọn màu sắc" aria-describedby={messageError ? "product-purchase-message" : undefined}>{product.colors.map(color => <button type="button" key={color.name} aria-label={`Chọn màu ${color.name}`} aria-pressed={selectedColor === color.name}
            onClick={() => { setSelectedColor(color.name); setSelectedSize(null); setQuantity(1); setImageIndex(0); setMessage(""); dismissNotice(); }}>
            <span style={{ background: color.value }} />{selectedColor === color.name && <Check size={13} aria-hidden="true" />}</button>)}</div>
        </div>
        <div className="variant-group">
          <div className="variant-head"><strong>Chọn size</strong></div>
          <div className="size-options" ref={sizeOptions} tabIndex={-1} role="group" aria-label="Chọn size" aria-describedby={messageError ? "product-purchase-message" : undefined}>{product.sizes.map(size => {
            const available = product.variants?.some(v => v.color.name === selectedColor && Number(v.size.label) === size && v.available);
            return <button type="button" key={size} disabled={!available} aria-label={`Size ${size}${available ? "" : " đã hết hàng"}`} aria-pressed={selectedSize === size}
              onClick={() => { setSelectedSize(size); setQuantity(1); setMessage(""); dismissNotice(); }}>{size}</button>;
          })}</div>
        </div>
        <div className="purchase-row">
          <div className="quantity-control" aria-label="Số lượng">
            <button aria-label="Giảm số lượng" onClick={() => setQuantity(v => Math.max(1, v - 1))} disabled={quantity === 1}><Minus size={17} /></button>
            <output aria-live="polite">{quantity}</output>
            <button aria-label="Tăng số lượng" onClick={() => setQuantity(v => Math.min(stock, v + 1))} disabled={quantity >= stock}><Plus size={17} /></button>
          </div><span className="stock-note">{selectedSize ? `Còn ${stock} sản phẩm cho lựa chọn này` : "Chọn màu và size để xem tồn kho"}</span>
        </div>
        <div className="purchase-actions">
          <Button variant="cobalt" size="lg" onClick={() => void add()} disabled={pending || loading} aria-describedby="product-purchase-message"><ShoppingBag size={19} /> {pending ? "Đang thêm…" : "Thêm vào giỏ hàng"}</Button>
          <Button variant="outline" size="lg" onClick={() => void like()} disabled={wishes.pending} aria-pressed={liked}><Heart size={19} fill={liked ? "currentColor" : "none"} /> {liked ? "Đã lưu" : "Yêu thích"}</Button>
        </div>
        {user?.role !== "ADMIN" && (
          <div className="mt-2.5">
            <Button
              type="button"
              variant="outline"
              size="lg"
              className="w-full"
              onClick={() => openSupportChatWithProduct({
                id: Number(product.id),
                name: product.name,
                slug: product.slug,
                price: Number(variant?.unitPrice ?? product.price),
                imageUrl: image ? apiAsset(image.url) : product.imageUrl,
              })}
            >
              <MessageCircle size={18} aria-hidden="true" /> Hỏi chủ shop về đôi này
            </Button>
          </div>
        )}
        <p id="product-purchase-message" className="detail-message" style={messageError ? { color: "var(--danger)", fontWeight: 700 } : undefined}>{message}</p>
        <div className="product-accordions">
          <details open><summary>Mô tả</summary><p>{product.description}</p></details>
          <details><summary>Chất liệu</summary><p>{product.material}</p></details>
          <details><summary>Giao hàng và đổi trả</summary><p>Miễn phí giao hàng cho đơn đủ điều kiện. Hỗ trợ đổi size/màu và trả hàng trong vòng 14 ngày từ khi đơn hoàn thành.</p></details>
        </div>
      </section>
    </div>
  </>;
}
