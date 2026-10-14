import React, { useRef, useState, useEffect } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, ChevronDown } from "lucide-react";
import { ShoeScene } from "@/components/three/ShoeScene";
import { MagneticButton } from "@/components/motion/MagneticButton";
import { useReducedMotion } from "@/hooks/useReducedMotion";

interface HeroSectionProps {
  scrollProgress?: number;
}

export function HeroSection({ scrollProgress = 0 }: HeroSectionProps) {
  const heroRef = useRef<HTMLElement>(null);
  const [mousePos, setMousePos] = useState({ x: 0, y: 0 });
  const [isLoaded, setIsLoaded] = useState(false);
  const reducedMotion = useReducedMotion();

  // Intro animation triggers on mount
  useEffect(() => {
    const timer = setTimeout(() => setIsLoaded(true), 60);
    return () => clearTimeout(timer);
  }, []);

  const handleMouseMove = (e: React.MouseEvent<HTMLElement>) => {
    if (reducedMotion || !heroRef.current) return;
    const rect = heroRef.current.getBoundingClientRect();
    const x = ((e.clientX - rect.left) / rect.width) * 2 - 1;
    const y = ((e.clientY - rect.top) / rect.height) * 2 - 1;
    setMousePos({ x, y });
  };

  const handleMouseLeave = () => {
    setMousePos({ x: 0, y: 0 });
  };

  return (
    <section
      ref={heroRef}
      onMouseMove={handleMouseMove}
      onMouseLeave={handleMouseLeave}
      className="relative min-h-[100svh] w-full bg-white text-[#111111] overflow-hidden flex flex-col justify-between pt-24 pb-8 px-6 sm:px-12 select-none border-b border-[#E5E7EB]"
      aria-label="Hero Section"
    >
      {/* Background Architectural Noise/Grid */}
      <div className="absolute inset-0 bg-grid-ruler opacity-20 pointer-events-none" />

      {/* Top Editorial Bar */}
      <div
        className="w-full max-w-[1720px] mx-auto flex items-center justify-between text-xs font-mono uppercase tracking-widest text-[#737985] z-10 transition-all duration-700 ease-[cubic-bezier(0.16,1,0.3,1)]"
        style={{
          opacity: isLoaded ? 1 : 0,
          transform: isLoaded ? "translateY(0)" : "translateY(-12px)",
          transitionDelay: "0.2s",
        }}
      >
        <span className="flex items-center gap-2">
          <span className="w-2 h-2 rounded-full bg-[#111111] animate-pulse" />
          BỘ SƯU TẬP CHUYỂN ĐỘNG GEN-4 // 2026
        </span>
        <span className="hidden sm:inline-block">GIÀY THỂ THAO CAO CẤP</span>
        <span>THIẾT KẾ TẠI VIỆT NAM</span>
      </div>

      {/* Central Hero Body: Typographic Headline + 3D Shoe Canvas */}
      <div className="relative w-full max-w-[1720px] mx-auto flex-1 flex flex-col lg:flex-row items-center justify-between z-10 py-6 my-auto">
        {/* Left Giant Editorial Headline */}
        <div className="lg:w-1/2 flex flex-col justify-center z-20 space-y-4">
          <div className="overflow-hidden">
            <h1
              className="text-[clamp(3.8rem,9vw,9.5rem)] font-black uppercase tracking-[-0.04em] leading-[0.88] text-[#111111] flex flex-col transition-all duration-1000 ease-[cubic-bezier(0.16,1,0.3,1)]"
              style={{
                opacity: isLoaded ? 1 : 0,
                transform: isLoaded ? "translateY(0)" : "translateY(40px)",
                transitionDelay: "0.35s",
              }}
            >
              <span>CHUYỂN ĐỘNG</span>
              <span className="text-[#888884] transition-colors duration-500 hover:text-[#111111]">CÙNG</span>
              <span>PHONG CÁCH</span>
            </h1>
          </div>

          {/* Subtitle with sequential reveal */}
          <div className="overflow-hidden pt-2 max-w-md">
            <p
              className="text-base sm:text-lg text-[#555A63] font-normal leading-relaxed transition-all duration-800 ease-[cubic-bezier(0.16,1,0.3,1)]"
              style={{
                opacity: isLoaded ? 1 : 0,
                transform: isLoaded ? "translateY(0)" : "translateY(24px)",
                transitionDelay: "0.85s",
              }}
            >
              Phom dáng mới cho từng nhịp chuyển động. Sự giao thoa giữa cơ học bàn chân, đệm khí phản hồi và thiết kế
              thời trang đương đại.
            </p>
          </div>

          {/* CTA Group with high-contrast explicit white text */}
          <div
            className="pt-6 flex items-center gap-4 flex-wrap transition-all duration-800 ease-[cubic-bezier(0.16,1,0.3,1)]"
            style={{
              opacity: isLoaded ? 1 : 0,
              transform: isLoaded ? "translateY(0)" : "translateY(20px)",
              transitionDelay: "1.1s",
            }}
          >
            <MagneticButton>
              <Link
                to="/san-pham"
                style={{ color: "#ffffff" }}
                className="group relative inline-flex items-center gap-3 bg-[#111111] !text-white px-8 py-4 rounded-full font-mono text-xs uppercase tracking-widest font-bold overflow-hidden transition-all duration-300 hover:bg-[#000000] hover:shadow-2xl hover:scale-105 active:scale-95"
              >
                <span style={{ color: "#ffffff" }} className="!text-white font-bold tracking-wider">
                  KHÁM PHÁ NGAY
                </span>
                <ArrowRight size={16} className="text-white transition-transform duration-300 group-hover:translate-x-1" />
              </Link>
            </MagneticButton>

            <a
              href="#story-section"
              style={{ color: "#111111" }}
              className="inline-flex items-center gap-2 text-xs font-mono uppercase tracking-widest !text-[#111111] hover:!text-[#555A63] px-6 py-4 border border-[#111111]/30 bg-[#F8F9FA] rounded-full transition-all duration-300 hover:border-[#111111]"
            >
              <span>CÔNG NGHỆ 3D</span>
            </a>
          </div>
        </div>

        {/* Right / Center 3D Shoe Canvas */}
        <div
          className="relative lg:w-1/2 w-full h-[380px] sm:h-[480px] lg:h-[620px] flex items-center justify-center transition-all duration-1000 ease-[cubic-bezier(0.16,1,0.3,1)]"
          style={{
            opacity: isLoaded ? 1 : 0,
            transform: isLoaded ? "scale(1)" : "scale(0.85)",
            transitionDelay: "0.55s",
          }}
        >
          <ShoeScene
            mousePos={mousePos}
            scrollProgress={scrollProgress}
            scale={1.0}
            className="w-full h-full"
          />

          {/* Subtle Technical Floating Specs */}
          <div
            className="absolute bottom-4 right-2 sm:right-6 bg-white/95 backdrop-blur-md border border-[#111111]/15 px-4 py-2 rounded-xl text-[11px] font-mono text-[#555A63] space-x-3 hidden sm:flex items-center shadow-sm transition-opacity duration-700"
            style={{ opacity: isLoaded ? 1 : 0, transitionDelay: "1.2s" }}
          >
            <span className="font-semibold text-[#111111]">[MÔ HÌNH 3D CHUẨN XÁC]</span>
            <span>TRỌNG LƯỢNG: 218g</span>
            <span className="text-emerald-700 font-bold">• CÒN HÀNG</span>
          </div>
        </div>
      </div>

      {/* Bottom Floating Bar & Scroll Cue */}
      <div
        className="w-full max-w-[1720px] mx-auto flex items-center justify-between text-xs font-mono text-[#737985] z-10 pt-4 border-t border-[#111111]/10 transition-all duration-700"
        style={{
          opacity: isLoaded ? 1 : 0,
          transform: isLoaded ? "translateY(0)" : "translateY(12px)",
          transitionDelay: "1.25s",
        }}
      >
        <span className="hidden sm:inline-block">ĐỆM KHÍ NITRO-AIR / CÔNG NGHỆ 2026</span>

        <a
          href="#collection-section"
          className="flex items-center gap-2 uppercase tracking-widest text-[#111111] hover:text-[#555A63] mx-auto sm:mx-0 group cursor-pointer transition-colors"
        >
          <span>CUỘN ĐỂ KHÁM PHÁ</span>
          <ChevronDown size={15} className="animate-bounce group-hover:text-[#111111]" />
        </a>

        <span className="hidden sm:inline-block">PHÒNG NGHIÊN CỨU SOLEVA</span>
      </div>
    </section>
  );
}
