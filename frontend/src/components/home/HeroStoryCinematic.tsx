import React, { useEffect, useRef, useState, useMemo } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, ChevronDown } from "lucide-react";
import gsap from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { ShoeScene } from "@/components/three/ShoeScene";
import { MagneticButton } from "@/components/motion/MagneticButton";
import { useReducedMotion } from "@/hooks/useReducedMotion";

gsap.registerPlugin(ScrollTrigger);

// 4 Storytelling Stages Data
const STORY_STAGES = [
  {
    id: 1,
    tag: "01 FORM",
    title: "CHẾ TÁC CHO CHUYỂN ĐỘNG",
    desc: "Cấu trúc khí động học được tính toán tỉ mỉ, tối ưu hóa theo phân bố áp lực sinh cơ học của từng sải bước.",
    annotation: "CẤU TRÚC KHÍ ĐỘNG HỌC // 01",
    annotPos: { top: "38%", right: "18%" },
  },
  {
    id: 2,
    tag: "02 UPPER",
    title: "NHẸ. THOÁNG. LINH HOẠT.",
    desc: "Lưới kỹ thuật engineered mesh đan mật độ vi điểm. Siêu nhẹ, giải phóng nhiệt độ tức thì và ôm sát mu bàn chân.",
    annotation: "LƯỚI ENGINEERED MESH VI ĐIỂM",
    annotPos: { top: "32%", right: "22%" },
  },
  {
    id: 3,
    tag: "03 CUSHION",
    title: "PHẢN HỒI TRÊN TỪNG BƯỚC CHÂN.",
    desc: "Bộ đệm Nitro-Air nén khí mật độ kép, hấp thụ phản lực tiếp đất và hoàn trả 88% năng lượng đẩy về phía trước.",
    annotation: "BỘ ĐỆM KHÍ NITRO-AIR 88%",
    annotPos: { top: "62%", left: "20%" },
  },
  {
    id: 4,
    tag: "04 OUTSOLE",
    title: "KIỂM SOÁT MỌI CHUYỂN ĐỘNG.",
    desc: "Hợp chất cao su UltraGrip với các rãnh đa hướng thông minh, bám dính tuyệt đối trên mọi địa hình và thời tiết.",
    annotation: "CAO SU BÁM ĐƯỜNG ULTRAGRIP",
    annotPos: { top: "66%", right: "24%" },
    cta: {
      text: "KHÁM PHÁ DÒNG VECTOR RUN 01",
      slug: "vector-run-01",
    },
  },
];

// Helper to compute smooth background color interpolation: #F5F4EF -> #171717
function getInterpolatedBg(progress: number): string {
  // Start transition around 0.54, complete by 0.78
  if (progress <= 0.52) return "#F5F4EF";
  if (progress >= 0.78) return "#171717";
  const factor = (progress - 0.52) / (0.78 - 0.52);
  const r = Math.round(245 + (23 - 245) * factor);
  const g = Math.round(244 + (23 - 244) * factor);
  const b = Math.round(239 + (23 - 239) * factor);
  return `rgb(${r}, ${g}, ${b})`;
}

export function HeroStoryCinematic() {
  const containerRef = useRef<HTMLDivElement>(null);
  const [progress, setProgress] = useState(0);
  const [mousePos, setMousePos] = useState({ x: 0, y: 0 });
  const [isLoaded, setIsLoaded] = useState(false);
  const reducedMotion = useReducedMotion();

  // Intro entrance triggers on initial mount
  useEffect(() => {
    const timer = setTimeout(() => setIsLoaded(true), 60);
    return () => clearTimeout(timer);
  }, []);

  // Continuous GSAP ScrollTrigger across the unified 520vh scroll track
  useEffect(() => {
    if (!containerRef.current) return;

    const ctx = gsap.context(() => {
      ScrollTrigger.create({
        trigger: containerRef.current,
        start: "top top",
        end: "bottom bottom",
        scrub: 0.6,
        onUpdate: (self) => {
          setProgress(self.progress);
        },
      });
    }, containerRef);

    return () => ctx.revert();
  }, []);

  // Mouse tilt tracking in Hero phase
  const handleMouseMove = (e: React.MouseEvent<HTMLDivElement>) => {
    if (reducedMotion || progress > 0.28) return;
    const { clientX, clientY } = e;
    const x = (clientX / window.innerWidth) * 2 - 1;
    const y = (clientY / window.innerHeight) * 2 - 1;
    setMousePos({ x, y });
  };

  const handleMouseLeave = () => {
    setMousePos({ x: 0, y: 0 });
  };

  // Compute active stage index (1 to 4) in storytelling phase
  const activeStage = useMemo(() => {
    if (progress < 0.48) return 1;
    if (progress < 0.68) return 2;
    if (progress < 0.86) return 3;
    return 4;
  }, [progress]);

  // Determine dark mode state for typography and lighting
  const isDark = progress >= 0.64;
  const currentStage = STORY_STAGES[activeStage - 1] ?? STORY_STAGES[0];

  // Opacity & transform calculations for seamless transitions
  const heroVisibility = Math.max(0, 1 - progress / 0.26);
  const heroHeadlineY = -progress * 300;
  const heroHeadlineScale = 1 + progress * 0.12;

  const storyVisibility = Math.max(0, Math.min(1, (progress - 0.26) / 0.1));

  // Jump to specific stage
  const scrollToStage = (stageNum: number) => {
    if (!containerRef.current) return;
    const offsets = [0.35, 0.55, 0.74, 0.92];
    const targetProgress = offsets[stageNum - 1] ?? 0.35;
    const totalScroll = containerRef.current.offsetHeight - window.innerHeight;
    const targetY = containerRef.current.offsetTop + totalScroll * targetProgress;
    window.scrollTo({ top: targetY, behavior: "smooth" });
  };

  return (
    <div
      ref={containerRef}
      onMouseMove={handleMouseMove}
      onMouseLeave={handleMouseLeave}
      className="relative w-full h-[520vh]"
      id="cinematic-experience"
      aria-label="Soleva Cinematic 3D Experience"
    >
      {/* Sticky 100vh Viewport Container */}
      <div
        className="sticky top-0 h-screen w-full overflow-hidden flex flex-col justify-between transition-colors duration-300 select-none"
        style={{ backgroundColor: getInterpolatedBg(progress) }}
      >
        {/* Subtle Architectural Grid Pattern */}
        <div
          className={`absolute inset-0 bg-grid-ruler pointer-events-none transition-opacity duration-700 ${
            isDark ? "opacity-10 invert" : "opacity-20"
          }`}
        />

        {/* ========================================================================= */}
        {/* LAYER 0 (z-0): GIANT BACKGROUND EDITORIAL HEADLINE (OVERLAPPED BY 3D SHOE) */}
        {/* ========================================================================= */}
        <div
          className="absolute inset-0 flex flex-col items-center justify-center pointer-events-none select-none z-0 px-4"
          style={{
            opacity: heroVisibility,
            transform: `translateY(${heroHeadlineY}px) scale(${heroHeadlineScale})`,
            transition: reducedMotion ? "none" : "opacity 0.2s ease-out, transform 0.2s ease-out",
          }}
        >
          <div className="text-center overflow-hidden">
            <h1 className="text-[clamp(4.2rem,11.8vw,13.5rem)] font-black uppercase tracking-[-0.045em] leading-[0.82] text-[#111111] flex flex-col">
              <span
                className="transition-all duration-1000 ease-[cubic-bezier(0.16,1,0.3,1)]"
                style={{
                  opacity: isLoaded ? 1 : 0,
                  transform: isLoaded ? "translateY(0)" : "translateY(100%)",
                  transitionDelay: "0.2s",
                }}
              >
                CHUYỂN ĐỘNG
              </span>
              <span
                className="text-[#82827A] transition-all duration-1000 ease-[cubic-bezier(0.16,1,0.3,1)]"
                style={{
                  opacity: isLoaded ? 1 : 0,
                  transform: isLoaded ? "translateY(0)" : "translateY(100%)",
                  transitionDelay: "0.38s",
                }}
              >
                KHÔNG GIỚI HẠN.
              </span>
            </h1>
          </div>
        </div>

        {/* ========================================================================= */}
        {/* LAYER 1 (z-10): THE SAME PERSISTENT 3D SHOE CANVAS (DOMINANT 45-55% WIDTH) */}
        {/* ========================================================================= */}
        <div className="absolute inset-0 flex items-center justify-center z-10 pointer-events-none">
          <div
            className="w-full h-full max-w-[1400px] max-h-[900px] transition-all duration-1000 ease-[cubic-bezier(0.16,1,0.3,1)]"
            style={{
              opacity: isLoaded ? 1 : 0,
              transform: isLoaded ? "scale(1)" : "scale(0.85)",
              transitionDelay: "0.45s",
            }}
          >
            <ShoeScene
              mousePos={mousePos}
              cinematicProgress={progress}
              isDark={isDark}
              scale={1.0}
              className="w-full h-full"
            />
          </div>
        </div>

        {/* ========================================================================= */}
        {/* LAYER 2 (z-20): FOREGROUND UI, LABELS, COMMERCE CTA & STORYTELLING OVERLAYS*/}
        {/* ========================================================================= */}

        {/* TOP BAR: Minimal Editorial Header */}
        <header className="relative z-20 w-full max-w-[1720px] mx-auto p-6 sm:px-12 flex items-center justify-between text-xs font-mono uppercase tracking-[0.2em]">
          <div
            className={`flex items-center gap-2 transition-colors duration-500 ${
              isDark ? "text-[#A0A09A]" : "text-[#737985]"
            }`}
          >
            <span
              className={`w-2 h-2 rounded-full animate-pulse ${
                isDark ? "bg-white" : "bg-[#111111]"
              }`}
            />
            <span>SOLEVA // GEN-4 KINETIC</span>
          </div>

          <div
            className={`hidden sm:inline-block transition-colors duration-500 ${
              isDark ? "text-[#A0A09A]" : "text-[#737985]"
            }`}
          >
            BỘ SƯU TẬP 2026
          </div>
        </header>

        {/* HERO FOREGROUND (Description + Commerce CTA + Scroll Cue) */}
        <div
          className="relative z-20 w-full max-w-[1720px] mx-auto px-6 sm:px-12 pb-8 flex flex-col sm:flex-row items-end justify-between gap-6 pointer-events-none"
          style={{
            opacity: heroVisibility,
            transform: `translateY(${-progress * 150}px)`,
            pointerEvents: heroVisibility > 0.4 ? "auto" : "none",
            transition: reducedMotion ? "none" : "opacity 0.2s ease-out, transform 0.2s ease-out",
          }}
        >
          {/* Hero Subtitle Description */}
          <div className="max-w-md space-y-2">
            <p
              className="text-sm sm:text-base text-[#555A63] font-normal leading-relaxed transition-all duration-800 ease-[cubic-bezier(0.16,1,0.3,1)]"
              style={{
                opacity: isLoaded ? 1 : 0,
                transform: isLoaded ? "translateY(0)" : "translateY(24px)",
                transitionDelay: "0.75s",
              }}
            >
              Phom dáng mới cho từng nhịp chuyển động. Sự giao thoa giữa cơ học bàn chân, đệm khí
              Nitro-Air phản hồi và thiết kế thời trang đương đại.
            </p>
          </div>

          {/* Commerce CTA & Scroll Indicator */}
          <div
            className="flex items-center gap-6 flex-wrap transition-all duration-800 ease-[cubic-bezier(0.16,1,0.3,1)]"
            style={{
              opacity: isLoaded ? 1 : 0,
              transform: isLoaded ? "translateY(0)" : "translateY(24px)",
              transitionDelay: "0.95s",
            }}
          >
            <MagneticButton>
              <Link
                to="/san-pham"
                style={{ color: "#ffffff" }}
                className="group inline-flex items-center gap-3 bg-[#111111] !text-white px-8 py-4 rounded-full font-mono text-xs uppercase tracking-widest font-bold hover:bg-black hover:scale-105 active:scale-95 transition-all shadow-2xl cursor-pointer"
              >
                <span style={{ color: "#ffffff" }}>KHÁM PHÁ BỘ SƯU TẬP</span>
                <ArrowRight size={16} className="text-white transition-transform duration-300 group-hover:translate-x-1" />
              </Link>
            </MagneticButton>

            <div className="hidden lg:flex items-center gap-2 text-xs font-mono text-[#737985] uppercase tracking-widest">
              <span>CUỘN ĐỂ KHÁM PHÁ</span>
              <ChevronDown size={14} className="animate-bounce text-[#111111]" />
            </div>
          </div>
        </div>

        {/* ========================================================================= */}
        {/* STORYTELLING OVERLAYS (Fades in when scrolling past Hero, progress > 0.28) */}
        {/* ========================================================================= */}
        {progress > 0.22 && (
          <div
            className="absolute inset-0 pointer-events-none z-20 flex flex-col justify-between p-6 sm:p-12"
            style={{
              opacity: storyVisibility,
              transition: reducedMotion ? "none" : "opacity 0.3s ease-out",
            }}
          >
            {/* Top Empty Space to align with header */}
            <div className="h-10" />

            {/* Central Stage Typography & Annotations Area */}
            <div className="w-full max-w-[1720px] mx-auto grid grid-cols-1 lg:grid-cols-12 gap-8 items-center my-auto">
              {/* Left / Right Alternating Typography */}
              <div
                className={`space-y-4 pointer-events-auto transition-all duration-500 ${
                  activeStage === 3
                    ? "lg:col-start-7 lg:col-span-6 lg:pl-10"
                    : "lg:col-span-6 lg:pr-10"
                }`}
              >
                <span
                  className={`inline-block text-xs font-mono tracking-widest px-3.5 py-1.5 rounded-full font-bold uppercase transition-colors duration-500 ${
                    isDark
                      ? "text-white bg-white/10 border border-white/20"
                      : "text-[#111111] bg-black/5 border border-black/10"
                  }`}
                >
                  {currentStage.tag}
                </span>

                <h2
                  className={`text-3xl sm:text-5xl lg:text-6xl font-black uppercase tracking-[-0.035em] leading-[0.94] transition-colors duration-500 ${
                    isDark ? "text-white" : "text-[#111111]"
                  }`}
                >
                  {currentStage.title}
                </h2>

                <p
                  className={`text-sm sm:text-base font-normal leading-relaxed max-w-md transition-colors duration-500 ${
                    isDark ? "text-[#A0A09A]" : "text-[#555A63]"
                  }`}
                >
                  {currentStage.desc}
                </p>

                {/* Stage 4 Final Product CTA */}
                {activeStage === 4 && currentStage.cta && (
                  <div className="pt-4 animate-fadeIn">
                    <Link
                      to={`/san-pham/${currentStage.cta.slug}`}
                      style={{ color: isDark ? "#000000" : "#ffffff" }}
                      className={`inline-flex items-center gap-3 px-8 py-4 rounded-full font-mono text-xs uppercase tracking-widest font-bold transition-all duration-300 shadow-2xl hover:scale-105 ${
                        isDark
                          ? "bg-white !text-black hover:bg-[#EAEAEA]"
                          : "bg-[#111111] !text-white hover:bg-black"
                      }`}
                    >
                      <span>{currentStage.cta.text}</span>
                      <ArrowRight size={16} />
                    </Link>
                  </div>
                )}
              </div>
            </div>

            {/* Restrained Technical Annotation Callout Line */}
            <div
              className="hidden lg:flex items-center gap-3 absolute pointer-events-none transition-all duration-700"
              style={{
                top: currentStage.annotPos.top,
                ...(currentStage.annotPos.right ? { right: currentStage.annotPos.right } : {}),
                ...(currentStage.annotPos.left ? { left: currentStage.annotPos.left } : {}),
              }}
            >
              <div
                className={`w-2.5 h-2.5 rounded-full animate-ping ${
                  isDark ? "bg-white" : "bg-[#111111]"
                }`}
              />
              <div
                className={`w-16 h-px ${
                  isDark ? "bg-white/40" : "bg-[#111111]/30"
                }`}
              />
              <span
                className={`text-[11px] font-mono tracking-widest uppercase px-3 py-1 rounded backdrop-blur-md border ${
                  isDark
                    ? "bg-white/10 text-white border-white/20"
                    : "bg-white/80 text-[#111111] border-[#111111]/15"
                }`}
              >
                {currentStage.annotation}
              </span>
            </div>

            {/* Bottom Status & Instruction */}
            <div
              className={`w-full max-w-[1720px] mx-auto flex items-center justify-between text-xs font-mono uppercase tracking-widest pt-4 border-t transition-colors duration-500 ${
                isDark ? "text-[#737985] border-white/15" : "text-[#737985] border-[#E5E7EB]"
              }`}
            >
              <span>CHẾ ĐỘ BÓC TÁCH CÔNG NGHỆ</span>
              <span className="hidden sm:inline-block">TIẾP TỤC CUỘN ĐỂ KHÁM PHÁ CHI TIẾT</span>
              <span>GIAI ĐOẠN 0{activeStage} // 04</span>
            </div>
          </div>
        )}

        {/* ========================================================================= */}
        {/* MINIMAL VERTICAL STAGE INDICATOR (01 ● | 02 ○ | 03 ○ | 04 ○)              */}
        {/* ========================================================================= */}
        {progress > 0.22 && (
          <aside
            className="fixed left-4 sm:left-10 top-1/2 -translate-y-1/2 z-30 flex flex-col items-center pointer-events-auto transition-opacity duration-500"
            style={{
              opacity: storyVisibility,
            }}
            aria-label="Chỉ mục giai đoạn câu chuyện"
          >
            <div className="flex flex-col items-center space-y-4 font-mono text-[11px]">
              {STORY_STAGES.map((s, idx) => {
                const isActive = activeStage === s.id;
                const isPast = activeStage > s.id;

                return (
                  <React.Fragment key={s.id}>
                    <button
                      type="button"
                      onClick={() => scrollToStage(s.id)}
                      className={`flex items-center gap-2.5 transition-all duration-300 group cursor-pointer ${
                        isActive
                          ? isDark
                            ? "text-white font-bold scale-110"
                            : "text-[#111111] font-bold scale-110"
                          : isDark
                          ? "text-[#666660] hover:text-white"
                          : "text-[#9E9E98] hover:text-[#111111]"
                      }`}
                      aria-label={`Đi tới giai đoạn 0${s.id}`}
                    >
                      <span className="w-5 text-right">0{s.id}</span>
                      <span
                        className={`w-3 h-3 rounded-full flex items-center justify-center border transition-all ${
                          isActive
                            ? isDark
                              ? "bg-white border-white ring-2 ring-white/30"
                              : "bg-[#111111] border-[#111111] ring-2 ring-black/20"
                            : isPast
                            ? isDark
                              ? "bg-white/40 border-white/40"
                              : "bg-black/30 border-black/30"
                            : isDark
                            ? "border-white/30 bg-transparent"
                            : "border-black/20 bg-transparent"
                        }`}
                      />
                    </button>

                    {idx < STORY_STAGES.length - 1 && (
                      <div
                        className={`w-px h-6 transition-colors duration-500 ${
                          isDark ? "bg-white/20" : "bg-black/15"
                        }`}
                      />
                    )}
                  </React.Fragment>
                );
              })}
            </div>
          </aside>
        )}
      </div>
    </div>
  );
}
