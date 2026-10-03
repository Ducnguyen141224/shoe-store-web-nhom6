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

        {/* 4 Editorial Cards Grid */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6 sm:gap-8">
          {bestItems.map((product, index) => {
            const isLiked = wishlist.includes(product.id);
            const isAdded = addedId === product.id;

            return (
              <article
                key={product.id}
                className="group relative bg-white border border-[#E5E7EB] rounded-2xl p-5 sm:p-6 flex flex-col justify-between transition-all duration-500 hover:shadow-xl hover:border-[#111111]/30"
              >
                {/* Editorial Index Number & Wishlist */}
                <div className="flex items-center justify-between font-mono text-xs text-[#737985] mb-2">
                  <span className="font-bold text-sm text-[#111111]">0{index + 1}</span>
                  <button
                    type="button"
                    onClick={(e) => toggleWishlist(product.id, e)}
                    className={`w-8 h-8 rounded-full flex items-center justify-center transition-all ${
                      isLiked
                        ? "text-red-500 scale-110"
                        : "text-gray-400 hover:text-red-500 opacity-60 group-hover:opacity-100"
                    }`}
                    aria-label="Lưu vào yêu thích"
                  >
                    <Heart size={18} fill={isLiked ? "currentColor" : "none"} />
                  </button>
                </div>

                {/* Studio Product Photography */}
                <Link
                  to={`/san-pham/${product.slug}`}
                  className="relative w-full aspect-square bg-[#F4F5F7] rounded-xl overflow-hidden flex items-center justify-center p-4 my-3"
                  aria-label={`Chi tiết ${product.name}`}
                >
                  <img
                    src={product.imageUrl}
                    alt={product.name}
                    className="w-full h-full object-contain mix-blend-multiply transition-transform duration-700 ease-out group-hover:scale-106 group-hover:-rotate-1"
                    loading="lazy"
                    decoding="async"
                    fetchPriority="low"
                  />
                </Link>

                {/* Info & Micro CTA */}
                <div className="space-y-3 pt-2">
                  <div>
                    <span className="text-[11px] font-mono uppercase tracking-wider text-[#737985]">
                      {product.category} • {product.gender}
                    </span>
                    <h3 className="text-base sm:text-lg font-bold text-[#111111] group-hover:text-[#1746E0] transition-colors line-clamp-1">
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

                  {/* Actions */}
                  <div className="flex items-center gap-2 pt-2 border-t border-[#E5E7EB]">
                    <button
                      type="button"
                      onClick={(e) => handleQuickAdd(product, e)}
                      style={{ color: "#ffffff" }}
                      className={`flex-1 py-2.5 rounded-lg font-mono text-xs uppercase tracking-wider flex items-center justify-center gap-1.5 transition-all duration-300 font-bold ${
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
