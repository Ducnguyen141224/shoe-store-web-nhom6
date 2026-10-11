import React, { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { Heart, Plus, Check } from "lucide-react";
import { products, formatPrice } from "@/data/products";
import { useCart } from "@/components/store/cart-context";
import type { Product } from "@/types/product";

export function BestSellers() {
  const [wishlist, setWishlist] = useState<number[]>([]);
  const [addedId, setAddedId] = useState<number | null>(null);
  const addedTimerRef = useRef<number | null>(null);
  const { addItem } = useCart();

  useEffect(() => () => {
    if (addedTimerRef.current) window.clearTimeout(addedTimerRef.current);
  }, []);

  const bestItems = products
    .filter((p) => p.status === "bestseller")
    .concat(products.slice(4, 6))
    .slice(0, 4);

  const toggleWishlist = (id: number, e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setWishlist((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const handleQuickAdd = (product: Product, e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    const size = product.sizes.find((s) => !product.unavailableSizes.includes(s)) ?? product.sizes[0];
    addItem(product, size, product.colors[0]?.name ?? "Mặc định");
    setAddedId(product.id);
    if (addedTimerRef.current) window.clearTimeout(addedTimerRef.current);
    addedTimerRef.current = window.setTimeout(() => setAddedId(null), 1500);
  };

  return (
    <section className="py-20 sm:py-28 bg-[#F8F9FA] text-[#111111] border-b border-[#E5E7EB]" id="bestsellers-section">
      <div className="max-w-[1720px] mx-auto px-6 sm:px-12">
        {/* Section Header */}
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-6 mb-12 sm:mb-16 border-b border-[#E5E7EB] pb-6">
          <div>
            <span className="text-xs font-mono uppercase tracking-[0.2em] text-[#737985] block mb-2">
              CHƯƠNG 03 // SẢN PHẨM BÁN CHẠY
            </span>
            <h2 className="text-3xl sm:text-5xl md:text-6xl font-black uppercase tracking-[-0.03em] text-[#111111]">
              SẢN PHẨM BÁN CHẠY NHẤT
            </h2>
          </div>
          <p className="text-xs sm:text-sm font-mono text-[#555A63] max-w-sm">
            Những phom giày được ưa chuộng nhất tuần này bởi cộng đồng vận động viên và tín đồ thời trang.
          </p>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-[1.35fr_repeat(3,1fr)] gap-px overflow-hidden border-y border-[#D9DCE1] bg-[#D9DCE1]">
          {bestItems.map((product, index) => {
            const isLiked = wishlist.includes(product.id);
            const isAdded = addedId === product.id;

            return (
              <article
                key={product.id}
                className="group relative flex min-w-0 flex-col justify-between bg-[#F8F9FA] px-4 py-5 transition-colors duration-500 hover:bg-white sm:px-5 sm:py-6 lg:min-h-[560px]"
              >
                {/* Editorial Index Number & Wishlist */}
                <div className="flex items-center justify-between font-mono text-xs text-[#737985] mb-2">
                  <span className="font-bold text-sm text-[#111111]">0{index + 1}</span>
                  <button
                    type="button"
                    onClick={(e) => toggleWishlist(product.id, e)}
                    className={`flex h-9 w-9 items-center justify-center border border-transparent transition-all focus-visible:border-[#1746E0] focus-visible:outline-none ${
                      isLiked
                        ? "text-red-500 scale-110"
                        : "text-gray-400 hover:text-red-500 opacity-60 group-hover:opacity-100"
                    }`}
                    aria-label="Lưu vào yêu thích"
                  >
                    <Heart size={18} fill={isLiked ? "currentColor" : "none"} />
                  </button>
                </div>

                <Link
                  to={`/san-pham/${product.slug}`}
                  className={`relative my-3 flex w-full items-center justify-center overflow-hidden bg-[#EFF1F3] p-4 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#1746E0] ${
                    index === 0 ? "aspect-[4/3] lg:aspect-auto lg:min-h-[350px]" : "aspect-square lg:min-h-[300px]"
                  }`}
                  aria-label={`Chi tiết ${product.name}`}
                >
                  <img
                    src={product.imageUrl}
                    alt={product.name}
                    className="h-full w-full object-contain mix-blend-multiply transition-transform duration-700 ease-out group-hover:scale-[1.06] group-hover:-rotate-1"
                    loading="lazy"
                    decoding="async"
                    fetchPriority="low"
                  />
                </Link>

                <div className="space-y-3 pt-2">
                  <div>
                    <span className="text-[11px] font-mono uppercase tracking-wider text-[#737985]">
                      {product.category} • {product.gender}
                    </span>
                    <h3 className={`${index === 0 ? "lg:text-2xl" : ""} line-clamp-1 text-base font-bold text-[#111111] transition-colors group-hover:text-[#1746E0] sm:text-lg`}>
                      <Link to={`/san-pham/${product.slug}`}>{product.name}</Link>
                    </h3>
                  </div>

                  <div className="flex items-center justify-between font-mono pt-1">
                    <span className="text-sm sm:text-base font-bold text-[#111111]">
                      {formatPrice(product.price)}
                    </span>
                    {product.oldPrice && (
                      <span className="text-xs text-gray-400 line-through">
                        {formatPrice(product.oldPrice)}
                      </span>
                    )}
                  </div>

                  <div className="flex items-center gap-2 pt-2 border-t border-[#E5E7EB]">
                    <button
                      type="button"
                      onClick={(e) => handleQuickAdd(product, e)}
                      style={{ color: "#ffffff" }}
                      className={`flex flex-1 items-center justify-center gap-1.5 py-2.5 font-mono text-xs font-bold uppercase tracking-wider transition-all duration-300 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#1746E0] ${
                        isAdded
                          ? "bg-emerald-600 !text-white"
                          : "bg-[#111111] !text-white hover:bg-black shadow-sm"
                      }`}
                    >
                      {isAdded ? (
                        <>
                          <Check size={14} className="text-white" />
                          <span style={{ color: "#ffffff" }}>Đã thêm</span>
                        </>
                      ) : (
                        <>
                          <Plus size={14} className="text-white" />
                          <span style={{ color: "#ffffff" }}>Thêm nhanh</span>
                        </>
                      )}
                    </button>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      </div>
    </section>
  );
}
