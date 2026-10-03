import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { ArrowRight } from "lucide-react";
import { MagneticButton } from "@/components/motion/MagneticButton";
import { useReducedMotion } from "@/hooks/useReducedMotion";

export function FinalCTA() {
  const visualRef = useRef<HTMLDivElement>(null);
  const reducedMotion = useReducedMotion();
  const [isVisible, setIsVisible] = useState(true);

  useEffect(() => {
    const visual = visualRef.current;
    if (!visual || !("IntersectionObserver" in window)) return;

    const observer = new IntersectionObserver(
      ([entry]) => setIsVisible(entry.isIntersecting),
      { rootMargin: "160px 0px", threshold: 0.01 },
    );
    observer.observe(visual);
    return () => observer.disconnect();
  }, []);

  return (
    <section className="relative w-full min-h-[80svh] bg-[#F8F9FA] text-[#111111] overflow-hidden flex flex-col justify-between p-8 sm:p-16 select-none border-t border-[#E5E7EB]">
      {/* Background Architectural Grid Pattern */}
      <div className="absolute inset-0 bg-grid-ruler opacity-20 pointer-events-none" />

      {/* Top Meta */}
      <div className="w-full max-w-[1720px] mx-auto flex items-center justify-between font-mono text-xs uppercase tracking-[0.2em] text-[#737985] z-10">
        <span>CHƯƠNG CUỐI // 06</span>
        <span>BƯỚC TIẾN MỚI</span>
      </div>

      {/* Central Content */}
      <div className="relative w-full max-w-[1720px] mx-auto flex-1 flex flex-col lg:flex-row items-center justify-between z-10 my-auto py-10 gap-8">
        <div className="lg:w-1/2 space-y-6 text-center lg:text-left">
          <h2 className="text-[clamp(2.8rem,7.5vw,7rem)] font-extrabold uppercase tracking-[-0.025em] leading-[1.05] text-[#111111]">
            TÌM ĐÔI GIÀY
            <br />
            CỦA BẠN.
          </h2>

          <p className="text-base sm:text-lg text-[#555A63] max-w-md font-normal leading-relaxed mx-auto lg:mx-0">
            Sẵn sàng trải nghiệm sự kết hợp hoàn hảo giữa công nghệ đệm Nitro-Air và phom dáng thời trang đương đại.
          </p>

          <div className="pt-4 flex items-center justify-center lg:justify-start">
            <MagneticButton>
              <Link
                to="/san-pham"
                style={{ color: "#ffffff" }}
                className="group inline-flex items-center gap-3 bg-[#111111] !text-white px-10 py-5 rounded-full font-mono text-xs uppercase tracking-widest font-bold hover:bg-black hover:scale-105 active:scale-95 transition-all shadow-xl"
              >
                <span style={{ color: "#ffffff" }}>MUA SẮM BỘ SƯU TẬP</span>
                <ArrowRight size={17} className="text-white transition-transform duration-300 group-hover:translate-x-1" />
              </Link>
            </MagneticButton>
          </div>
        </div>

        {/* Lightweight product visual: compositor-only motion, paused off-screen. */}
        <div
          ref={visualRef}
          className="relative lg:w-1/2 w-full h-[320px] sm:h-[450px] flex items-center justify-center isolate"
        >
          <div
            aria-hidden="true"
            className="absolute h-[78%] max-h-[380px] aspect-square rounded-full border border-[#111111]/[0.07]"
          >
            <div className="absolute inset-[11%] rounded-full border border-dashed border-[#1746E0]/20" />
            <div className="absolute inset-[29%] rounded-full border border-[#111111]/[0.06]" />
            <span className="absolute -right-8 top-1/2 -translate-y-1/2 bg-[#F8F9FA] px-2 font-mono text-[9px] tracking-[0.18em] text-[#737985]">
              NITRO-AIR / 01
            </span>
          </div>

          <div
            className="relative z-10 w-[92%] max-w-[650px] animate-floatSneaker"
            style={{
              animationPlayState: isVisible && !reducedMotion ? "running" : "paused",
              willChange: isVisible && !reducedMotion ? "transform" : "auto",
            }}
          >
            <img
              src="/images/home/soleva-sneaker-cutout-v2.webp"
              alt="Giày sneaker SOLEVA trắng xanh với công nghệ đệm Nitro-Air"
              width="900"
              height="772"
              loading="lazy"
              decoding="async"
              className="h-auto w-full object-contain select-none"
            />
          </div>
        </div>
      </div>

      {/* Bottom Footer Border Indicator */}
      <div className="w-full max-w-[1720px] mx-auto flex items-center justify-between font-mono text-xs text-[#737985] z-10 pt-4 border-t border-[#E5E7EB]">
        <span>PHÒNG NGHIÊN CỨU SOLEVA</span>
        <span>CHẾ TÁC TẠI VIỆT NAM // TIÊU CHUẨN QUỐC TẾ</span>
      </div>
    </section>
  );
}
