import React, { useRef, useEffect } from "react";
import gsap from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { useReducedMotion } from "@/hooks/useReducedMotion";

gsap.registerPlugin(ScrollTrigger);

export function BrandStatement() {
  const sectionRef = useRef<HTMLElement>(null);
  const textRef1 = useRef<HTMLDivElement>(null);
  const textRef2 = useRef<HTMLDivElement>(null);
  const textRef3 = useRef<HTMLDivElement>(null);
  const reducedMotion = useReducedMotion();

  useEffect(() => {
    if (reducedMotion || !sectionRef.current) return;

    const ctx = gsap.context(() => {
      const targets = [textRef1.current, textRef2.current, textRef3.current].filter(Boolean);

      gsap.fromTo(
        targets,
        {
          yPercent: 120,
          opacity: 0,
        },
        {
          yPercent: 0,
          opacity: 1,
          stagger: 0.16,
          duration: 1.15,
          ease: "power3.out",
          scrollTrigger: {
            trigger: sectionRef.current,
            start: "top 78%",
            toggleActions: "play none none reverse",
          },
        }
      );
    }, sectionRef);

    return () => ctx.revert();
  }, [reducedMotion]);

  return (
    <section
      ref={sectionRef}
      className="relative w-full py-28 sm:py-40 bg-[#F8F9FA] text-[#111111] overflow-hidden flex items-center justify-center select-none border-b border-[#E5E7EB]"
      aria-label="Brand Statement"
    >
      {/* Background Architectural Watermark */}
      <div className="absolute inset-0 flex items-center justify-center opacity-[0.03] pointer-events-none font-black text-[22vw] uppercase tracking-tighter select-none">
        SOLEVA
      </div>

      <div className="max-w-[1440px] mx-auto px-6 sm:px-12 text-center space-y-4 sm:space-y-6 relative z-10">
        <span className="text-xs font-mono uppercase tracking-[0.25em] text-[#737985] block">
          TUYÊN NGÔN SOLEVA // 2026
        </span>

        {/* Line 1: KHÔNG CHỈ LÀ ĐÔI GIÀY with safe vertical headroom for Vietnamese accents */}
        <div className="overflow-hidden pt-4 sm:pt-6 pb-2 sm:pb-3 -my-2 sm:-my-3">
          <div
            ref={textRef1}
            className="text-[clamp(2.2rem,6vw,6.5rem)] font-extrabold uppercase tracking-[-0.025em] leading-[1.08] sm:leading-[1.05] text-[#111111]"
          >
            KHÔNG CHỈ LÀ ĐÔI GIÀY.
          </div>
        </div>

        {/* Line 2: LÀ CÁCH BẠN CHUYỂN ĐỘNG with safe vertical headroom */}
        <div className="overflow-hidden pt-4 sm:pt-6 pb-2 sm:pb-3 -my-2 sm:-my-3">
          <div
            ref={textRef2}
            className="text-[clamp(2.2rem,6vw,6.5rem)] font-extrabold uppercase tracking-[-0.025em] leading-[1.08] sm:leading-[1.05] text-[#737985]"
          >
            LÀ CÁCH BẠN CHUYỂN ĐỘNG.
          </div>
        </div>

        {/* Supporting Narrative */}
        <div className="overflow-hidden pt-6">
          <p
            ref={textRef3}
            className="text-base sm:text-xl text-[#555A63] font-normal leading-relaxed max-w-2xl mx-auto"
          >
            Chúng tôi định nghĩa lại chuyển động hàng ngày qua lăng kính công học, đệm đàn hồi bứt phá và đường nét
            tối giản thuần khiết.
          </p>
        </div>
      </div>
    </section>
  );
}
