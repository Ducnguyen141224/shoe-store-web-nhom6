import { Check, Heart, Plus } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { useCart } from "@/components/store/cart-context";
import { ProductMedia } from "@/components/store/product-media";
import { formatPrice } from "@/lib/format";
import { useWishlist } from "@/services/wishlist";
import type { Product } from "@/types/product";
import { productDetailForColor } from "@/services/catalog";
import { apiAsset } from "@/services/http";
import { imagesForColor, initialColorName } from "@/lib/product-images";

const badgeLabels = { new: "Mới", bestseller: "Bán chạy", sale: "Giảm giá", standard: "" };

export function ProductCard({ product }: { product: Product }) {
  const wishes = useWishlist();
  const liked = wishes.data?.some(p => String(p.id) === String(product.id)) ?? false;
  const [message, setMessage] = useState("");
  const [likePopping, setLikePopping] = useState(false);
  const [addedSize, setAddedSize] = useState<number | null>(null);
  const [chosenColor, setChosenColor] = useState<string | null>(null);
  const selectedColor = chosenColor && product.colors.some(color => color.name === chosenColor) ? chosenColor : initialColorName(product);
  const selectedColorIndex = product.colors.findIndex(color => color.name === selectedColor);
  const colorId = product.variants?.find(variant => variant.color.name === selectedColor)?.color.id;
  const colorImages = useQuery({ queryKey: ["catalog", "gallery", product.id, colorId],
    enabled: !!product.api && colorId != null && colorId !== product.selectedColorId,
    queryFn: () => productDetailForColor(product.id, colorId!), staleTime: 30000 });
  const gallery = colorId === product.selectedColorId ? product.gallery : colorImages.data?.gallery;
  const selectedImage = imagesForColor(gallery, colorId)[0];
  const [tilt, setTilt] = useState({ x: 0, y: 0, glareX: 50, glareY: 50, isHovered: false });
  const addedTimer = useRef<number | null>(null);
  const likeTimer = useRef<number | null>(null);
  const { addItem, pending, loading } = useCart();

  const availableSizes = product.sizes.filter(s => product.variants?.some(v => v.color.name === product.colors[selectedColorIndex]?.name && Number(v.size.label) === s && v.available));
  const firstSize = availableSizes[0] ?? product.sizes[0];

  useEffect(() => () => {
    if (addedTimer.current) window.clearTimeout(addedTimer.current);
    if (likeTimer.current) window.clearTimeout(likeTimer.current);
  }, []);

  const handleMouseMove = (e: React.MouseEvent<HTMLDivElement>) => {
    const rect = e.currentTarget.getBoundingClientRect();
    const x = e.clientX - rect.left;
    const y = e.clientY - rect.top;
    const centerX = rect.width / 2;
    const centerY = rect.height / 2;
    const rotateX = ((y - centerY) / centerY) * -6;
    const rotateY = ((x - centerX) / centerX) * 6;
    const glareX = (x / rect.width) * 100;
    const glareY = (y / rect.height) * 100;
    setTilt({ x: rotateX, y: rotateY, glareX, glareY, isHovered: true });
  };

  const handleMouseLeave = () => {
    setTilt({ x: 0, y: 0, glareX: 50, glareY: 50, isHovered: false });
  };

  const handleLikeClick = async (e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    try { await wishes.toggle({ id: product.id, add: !liked }); setMessage(liked ? "Đã bỏ yêu thích." : "Đã lưu yêu thích."); }
    catch (error) { setMessage((error as Error).message); return; }
    setLikePopping(true);
    if (likeTimer.current) window.clearTimeout(likeTimer.current);
    likeTimer.current = window.setTimeout(() => setLikePopping(false), 450);
  };

  const handleQuickAddSize = async (size: number, e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    const activeColor = product.colors[selectedColorIndex]?.name ?? product.colors[0]?.name;
    try { await addItem(product, size, activeColor); setMessage("Đã thêm vào giỏ hàng."); }
    catch (error) { setMessage((error as Error).message); return; }
    setAddedSize(size);
    if (addedTimer.current) window.clearTimeout(addedTimer.current);
    addedTimer.current = window.setTimeout(() => setAddedSize(null), 1600);
  };

  return (
    <div
      className="tilt-card-container w-full"
      style={{ perspective: "1000px" }}
      onMouseMove={handleMouseMove}
      onMouseLeave={handleMouseLeave}
    >
      <article
        className="product-card group relative bg-white rounded-2xl p-3 sm:p-4 border border-gray-100 shadow-sm hover:shadow-xl transition-all duration-300"
        style={{
          transform: tilt.isHovered
            ? `rotateX(${tilt.x.toFixed(2)}deg) rotateY(${tilt.y.toFixed(2)}deg) translateY(-4px)`
            : "rotateX(0deg) rotateY(0deg) translateY(0px)",
          transformStyle: "preserve-3d",
          willChange: "transform",
        }}
      >
        {/* Badge */}
        {badgeLabels[product.status] && (
          <span className="product-badge absolute top-3 left-3 z-10 bg-black text-white text-[10px] font-bold px-2 py-0.5 rounded tracking-wider uppercase">
            {badgeLabels[product.status]}
          </span>
        )}

        {/* Wishlist Button with Heart Pop Animation */}
        <button
          className={`icon-button wish-button absolute top-3 right-3 z-20 w-8 h-8 rounded-full bg-white/90 backdrop-blur-sm flex items-center justify-center shadow-sm transition-all duration-300 ${
            liked ? "text-red-500" : "text-gray-600 hover:text-red-500"
          } ${likePopping ? "scale-140 rotate-12" : "hover:scale-110 active:scale-90"}`}
          data-active={liked}
          disabled={wishes.pending}
          aria-label={liked ? `Bỏ ${product.name} khỏi yêu thích` : `Thêm ${product.name} vào yêu thích`}
          onClick={handleLikeClick}
          type="button"
        >
          <Heart size={18} fill={liked ? "currentColor" : "none"} strokeWidth={liked ? 2.5 : 2} aria-hidden="true" />
        </button>

        {/* Product Image Link Container */}
        <div className="relative w-full aspect-square bg-[#F4F4F6] rounded-xl overflow-hidden flex items-center justify-center p-3 mb-3">
          <Link
            to={`/san-pham/${product.slug}`}
            className="w-full h-full flex items-center justify-center product-image-link"
            aria-label={`Xem chi tiết ${product.name}`}
          >
            {(!product.api || selectedImage) ? <ProductMedia
              index={selectedImage?.spriteIndex ?? product.imageIndex}
              src={selectedImage ? apiAsset(selectedImage.url) : product.imageUrl}
              alt={`${product.name}, màu ${selectedColor || "chưa chọn"}`}
              className="group-hover:scale-108 group-hover:-rotate-1"
            /> : <p role="status" className="px-3 text-center text-xs text-black/60">{colorImages.isFetching ? "Đang tải ảnh màu…" : colorImages.isError ? "Chưa tải được ảnh cho màu này." : `Chưa có ảnh cho màu ${selectedColor || "đã chọn"}.`}</p>}
          </Link>

          {/* Glare Glass Reflection on 3D Tilt */}
          {tilt.isHovered && (
            <div
              className="absolute inset-0 pointer-events-none rounded-xl transition-opacity duration-200"
              style={{
                background: `radial-gradient(circle at ${tilt.glareX}% ${tilt.glareY}%, rgba(255,255,255,0.4) 0%, rgba(255,255,255,0) 65%)`,
              }}
            />
          )}

          {/* Quick Size Selector Drawer on Hover */}
          <div className="absolute inset-x-2 bottom-2 translate-y-full opacity-0 group-hover:translate-y-0 group-hover:opacity-100 transition-all duration-300 ease-out bg-white/95 backdrop-blur-md rounded-xl p-2 shadow-lg border border-gray-100 flex flex-col gap-1 z-20">
            <span className="text-[10px] font-semibold text-gray-500 uppercase tracking-wider text-center">
              Chọn size nhanh
            </span>
            <div className="flex items-center justify-center gap-1 flex-wrap text-xs font-semibold">
              {product.sizes.slice(0, 6).map((size) => {
                const isUnavailable = !availableSizes.includes(size);
                const isJustAdded = addedSize === size;
                return (
                  <button
                    key={size}
                    disabled={isUnavailable || pending || loading}
                    onClick={(e) => handleQuickAddSize(size, e)}
                    className={`size-btn min-w-[26px] h-6 px-1 text-[11px] rounded border transition-colors flex items-center justify-center ${
                      isJustAdded
                        ? "bg-emerald-600 border-emerald-600 text-white"
                        : isUnavailable
                        ? "border-gray-200 text-gray-300 cursor-not-allowed line-through"
                        : "border-gray-200 text-gray-800 hover:border-black hover:bg-black hover:text-white"
                    }`}
                    title={isUnavailable ? `Size ${size} tạm hết hàng` : `Chọn size ${size}`}
                  >
                    {isJustAdded ? <Check size={12} /> : size}
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        {/* Color Switcher Dots */}
        <div className="flex items-center gap-1.5 mb-2 px-1">
          {product.colors.map((color, idx) => (
            <button
              key={color.name}
              type="button"
              onClick={(e) => {
                e.preventDefault();
                e.stopPropagation();
                setChosenColor(color.name);
              }}
              aria-label={`Chọn màu ${color.name}`} aria-pressed={selectedColorIndex === idx}
              className={`w-3.5 h-3.5 rounded-full transition-transform hover:scale-125 border ${
                selectedColorIndex === idx ? "ring-2 ring-blue-600 ring-offset-2 scale-110" : "border-gray-300"
              }`}
              style={{ backgroundColor: color.value }}
              title={color.name}
            />
          ))}
          <span className="text-[11px] text-gray-400 ml-1 font-mono">
            {product.colors[selectedColorIndex]?.name}
          </span>
        </div>

        {/* Product Details */}
        <div className="product-card-info space-y-1 px-1">
          <Link
            to={`/san-pham/${product.slug}`}
            className="product-card-title font-bold text-sm sm:text-base text-gray-900 group-hover:text-blue-600 transition-colors line-clamp-1 block"
          >
            {product.name}
          </Link>
          <div className="product-meta text-xs text-gray-500 line-clamp-1">
            {product.category} · {product.gender}
          </div>
          <div className="product-prices flex items-center justify-between pt-1">
            <div className="flex items-center gap-2">
              <span className="price font-bold text-sm text-gray-900">{formatPrice(product.price)}</span>
              {product.oldPrice != null && product.oldPrice > product.price && (
                <span className="old-price text-xs text-gray-400 line-through">
                  {formatPrice(product.oldPrice)}
                </span>
              )}
            </div>
            {product.oldPrice != null && product.oldPrice > product.price && (
              <span className="text-[10px] font-mono font-bold text-emerald-600 bg-emerald-50 px-1.5 py-0.5 rounded">
                -{Math.round(((product.oldPrice - product.price) / product.oldPrice) * 100)}%
              </span>
            )}
          </div>

          <Button
            variant="outline"
            size="sm"
            className="quick-add w-full mt-2 h-8 text-xs font-semibold"
            data-added={addedSize !== null}
            disabled={pending || loading || !availableSizes.length}
            onClick={(e) => handleQuickAddSize(firstSize, e)}
            aria-live="polite"
          >
            {addedSize !== null ? (
              <>
                <Check size={14} className="mr-1 text-emerald-600" aria-hidden="true" /> Đã thêm (Size {addedSize})
              </>
            ) : (
              <>
                <Plus size={14} className="mr-1" aria-hidden="true" /> Thêm nhanh
              </>
            )}
          </Button>
          <p className="text-xs mt-2" role="status">{message}</p>
        </div>
      </article>
    </div>
  );
}
