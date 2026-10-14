import React, { useEffect, useRef } from "react";
import gsap from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { useReducedMotion } from "@/hooks/useReducedMotion";

gsap.registerPlugin(ScrollTrigger);

export function ProductPhilosophy() {
  const sectionRef = useRef<HTMLElement>(null);
  const imageWrapperRef = useRef<HTMLDivElement>(null);
  const imageRef = useRef<HTMLImageElement>(null);
  const headingRef = useRef<HTMLHeadingElement>(null);
  const featuresRef = useRef<HTMLDivElement>(null);
  const watermarkRef = useRef<HTMLDivElement>(null);
  const reducedMotion = useReducedMotion();

  const qualities = [
    {
      number: "01",
      title: "NHẸ",
      subtitle: "TỐI ƯU TRỌNG LƯỢNG",
      desc: "Trọng lượng tối giản hóa trên từng thành phần vật liệu. Cấu trúc đế rỗng khí động lực giải phóng đôi chân khỏi sự nặng nề trong suốt hành trình dài.",
    },
    {
      number: "02",
      title: "THOÁNG",
      subtitle: "ĐỐI LƯU KHÔNG KHÍ",
      desc: "Công nghệ dệt kỹ thuật cao Engineered Mesh tăng cường luồng khí lưu thông tự nhiên. Đôi chân luôn duy trì sự khô ráo và nhiệt độ lý tưởng.",
    },
    {
      number: "03",
      title: "ÊM",
      subtitle: "PHẢN HỒI ĐÀN HỒI",
      desc: "Lõi đệm mật độ kép hấp thụ triệt để lực xung kích khi tiếp đất. Khả năng hoàn trả năng lượng tức thì trợ lực cho từng bước chuyển động tiếp theo.",
    },
  ];

  useEffect(() => {
    if (!sectionRef.current) return;

    if (reducedMotion) {
      if (imageWrapperRef.current) {
        gsap.set(imageWrapperRef.current, { opacity: 1, y: 0 });
      }
      if (headingRef.current) {
        gsap.set(headingRef.current, { opacity: 1, y: 0 });
      }
      gsap.set(".philosophy-feature", { opacity: 1, y: 0 });
      return;
    }

    const ctx = gsap.context(() => {
      // 1. Image clip reveal on scroll entrance
      if (imageWrapperRef.current) {
        gsap.fromTo(
          imageWrapperRef.current,
          { opacity: 0, y: 28 },
          {
            opacity: 1,
            y: 0,
            duration: 0.9,
            ease: "power3.out",
            scrollTrigger: {
              trigger: sectionRef.current,
              start: "top 75%",
              toggleActions: "play none none none",
            },
          }
        );
      }

      // 2. Heading text reveal
      if (headingRef.current) {
        gsap.fromTo(
          headingRef.current,
          { opacity: 0, y: 35 },
          {
            opacity: 1,
            y: 0,
            duration: 1.0,
            ease: "power2.out",
            scrollTrigger: {
              trigger: headingRef.current,
              start: "top 82%",
              toggleActions: "play none none none",
            },
          }
        );
      }

      // 3. Features Stagger entrance
      gsap.fromTo(
        ".philosophy-feature",
        { opacity: 0, y: 30 },
        {
          opacity: 1,
          y: 0,
          duration: 0.9,
          stagger: 0.16,
          ease: "power2.out",
          scrollTrigger: {
            trigger: featuresRef.current,
            start: "top 80%",
            toggleActions: "play none none none",
          },
        }
      );

      // ============================================
      // 4. CONTINUOUS SCROLL PARALLAX (Hiệu ứng cuộn mượt mà ở phần 2)
      // ============================================
      const scrollTl = gsap.timeline({
        scrollTrigger: {
          trigger: sectionRef.current,
          start: "top bottom",
          end: "bottom top",
          scrub: 0.4,
          invalidateOnRefresh: true,
        },
      });

      // Subtle parallax vertical pan on the craftsmanship photo
      if (imageRef.current) {
        scrollTl.fromTo(
          imageRef.current,
          { yPercent: -7, scale: 1.06 },
          { yPercent: 7, scale: 1.01, ease: "none" },
          0
        );
      }

      // Background watermark kinetic drift
      if (watermarkRef.current) {
        scrollTl.fromTo(
          watermarkRef.current,
          { xPercent: 6 },
          { xPercent: -10, ease: "none" },
          0
        );
      }

    }, sectionRef);

    return () => ctx.revert();
  }, [reducedMotion]);

  return (
    <section
      ref={sectionRef}
      className="relative w-full min-h-[92vh] lg:min-h-[102vh] bg-[#F8F9FA] text-[#111111] py-20 sm:py-28 lg:py-32 px-6 sm:px-12 lg:px-16 flex items-center border-t border-[#E5E7EB] overflow-hidden select-none"
      aria-label="Triết lý sản phẩm"
    >
      {/* Background Ghost Typographic Watermark with Scroll Drift */}
      <div
        ref={watermarkRef}
        aria-hidden="true"
        className="absolute top-1/2 left-0 -translate-y-1/2 whitespace-nowrap text-[22vw] font-black uppercase text-[#111111]/[0.028] pointer-events-none select-none tracking-tight"
      >
        SOLEVA
      </div>

      <div className="relative z-10 max-w-[1720px] mx-auto w-full">
        {/* Top Eyebrow / Section Meta */}
        <div className="flex items-center justify-between border-b border-[#E5E7EB] pb-4 mb-12 sm:mb-16 text-xs font-mono text-[#737985]">
          <span className="uppercase tracking-[0.2em] font-semibold text-[#111111]">
            02 // TRIẾT LÝ SẢN PHẨM
          </span>
          <span className="hidden sm:inline tracking-wider">
            THIẾT KẾ TẬP TRUNG VÀO HIỆU NĂNG VÀ ĐỘ BỀN
          </span>
        </div>

        {/* 55% Photography / 45% Content Grid */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-12 lg:gap-16 xl:gap-20 items-center">
          {/* Left Column: ~55% Real Lifestyle/Detail Craftsmanship Photography with Parallax Pan */}
          <div className="lg:col-span-7 relative">
            <div
              ref={imageWrapperRef}
              className="relative w-full aspect-[4/3] sm:aspect-[16/11] lg:aspect-[16/11] overflow-hidden rounded-2xl bg-[#E5E7EB] shadow-xl"
            >
              <img
                ref={imageRef}
                src="/images/hero-lab-sneaker-1280.webp"
                srcSet="/images/hero-lab-sneaker-720.webp 720w, /images/hero-lab-sneaker-1280.webp 1280w"
                sizes="(max-width: 1023px) calc(100vw - 48px), 55vw"
                alt="Quy trình chế tác sneaker tại phòng nghiên cứu SOLEVA"
                width="1280"
                height="720"
                className="w-full h-full object-cover object-center"
                loading="lazy"
                decoding="async"
              />
              {/* Subtle Gradient Overlay */}
              <div className="absolute inset-0 bg-gradient-to-t from-black/25 via-transparent to-transparent pointer-events-none" />

              {/* Editorial Image Tag */}
              <div className="absolute bottom-4 left-4 sm:bottom-6 sm:left-6 bg-[#111111]/85 backdrop-blur-md text-white px-3.5 py-1.5 rounded-full font-mono text-[11px] uppercase tracking-widest flex items-center gap-2">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-400" />
                <span>PHÒNG NGHIÊN CỨU & THIẾT KẾ SOLEVA</span>
              </div>
            </div>
          </div>

          {/* Right Column: ~45% Typography & Horizontal Dividers with Scroll Float */}
          <div className="lg:col-span-5 flex flex-col justify-center">
            {/* Heading */}
            <h2
              ref={headingRef}
              className="text-3xl sm:text-5xl lg:text-5xl xl:text-6xl font-black uppercase tracking-[-0.035em] leading-[1.0] text-[#111111] mb-8 sm:mb-12"
            >
              CHẾ TÁC CHO
              <br />
              TỪNG CHUYỂN ĐỘNG.
            </h2>

            {/* Three Product Qualities — Simple Horizontal Dividers (No Cards) */}
            <div ref={featuresRef} className="space-y-0">
              {qualities.map((item) => (
                <div
                  key={item.number}
                  className="philosophy-feature border-t border-[#E5E7EB] py-6 sm:py-7 last:border-b last:border-[#E5E7EB] transition-colors duration-300 hover:border-[#111111] hover:bg-[#111111]/[0.02] px-2 sm:px-3 -mx-2 sm:-mx-3 rounded-lg"
                >
                  <div className="flex items-baseline justify-between mb-2">
                    <div className="flex items-baseline gap-3">
                      <span className="feature-num font-mono text-xs sm:text-sm font-bold text-[#737985] transition-colors duration-300">
                        {item.number}
                      </span>
                      <h3 className="text-xl sm:text-2xl font-black uppercase tracking-tight text-[#111111]">
                        {item.title}
                      </h3>
                    </div>
                    <span className="font-mono text-[11px] uppercase tracking-wider text-[#737985]">
                      {item.subtitle}
                    </span>
                  </div>
                  <p className="text-sm sm:text-base text-[#555A63] leading-relaxed max-w-lg pl-7 sm:pl-8">
                    {item.desc}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
