import React, { useEffect, useRef, useState } from "react";

interface MotionMarqueeProps {
  className?: string;
}

export function MotionMarquee({ className = "" }: MotionMarqueeProps) {
  const sectionRef = useRef<HTMLDivElement>(null);
  const [isRunning, setIsRunning] = useState(false);
  const line1 = [
    "SOLEVA",
    "BƯỚC ĐI THEO CÁCH BẠN",
    "HIỆU NĂNG VƯỢT TRỘI",
    "PHONG CÁCH ĐƯỜNG PHỐ",
    "ÊM ÁI VÀ BỀN BỈ",
    "THIẾT KẾ ĐỘT PHÁ",
    "TRỌNG LƯỢNG SIÊU NHẸ",
    "ĐỆM KHÍ NITRO-AIR",
  ];

  const line2 = [
    "CHẾ TÁC CHO TỪNG BƯỚC CHUYỂN ĐỘNG",
    "PHIÊN BẢN 2026",
    "PHOM DÁNG CHUẨN XÁC",
    "CÂN BẰNG ĐỘNG LỰC HỌC",
    "CHẤT LƯỢNG KHÔNG THỎA HIỆP",
    "TỐC ĐỘ ĐÔ THỊ",
  ];

  useEffect(() => {
    const section = sectionRef.current;
    if (!section || !("IntersectionObserver" in window)) {
      setIsRunning(true);
      return;
    }

    const observer = new IntersectionObserver(
      ([entry]) => setIsRunning(entry.isIntersecting),
      { rootMargin: "160px 0px", threshold: 0.01 },
    );
    observer.observe(section);
    return () => observer.disconnect();
  }, []);

  return (
    <div
      ref={sectionRef}
      className={`w-full bg-[#111111] text-[#F5F5F0] py-6 sm:py-8 overflow-hidden select-none border-y border-[#262626] ${className}`}
      aria-hidden="true"
    >
      {/* Line 1: Running Left */}
      <div
        className="flex w-[200%] animate-marquee mb-3"
        style={{ animationPlayState: isRunning ? "running" : "paused", willChange: isRunning ? "transform" : "auto" }}
      >
        <div className="flex items-center space-x-8 shrink-0 pr-8 font-mono text-xs sm:text-sm font-bold tracking-[0.25em] uppercase text-[#F5F5F0]">
          {line1.map((item, idx) => (
            <React.Fragment key={idx}>
              <span>{item}</span>
              <span className="text-[#666660]">•</span>
            </React.Fragment>
          ))}
        </div>
        <div className="flex items-center space-x-8 shrink-0 pr-8 font-mono text-xs sm:text-sm font-bold tracking-[0.25em] uppercase text-[#F5F5F0]">
          {line1.map((item, idx) => (
            <React.Fragment key={`rep-${idx}`}>
              <span>{item}</span>
              <span className="text-[#666660]">•</span>
            </React.Fragment>
          ))}
        </div>
      </div>

      {/* Line 2: Running Right (reverse) */}
      <div
        className="flex w-[200%]"
        style={{
          animation: "marquee 32s linear infinite reverse",
          animationPlayState: isRunning ? "running" : "paused",
          willChange: isRunning ? "transform" : "auto",
        }}
      >
        <div className="flex items-center space-x-8 shrink-0 pr-8 font-mono text-xs sm:text-sm font-medium tracking-[0.25em] uppercase text-[#A0A09A]">
          {line2.map((item, idx) => (
            <React.Fragment key={idx}>
              <span>{item}</span>
              <span className="text-[#555550]">—</span>
            </React.Fragment>
          ))}
        </div>
        <div className="flex items-center space-x-8 shrink-0 pr-8 font-mono text-xs sm:text-sm font-medium tracking-[0.25em] uppercase text-[#A0A09A]">
          {line2.map((item, idx) => (
            <React.Fragment key={`rep2-${idx}`}>
              <span>{item}</span>
              <span className="text-[#555550]">—</span>
            </React.Fragment>
          ))}
        </div>
      </div>
    </div>
  );
}
