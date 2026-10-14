import React, { useEffect, useRef } from "react";
import { Link } from "react-router-dom";
import { ArrowRight } from "lucide-react";
import gsap from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { useReducedMotion } from "@/hooks/useReducedMotion";

gsap.registerPlugin(ScrollTrigger);

const SNEAKER_IMAGE = "/images/hero-sneaker-cutout.webp";
const SNEAKER_ALT = "Đôi giày sneaker cao cấp SOLEVA chiến dịch chuyển động cùng phong cách";

const HERO_COPY =
  "Những bước chân không chỉ đưa bạn đến nơi xa hơn, mà còn kể câu chuyện về phong cách của riêng bạn. SOLEVA — chuyển động cùng thế hệ mới.";

function HeroHeadline({ size }: { size: "desktop" | "mobile" }) {
  const lineClass =
    size === "desktop"
      ? "hero-line block text-[clamp(64px,6.8vw,132px)] font-extrabold uppercase leading-[1.12] tracking-[-0.04em] font-['Manrope_Variable',sans-serif]"
      : "hero-line block text-[clamp(42px,11vw,68px)] font-extrabold uppercase leading-[1.12] tracking-[-0.035em] font-['Manrope_Variable',sans-serif]";

  return (
    <h1 className="hero-headline m-0 text-[#111111] overflow-visible">
      {/* overflow-visible guarantees 100% full headroom for Vietnamese accents (Ể, Ộ, Á) */}
      <span className="block overflow-visible pt-1 pb-1">
        <span className={lineClass}>CHUYỂN ĐỘNG</span>
      </span>
      <span className="block overflow-visible pt-1 pb-1">
        <span className={`${lineClass} text-[#1746E0]`}>THEO</span>
      </span>
      <span className="block overflow-visible pt-1 pb-1">
        <span className={lineClass}>PHONG CÁCH.</span>
      </span>
    </h1>
  );
}

function HeroEyebrow() {
  return (
    <div className="flex items-center gap-3 font-mono text-[11px] font-semibold uppercase tracking-[0.22em] text-[#4B5059]">
      <span>New campaign SS25</span>
      <span className="hero-eyebrow-line block h-px w-[45px] bg-[#111111]/50" aria-hidden="true" />
    </div>
  );
}

function HeroCtas({ stacked = false }: { stacked?: boolean }) {
  return (
    <div
      className={`campaign-hero-cta flex gap-x-7 gap-y-3 ${
        stacked ? "flex-col items-stretch sm:flex-row sm:items-center" : "flex-row items-center"
      }`}
    >
      <Link
        to="/san-pham"
        style={{ color: "#ffffff" }}
        className="group inline-flex items-center justify-center gap-3 rounded-full bg-[#111111] px-8 py-4 font-mono text-xs font-bold uppercase tracking-[0.14em] transition-transform duration-300 ease-out hover:scale-[1.02] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#1746E0] focus-visible:ring-offset-2 focus-visible:ring-offset-[#FAF9F6] sm:text-sm"
      >
        <span style={{ color: "#ffffff" }}>Khám phá bộ sưu tập</span>
        <ArrowRight
          size={17}
          aria-hidden="true"
          style={{ color: "#ffffff" }}
          className="transition-transform duration-300 ease-out group-hover:translate-x-[5px]"
        />
      </Link>
      <Link
        to="/san-pham"
        className="py-2 text-center font-mono text-xs font-semibold uppercase tracking-[0.14em] text-[#111111] underline decoration-[#111111]/30 underline-offset-[6px] transition-colors hover:text-[#1746E0] hover:decoration-[#1746E0] sm:text-sm"
      >
        Xem sản phẩm
      </Link>
    </div>
  );
}

export function HeroCampaign() {
  const sectionRef = useRef<HTMLElement>(null);
  const shoeRef = useRef<HTMLDivElement>(null);
  const shoeFloatRef = useRef<HTMLDivElement>(null);
  const shoeWrapperRef = useRef<HTMLDivElement>(null);
  const pointerBoundsRef = useRef<DOMRect | null>(null);
  const pointerSettersRef = useRef<{
    x: (value: number) => void;
    y: (value: number) => void;
    rotationX: (value: number) => void;
    rotationY: (value: number) => void;
  } | null>(null);
  const reducedMotion = useReducedMotion();

  useEffect(() => {
    const section = sectionRef.current;
    if (!section) return;

    if (reducedMotion) {
      gsap.set(
        ".hero-line, .campaign-hero-copy, .campaign-hero-cta, .hero-meta, .hero-shoe-element",
        { opacity: 1, y: 0, yPercent: 0, scale: 1, rotation: 0 }
      );
      gsap.set(".hero-eyebrow-line", { width: 45 });
      return;
    }

    const ctx = gsap.context(() => {
      const isDesktop = window.matchMedia("(min-width: 1024px)").matches;
      const heroScope = isDesktop ? ".campaign-desktop" : ".campaign-mobile";

      // 1. Intro Entrance
      const intro = gsap.timeline({ defaults: { ease: "power3.out" } });

      // Micro line beside NEW CAMPAIGN SS25
      intro.fromTo(
        ".hero-eyebrow-line",
        { width: 0 },
        { width: 45, duration: 0.6, ease: "power2.out" },
        0.1
      );

      // Line-by-line headline reveal with safe vertical headroom
      intro.fromTo(
        `${heroScope} .hero-line`,
        { y: 35 },
        { y: 0, duration: 0.75, stagger: 0.12, ease: "power3.out" },
        0.15
      );

      // Real Shoe Photography Entrance (fade, scale, and subtle rotation)
      if (isDesktop && shoeRef.current) {
        intro.fromTo(
          shoeRef.current,
          { scale: 0.94, y: 32, rotation: -3 },
          { scale: 1, y: 0, rotation: 0, duration: 1.05, ease: "power2.out" },
          0.2
        );
      }

      // Description & CTA intro
      intro.fromTo(
        `${heroScope} .campaign-hero-copy`,
        { opacity: 0, y: 18 },
        { opacity: 1, y: 0, duration: 0.6, ease: "power2.out" },
        0.58
      );

      intro.fromTo(
        `${heroScope} .campaign-hero-cta`,
        { opacity: 0, y: 14 },
        { opacity: 1, y: 0, duration: 0.6, ease: "power2.out" },
        0.68
      );

      // Metadata
      intro.fromTo(
        `${heroScope} .hero-meta`,
        { opacity: 0 },
        { opacity: 1, duration: 0.6, ease: "power2.out" },
        0.35
      );

      // 2. Subtle ambient floating drift after intro
      if (isDesktop && shoeFloatRef.current) {
        gsap.to(shoeFloatRef.current, {
          y: -8,
          scale: 1.015,
          duration: 4.5,
          ease: "sine.inOut",
          yoyo: true,
          repeat: -1,
          delay: 1.3,
          scrollTrigger: {
            trigger: section,
            start: "top bottom",
            end: "bottom top",
            toggleActions: "play pause resume pause",
          },
        });
      }

      if (isDesktop && shoeRef.current) {
        pointerSettersRef.current = {
          x: gsap.quickTo(shoeRef.current, "x", { duration: 0.55, ease: "power3.out" }),
          y: gsap.quickTo(shoeRef.current, "y", { duration: 0.55, ease: "power3.out" }),
          rotationX: gsap.quickTo(shoeRef.current, "rotationX", { duration: 0.7, ease: "power3.out" }),
          rotationY: gsap.quickTo(shoeRef.current, "rotationY", { duration: 0.7, ease: "power3.out" }),
        };
      }

      // 3. Scroll Motion Parallax
      const scroll = gsap.timeline({
        scrollTrigger: {
          trigger: section,
          start: "top top",
          end: "bottom top",
          scrub: 0.35,
        },
      });

      if (isDesktop && shoeWrapperRef.current) {
        scroll.to(shoeWrapperRef.current, { yPercent: 18, scale: 1.03, ease: "none" }, 0);
      }
      scroll.to(`${heroScope} .hero-headline`, { y: -15, ease: "none" }, 0);
      scroll.to(`${heroScope} .hero-supporting`, { opacity: 0.72, ease: "none" }, 0);
    }, section);

    return () => {
      pointerSettersRef.current = null;
      pointerBoundsRef.current = null;
      ctx.revert();
    };
  }, [reducedMotion]);

  const handlePointerEnter = (event: React.PointerEvent<HTMLElement>) => {
    if (reducedMotion || !window.matchMedia("(pointer: fine)").matches) return;
    pointerBoundsRef.current = event.currentTarget.getBoundingClientRect();
  };

  const handlePointerMove = (event: React.PointerEvent<HTMLElement>) => {
    const rect = pointerBoundsRef.current;
    const setters = pointerSettersRef.current;
    if (reducedMotion || !rect || !setters || event.pointerType === "touch") return;
    if (rect.width <= 0 || rect.height <= 0) return;
    const normX = (event.clientX - rect.left) / rect.width - 0.5;
    const normY = (event.clientY - rect.top) / rect.height - 0.5;

    setters.x(normX * 22);
    setters.y(normY * 16);
    setters.rotationY(normX * 8);
    setters.rotationX(-normY * 6);
  };

  const handlePointerLeave = () => {
    pointerBoundsRef.current = null;
    const setters = pointerSettersRef.current;
    if (!setters) return;
    setters.x(0);
    setters.y(0);
    setters.rotationX(0);
    setters.rotationY(0);
  };

  return (
    <section
      ref={sectionRef}
      onPointerEnter={handlePointerEnter}
      onPointerMove={handlePointerMove}
      onPointerLeave={handlePointerLeave}
      aria-label="Chiến dịch SOLEVA SS25"
      className="relative w-full overflow-hidden bg-[linear-gradient(110deg,#FAF9F6_0%,#F5F6F8_42%,#EDF2F7_100%)] text-[#111111]"
    >
      {/* ========================================================
          PREMIUM EDITORIAL SNEAKER CAMPAIGN BACKGROUND SYSTEM
          ======================================================== */}

      {/* 1. Base Gradient: Warm gallery off-white (left) to crisp airy cool-gray (right) */}
      <div
        className="absolute inset-0 pointer-events-none z-0 bg-[linear-gradient(115deg,#F7F6F2_0%,#F2F3F5_45%,#E8EDF4_100%)]"
        aria-hidden="true"
      />

      {/* 2. Studio Spotlight & Cobalt Ambient Halo behind sneaker */}
      <div
        className="absolute inset-0 pointer-events-none z-0 bg-[radial-gradient(circle_at_76%_48%,rgba(23,70,224,0.085)_0%,rgba(255,255,255,0.85)_28%,transparent_66%)]"
        aria-hidden="true"
      />

      {/* 3. Architectural Orbit / Technical Blueprint Framing Rings behind sneaker */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute right-[-2%] sm:right-[2%] lg:right-[4%] xl:right-[6%] top-[48%] -translate-y-1/2 w-[440px] h-[440px] sm:w-[500px] sm:h-[500px] xl:w-[560px] xl:h-[560px] rounded-full border border-[#111111]/[0.06] z-0 hidden sm:block"
      >
        {/* Inner dashed accent orbit */}
        <div className="absolute inset-[36px] rounded-full border border-dashed border-[#1746E0]/[0.15]" />
        {/* Core concentric guide */}
        <div className="absolute inset-[110px] rounded-full border border-[#111111]/[0.04]" />
        {/* Cardinal degree indicators */}
        <span className="absolute top-2 left-1/2 -translate-x-1/2 font-mono text-[8px] tracking-widest text-[#111111]/25">00°</span>
        <span className="absolute bottom-2 left-1/2 -translate-x-1/2 font-mono text-[8px] tracking-widest text-[#111111]/25">180°</span>
        <span className="absolute top-1/2 left-2 -translate-y-1/2 font-mono text-[8px] tracking-widest text-[#111111]/25">270°</span>
        <span className="absolute top-1/2 right-2 -translate-y-1/2 font-mono text-[8px] tracking-widest text-[#111111]/25">90°</span>
      </div>

      {/* 4. Grounding Contact Shadow beneath sneaker */}
      <div
        aria-hidden="true"
        className="pointer-events-none absolute right-[1%] sm:right-[3%] lg:right-[5%] xl:right-[8%] top-[68%] w-[52vw] lg:w-[40vw] xl:w-[36vw] max-w-[560px] h-[32px] rounded-[100%] bg-[radial-gradient(ellipse_at_center,rgba(17,17,17,0.13)_0%,rgba(17,17,17,0.03)_46%,transparent_72%)] blur-[4px] z-10 hidden sm:block"
      />


      {/* 6. Subtle Film Grain Texture Overlay */}
      <div
        aria-hidden="true"
        className="absolute inset-0 pointer-events-none z-0 opacity-[0.035] mix-blend-multiply"
        style={{
          backgroundImage: `url("data:image/svg+xml,%3Csvg viewBox='0 0 256 256' xmlns='http://www.w3.org/2000/svg'%3E%3Cfilter id='noiseFilter'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.85' numOctaves='3' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23noiseFilter)'/%3E%3C/svg%3E")`,
        }}
      />

      {/* 7. Thin Technical Editorial Grid Lines & Crosshairs */}
      <div aria-hidden="true" className="absolute inset-0 pointer-events-none z-0 overflow-hidden">
        <div className="absolute top-0 bottom-0 left-[34%] w-px bg-[#111111]/[0.04]" />
        <div className="absolute top-0 bottom-0 left-[76%] w-px bg-[#111111]/[0.04]" />
        <div className="absolute left-0 right-0 top-[48%] h-px bg-[#111111]/[0.035]" />
        <div className="absolute top-[48%] left-[34%] -translate-x-1/2 -translate-y-1/2 flex items-center justify-center font-mono text-[9px] text-[#111111]/[0.09] tracking-widest">
          +
        </div>
        <div className="absolute top-[48%] left-[76%] -translate-x-1/2 -translate-y-1/2 flex items-center justify-center font-mono text-[9px] text-[#111111]/[0.09] tracking-widest">
          +
        </div>
      </div>

      {/* 8. Vertical Measurement Ticks along left margin */}
      <div
        aria-hidden="true"
        className="hidden lg:flex flex-col justify-between absolute top-32 bottom-32 left-4 pointer-events-none text-[8px] font-mono text-[#111111]/25 tracking-wider select-none z-10"
      >
        <span>01</span>
        <span className="h-px w-2 bg-[#111111]/20" />
        <span>02</span>
        <span className="h-px w-2 bg-[#111111]/20" />
        <span>03</span>
        <span className="h-px w-2 bg-[#111111]/20" />
        <span>04</span>
      </div>

      {/* 9. Technical Sneaker Specs Capsule in Bottom-Right */}
      <div
        aria-hidden="true"
        className="hidden xl:flex absolute bottom-9 right-16 z-20 items-center gap-5 font-mono text-[10px] text-[#737985] tracking-[0.18em] uppercase"
      >
        <span className="font-semibold text-[#111111]/80">SYS: NITRO-AIR 26</span>
        <span className="h-1 w-1 rounded-full bg-[#1746E0]" />
        <span>CHASSIS: SVL-04</span>
        <span className="h-1 w-1 rounded-full bg-[#111111]/30" />
        <span>21°02'N 105°51'E</span>
      </div>

      {/* ============================ DESKTOP (≥1024px) ============================ */}
      <div className="campaign-desktop relative hidden h-[calc(100svh-var(--header-height,72px))] min-h-[640px] max-h-[1050px] lg:block">
        {/* Real Shoe Photography (Overlapping slightly without blocking text) */}
        <div
          ref={shoeWrapperRef}
          className="absolute z-20 right-[-1%] sm:right-[1%] lg:right-[3%] xl:right-[5%] top-[48%] -translate-y-1/2 w-[54vw] lg:w-[44vw] xl:w-[40vw] max-w-[620px] min-w-[320px] pointer-events-none will-change-transform"
          style={{ perspective: 1000 }}
        >
          <div ref={shoeRef} className="hero-shoe-element w-full h-full">
            <div ref={shoeFloatRef} className="w-full h-full">
              <img
                src={SNEAKER_IMAGE}
                alt={SNEAKER_ALT}
                width="732"
                height="628"
                className="w-full h-auto object-contain"
                loading="eager"
                decoding="async"
                fetchPriority="high"
              />
            </div>
          </div>
        </div>

        {/* Content Column */}
        <div className="relative z-10 flex h-full flex-col justify-between px-12 py-9 xl:px-16 xl:py-10">
          {/* Top metadata */}
          <div className="hero-meta flex items-center gap-3 font-mono text-[11px] font-semibold uppercase tracking-[0.2em] text-[#4B5059]">
            <span className="h-1.5 w-1.5 rounded-full bg-[#1746E0]" aria-hidden="true" />
            <span className="text-[#111111]">SOLEVA</span>
            <span aria-hidden="true">/</span>
            <span>Bộ sưu tập Xuân Hè 2025</span>
          </div>

          <div className="max-w-[56%]">
            <HeroEyebrow />

            {/* Headline */}
            <div className="mt-5">
              <HeroHeadline size="desktop" />
            </div>

            {/* Supporting content (description + CTA) */}
            <div className="hero-supporting">
              <p className="campaign-hero-copy mt-7 max-w-[30rem] text-base font-medium leading-relaxed text-[#43474F] xl:text-[17px]">
                {HERO_COPY}
              </p>

              <div className="mt-9">
                <HeroCtas />
              </div>
            </div>
          </div>

          {/* Bottom metadata */}
          <div className="hero-meta font-mono text-[11px] uppercase tracking-[0.2em] text-[#6B707A]">
            Thiết kế cho chuyển động hằng ngày
          </div>
        </div>
      </div>

      {/* ======================= MOBILE & TABLET (<1024px) ======================= */}
      <div className="campaign-mobile flex flex-col px-5 pb-12 pt-8 sm:px-8 lg:hidden">
        <HeroEyebrow />

        <div className="mt-4">
          <HeroHeadline size="mobile" />
        </div>

        {/* Sneaker Photography on Mobile */}
        <div className="relative mx-auto my-6 w-[86vw] max-w-[420px] flex items-center justify-center">
          <div
            aria-hidden="true"
            className="absolute bottom-[4%] left-[10%] right-[10%] h-[9%] rounded-[100%] bg-[radial-gradient(ellipse_at_center,rgba(17,17,17,0.14)_0%,rgba(17,17,17,0.04)_48%,transparent_74%)]"
          />
          <img
            src={SNEAKER_IMAGE}
            alt={SNEAKER_ALT}
            width="732"
            height="628"
            className="relative z-10 w-full h-auto object-contain"
            loading="eager"
            decoding="async"
            fetchPriority="high"
          />
        </div>

        <div className="hero-supporting">
          <p className="campaign-hero-copy mt-4 max-w-xl text-[15px] font-medium leading-relaxed text-[#43474F]">{HERO_COPY}</p>

          <div className="mt-7">
            <HeroCtas stacked />
          </div>
        </div>
      </div>
    </section>
  );
}
