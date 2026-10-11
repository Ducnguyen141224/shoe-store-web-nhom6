import React, { useState } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, ArrowUpRight, Plus, Check } from "lucide-react";
import { products, formatPrice } from "@/data/products";
import { useCart } from "@/components/store/cart-context";
import type { Product } from "@/types/product";

export function NewCollection() {
  const [addedId, setAddedId] = useState<number | null>(null);
  const { addItem } = useCart();

  // Show 4 products on desktop using existing product data
  const collectionProducts = products.slice(0, 4);

  const handleQuickAdd = (product: Product, e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();
    const size =
      product.sizes.find((s) => !product.unavailableSizes.includes(s)) ??
      product.sizes[0];
    addItem(product, size, product.colors[0]?.name ?? "Mặc định");
    setAddedId(product.id);
    setTimeout(() => setAddedId(null), 1500);
  };

  return (
    <section
      id="collection-section"
      className="relative w-full bg-[#111111] text-[#F4F2EC] py-20 sm:py-28 lg:py-32 px-6 sm:px-12 lg:px-16 overflow-hidden border-t border-[#262626]"
      aria-label="New Collection"
    >
      <div className="max-w-[1720px] mx-auto w-full">
        {/* Section Header */}
        <div className="flex flex-col md:flex-row md:items-end justify-between gap-6 mb-12 sm:mb-16 border-b border-[#262626] pb-8">
          <div>
            <span className="text-xs font-mono uppercase tracking-[0.25em] text-[#8E8E93] block mb-3">
              NEW COLLECTION
            </span>
            <h2 className="text-3xl sm:text-5xl lg:text-6xl font-black uppercase tracking-[-0.035em] leading-[1.0] text-[#F4F2EC]">
              NHỮNG ĐÔI GIÀY
              <br />
              CHO NHỊP SỐNG MỚI.
            </h2>
          </div>

          <div className="flex items-center gap-6">
            <p className="text-xs sm:text-sm text-[#A1A1AA] max-w-sm font-mono leading-relaxed">
              Tuyển tập những phom giày chủ lực kết hợp vật liệu kỹ thuật cùng ngôn ngữ thiết kế tối giản hiện đại.
            </p>
            <Link
              to="/san-pham?sap-xep=moi"
              className="hidden sm:inline-flex items-center gap-2 text-xs font-mono uppercase tracking-widest text-[#F4F2EC] border-b border-[#F4F2EC] pb-1 hover:text-[#8E8E93] hover:border-[#8E8E93] transition-colors shrink-0"
            >
              <span>XEM TẤT CẢ ({products.length})</span>
              <ArrowRight size={14} />
            </Link>
          </div>
        </div>

        {/* 4 Products Responsive Layout:
            - Desktop: 4-Column Editorial Grid (No scroll-jacking!)
            - Mobile: Smooth Touch Swipe Carousel with Snap */}
        <div className="flex sm:grid sm:grid-cols-2 lg:grid-cols-4 gap-5 sm:gap-6 overflow-x-auto sm:overflow-visible snap-x snap-mandatory sm:snap-none pb-4 sm:pb-0 no-scrollbar -mx-6 px-6 sm:mx-0 sm:px-0">
          {collectionProducts.map((product, index) => {
            const isAdded = addedId === product.id;

            return (
              <div
                key={product.id}
                className="shrink-0 w-[82vw] sm:w-auto snap-center"
              >
                <article className="group relative h-full bg-[#18181A] border border-[#27272A] rounded-2xl p-5 sm:p-6 flex flex-col justify-between overflow-hidden transition-all duration-500 ease-out hover:border-white/30 hover:-translate-y-2 hover:shadow-[0_20px_35px_rgba(0,0,0,0.65)]">
                  {/* Top Card Meta */}
                  <div className="flex items-center justify-between font-mono text-xs text-[#8E8E93] mb-3">
                    <span className="tracking-widest">
                      0{index + 1} // 0{collectionProducts.length}
                    </span>
                    <span className="uppercase text-[#D4D4D8] font-medium tracking-wider text-[11px] bg-white/5 px-2.5 py-0.5 rounded-full border border-white/5">
                      {product.category}
                    </span>
                  </div>

                  {/* Product Photography Container */}
                  <div className="relative w-full aspect-[4/3] rounded-xl bg-[#202024] flex items-center justify-center p-4 my-2 overflow-hidden">
                    {/* Background Radial Glow */}
                    <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,rgba(255,255,255,0.06),transparent_70%)] pointer-events-none" />

                    <img
                      src={product.imageUrl}
                      alt={product.name}
                      className="w-full h-full object-contain filter drop-shadow-[0_16px_24px_rgba(0,0,0,0.45)] transition-transform duration-500 ease-out group-hover:scale-108 group-hover:-rotate-2"
                      loading="lazy"
                    />
                  </div>

                  {/* Product Info & Pricing */}
                  <div className="pt-3 space-y-3">
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <h3 className="text-lg sm:text-xl font-bold tracking-tight text-[#F4F2EC] group-hover:text-white transition-colors">
                          {product.name}
                        </h3>
                        <p className="text-xs text-[#8E8E93] font-mono mt-0.5">
                          {product.material.split(",")[0]} • {product.gender}
                        </p>
                      </div>
                      <div className="text-right font-mono shrink-0">
                        <div className="text-base sm:text-lg font-bold text-[#F4F2EC]">
                          {formatPrice(product.price)}
                        </div>
                        {product.oldPrice && (
                          <div className="text-xs text-[#71717A] line-through">
                            {formatPrice(product.oldPrice)}
                          </div>
                        )}
                      </div>
                    </div>

                    {/* Actions Bar */}
                    <div className="flex items-center justify-between gap-3 pt-3 border-t border-[#27272A]">
                      {/* Product Detail Link */}
                      <Link
                        to={`/san-pham/${product.slug}`}
                        className="group/link inline-flex items-center gap-1.5 text-xs font-mono uppercase tracking-wider text-[#A1A1AA] hover:text-white font-semibold transition-colors py-1"
                      >
                        <span>CHI TIẾT</span>
                        <ArrowUpRight
                          size={15}
                          className="transition-transform duration-300 group-hover/link:translate-x-0.5 group-hover/link:-translate-y-0.5"
                        />
                      </Link>

                      {/* Quick Add CTA */}
                      <button
                        type="button"
                        onClick={(e) => handleQuickAdd(product, e)}
                        className={`inline-flex items-center gap-2 px-4 py-2 rounded-full font-mono text-xs uppercase tracking-wider transition-all duration-300 font-bold focus:outline-none focus:ring-2 focus:ring-white/20 ${
                          isAdded
                            ? "bg-emerald-600 text-white"
                            : "bg-[#F4F2EC] text-[#111111] hover:bg-white hover:scale-105 shadow-sm"
                        }`}
                        aria-label={`Thêm ${product.name} vào giỏ`}
                      >
                        {isAdded ? (
                          <>
                            <Check size={14} className="text-white" />
                            <span>ĐÃ THÊM</span>
                          </>
                        ) : (
                          <>
                            <Plus size={14} />
                            <span>MUA NHANH</span>
                          </>
                        )}
                      </button>
                    </div>
                  </div>
                </article>
              </div>
            );
          })}
        </div>

        {/* Mobile View All Link */}
        <div className="mt-8 text-center sm:hidden">
          <Link
            to="/san-pham?sap-xep=moi"
            className="inline-flex items-center gap-2 text-xs font-mono uppercase tracking-widest text-[#F4F2EC] border-b border-[#F4F2EC] pb-1"
          >
            <span>XEM TẤT CẢ SẢN PHẨM ({products.length})</span>
            <ArrowRight size={14} />
          </Link>
        </div>
      </div>
    </section>
  );
}
