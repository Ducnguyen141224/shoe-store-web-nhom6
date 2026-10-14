import React, { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { ArrowRight } from "lucide-react";
import gsap from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { ShoeScene } from "@/components/three/ShoeScene";
import { useReducedMotion } from "@/hooks/useReducedMotion";

gsap.registerPlugin(ScrollTrigger);

const stagesData = [
  {
    stage: 1,
    tag: "01 // CẤU TRÚC ĐỘNG HỌC",
    title: "CHẾ TÁC CHO CHUYỂN ĐỘNG",
    desc: "Cấu trúc khí động học được tính toán tỉ mỉ, tôn trọng chuyển động sinh cơ học tự nhiên của bàn chân con người.",
  },
  {
    stage: 2,
    tag: "02 // THÂN GIÀY UPPER",
    title: "LƯỚI THOÁNG KHÍ TỐI ĐA",
    desc: "Lưới kỹ thuật đa mật độ kết hợp sợi carbon composite. Siêu nhẹ, thoáng khí và thoát nhiệt tức thì trong từng nhịp thở.",
  },
  {
    stage: 3,
    tag: "03 // ĐẾ NGOÀI & BỘ ĐỆM",
    title: "ĐỆM ÊM SIÊU NHẸ NITRO-AIR",
    desc: "Bộ đệm Nitro-Air cùng cao su bám đường UltraGrip. Hấp thụ lực va đập và hoàn trả 88% năng lượng tiếp đất.",
  },
  {
    stage: 4,
    tag: "04 // PHOM DÁNG ĐƯƠNG ĐẠI",
    title: "VỮNG VÀNG TRÊN TỪNG BƯỚC ĐI",
    desc: "Đường nét tối giản đương đại, thanh giằng ổn định mắt cá chân. Sẵn sàng từ đường chạy dài đến nhịp sống thành thị.",
  },
  {
    stage: 5,
    tag: "05 // MẪU GIÀY BIỂU TƯỢNG",
    title: "VECTOR RUN 01",
    desc: "Đỉnh cao thiết kế chuyển động mùa 2026. Trọng lượng 218g, phom unisex.",
    price: "1.490.000₫",
    slug: "vector-run-01",
  },
];

export function ShoeStory() {
  const containerRef = useRef<HTMLDivElement>(null);
  const [activeStage, setActiveStage] = useState(1);
  const [scrollProgress, setScrollProgress] = useState(0);
  const reducedMotion = useReducedMotion();

  useEffect(() => {
    if (!containerRef.current) return;

    const ctx = gsap.context(() => {
      ScrollTrigger.create({
        trigger: containerRef.current,
        start: "top top",
        end: "bottom bottom",
        scrub: 0.5,
        onUpdate: (self) => {
          setScrollProgress(self.progress);
          const rawStage = Math.min(5, Math.max(1, Math.floor(self.progress * 5) + 1));
          setActiveStage(rawStage);
        },
      });
    }, containerRef);

    return () => ctx.revert();
  }, []);

  const current = stagesData[activeStage - 1] ?? stagesData[0];

  return (
    <section
      ref={containerRef}
      id="story-section"
      className="relative w-full h-[320vh] bg-white text-[#111111] border-b border-[#E5E7EB]"
      aria-label="3D Product Storytelling"
    >
      {/* Sticky 100vh Viewport Container */}
      <div className="sticky top-0 h-screen w-full flex flex-col justify-between overflow-hidden p-6 sm:p-12">
        {/* Top Story Header & Stage Indicator */}
        <div className="w-full max-w-[1720px] mx-auto flex items-center justify-between text-xs font-mono uppercase tracking-[0.2em] text-[#737985] z-20">
          <span>CHƯƠNG 02 // BÓC TÁCH CÔNG NGHỆ 3D</span>
          <div className="flex items-center gap-2">
            {[1, 2, 3, 4, 5].map((s) => (
              <button
                key={s}
                type="button"
                onClick={() => setActiveStage(s)}
                className={`transition-all duration-300 rounded-full ${
                  activeStage === s
                    ? "w-8 h-1.5 bg-[#111111]"
                    : "w-2.5 h-1.5 bg-[#E5E7EB] hover:bg-[#9CA3AF]"
                }`}
                aria-label={`Giai đoạn ${s}`}
              />
            ))}
          </div>
        </div>

        {/* Central 3D Scene Viewport */}
        <div className="absolute inset-0 flex items-center justify-center z-10 pointer-events-none">
          <ShoeScene
            stage={reducedMotion ? 1 : activeStage}
            scrollProgress={scrollProgress}
            scale={1.05}
            className="w-full h-full max-w-[1000px] max-h-[750px]"
          />
        </div>

        {/* Dynamic Storytelling Text Overlays */}
        <div className="w-full max-w-[1720px] mx-auto grid grid-cols-1 lg:grid-cols-12 gap-8 items-end z-20 my-auto pointer-events-none">
          <div className="lg:col-span-5 space-y-4 pointer-events-auto bg-white/70 backdrop-blur-xs p-6 rounded-2xl border border-black/5 lg:bg-transparent lg:backdrop-blur-none lg:p-0 lg:border-none">
            <span className="inline-block text-xs font-mono tracking-widest text-[#111111] bg-black/5 border border-black/10 px-3 py-1 rounded-md font-semibold">
              {current.tag}
            </span>

            <h2 className="text-3xl sm:text-5xl lg:text-6xl font-black uppercase tracking-[-0.03em] leading-[0.95] text-[#111111]">
              {current.title}
            </h2>

            <p className="text-sm sm:text-base text-[#555A63] font-normal leading-relaxed max-w-md">
              {current.desc}
            </p>

            {/* Stage 5 Final Product Purchase Trigger */}
            {activeStage === 5 && current.price && (
              <div className="pt-4 flex items-center gap-4 flex-wrap animate-fadeIn">
                <div className="font-mono text-2xl font-bold text-[#111111]">
                  {current.price}
                </div>
                <Link
                  to={`/san-pham/${current.slug}`}
                  style={{ color: "#ffffff" }}
                  className="inline-flex items-center gap-2 bg-[#111111] !text-white px-7 py-4 rounded-full font-mono text-xs uppercase tracking-widest font-bold hover:bg-black hover:scale-105 transition-all shadow-xl"
                >
                  <span style={{ color: "#ffffff" }}>KHÁM PHÁ SẢN PHẨM</span>
                  <ArrowRight size={15} className="text-white" />
                </Link>
              </div>
            )}
          </div>
        </div>

        {/* Bottom Status Ticker */}
        <div className="w-full max-w-[1720px] mx-auto flex items-center justify-between text-xs font-mono text-[#737985] z-20 border-t border-[#E5E7EB] pt-4">
          <span>TIẾN TRÌNH: {Math.round(scrollProgress * 100)}%</span>
          <span className="hidden sm:inline-block">CUỘN ĐỂ XOAY CÁC GÓC NHÌN CÔNG NGHỆ</span>
          <span>GIAI ĐOẠN 0{activeStage} / 05</span>
        </div>
      </div>
    </section>
  );
}
