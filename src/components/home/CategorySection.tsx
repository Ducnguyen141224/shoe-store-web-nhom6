import React from "react";
import { Link } from "react-router-dom";
import { ArrowRight } from "lucide-react";

const editorialCategories = [
  {
    title: "GIÀY NAM",
    subtitle: "Sức mạnh & Phom dáng kiến trúc đương đại",
    tag: "01 // BỘ SƯU TẬP",
    href: "/san-pham?gioi-tinh=nam",
    image:
      "https://images.unsplash.com/photo-1552346154-21d32810aba3?auto=format&fit=crop&w=1000&q=85",
  },
  {
    title: "GIÀY NỮ",
    subtitle: "Thanh thoát & Nhịp sống đô thị hiện đại",
    tag: "02 // BỘ SƯU TẬP",
    href: "/san-pham?gioi-tinh=nu",
    image:
      "https://images.unsplash.com/photo-1595950653106-6c9ebd614d3a?auto=format&fit=crop&w=1000&q=85",
  },
  {
    title: "CHẠY BỘ",
    subtitle: "Vận tốc & Đệm phản hồi Nitro-Air",
    tag: "03 // HIỆU NĂNG CAO",
    href: "/san-pham?danh-muc=chay-bo",
    image:
      "https://images.unsplash.com/photo-1460353581641-37baddab0fa2?auto=format&fit=crop&w=1000&q=85",
  },
  {
    title: "THỜI TRANG",
    subtitle: "Tối giản & Đậm cá tính thời trang đường phố",
    tag: "04 // PHONG CÁCH PHỐ",
    href: "/san-pham?danh-muc=thoi-trang",
    image:
      "https://images.unsplash.com/photo-1556906781-9a412961c28c?auto=format&fit=crop&w=1000&q=85",
  },
];

export function CategorySection() {
  return (
    <section className="py-20 sm:py-28 bg-white text-[#111111] border-b border-[#E5E7EB]" id="category-section">
      <div className="max-w-[1720px] mx-auto px-6 sm:px-12">
        {/* Section Header */}
        <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-10 sm:mb-14 border-b border-[#E5E7EB] pb-6">
          <div>
            <span className="text-xs font-mono uppercase tracking-[0.2em] text-[#737985] block mb-2">
              CHƯƠNG 04 // DANH MỤC NỔI BẬT
            </span>
            <h2 className="text-3xl sm:text-5xl md:text-6xl font-black uppercase tracking-[-0.03em] text-[#111111]">
              MUA SẮM THEO DANH MỤC
            </h2>
          </div>
          <span className="text-xs font-mono text-[#737985] tracking-widest uppercase">
            CHẾ TÁC CHO TỪNG NHỊP ĐỘ
          </span>
        </div>

        {/* 4 Portrait Vertical Editorial Cards (Khung dọc hiện đại) */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-5 sm:gap-6">
          {editorialCategories.map((cat) => (
            <Link
              key={cat.title}
              to={cat.href}
              className="group relative h-[520px] sm:h-[580px] lg:h-[620px] rounded-2xl sm:rounded-3xl overflow-hidden bg-neutral-900 p-6 sm:p-8 flex flex-col justify-between border border-[#E5E7EB] shadow-md transition-all duration-700 hover:border-[#111111]/30 hover:shadow-2xl will-change-transform"
            >
              {/* Authentic Real Photography with Zoom Effect */}
              <img
                src={cat.image}
                alt={cat.title}
                className="absolute inset-0 w-full h-full object-cover object-center filter brightness-[0.82] transition-transform duration-1000 ease-out group-hover:scale-108 group-hover:brightness-90"
                loading="lazy"
              />

              {/* Gradient Dark Overlay */}
              <div className="absolute inset-0 bg-gradient-to-t from-black/92 via-black/35 to-black/15 transition-opacity duration-500" />

              {/* Top Tag & Indicator */}
              <div className="relative z-10 font-mono text-[11px] tracking-widest text-white/80 uppercase flex items-center justify-between">
                <span>{cat.tag}</span>
                <span className="opacity-0 group-hover:opacity-100 transition-opacity duration-300 text-[10px] bg-white/20 backdrop-blur-sm px-2.5 py-1 rounded-full text-white">
                  KHÁM PHÁ
                </span>
              </div>

              {/* Bottom Content & Arrow Animation */}
              <div className="relative z-10 space-y-2 transform transition-transform duration-500 group-hover:-translate-y-1">
                <h3 className="text-3xl sm:text-4xl lg:text-3xl xl:text-4xl font-black uppercase tracking-tight text-white leading-tight">
                  {cat.title}
                </h3>
                <p className="text-xs sm:text-[13px] text-white/75 font-normal line-clamp-2 leading-relaxed">
                  {cat.subtitle}
                </p>

                <div className="pt-3 flex items-center gap-2.5 font-mono text-xs uppercase tracking-widest text-white font-bold group-hover:text-emerald-400 transition-colors">
                  <span>Xem bộ sưu tập</span>
                  <ArrowRight
                    size={15}
                    className="transition-transform duration-500 group-hover:translate-x-2 text-white group-hover:text-emerald-400"
                  />
                </div>
              </div>
            </Link>
          ))}
        </div>
      </div>
    </section>
  );
}
