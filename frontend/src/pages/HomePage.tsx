import { CinematicIntro } from "@/components/home/CinematicIntro";
import { ProductPhilosophy } from "@/components/home/ProductPhilosophy";
import { MotionMarquee } from "@/components/home/MotionMarquee";
import { BestSellers } from "@/components/home/BestSellers";
import { CategorySection } from "@/components/home/CategorySection";
import { BrandStatement } from "@/components/home/BrandStatement";
import { FinalCTA } from "@/components/home/FinalCTA";

export default function HomePage() {
  return (
    <div
      className="home-page min-h-screen bg-white text-[#111111] overflow-x-hidden selection:bg-[#111111] selection:text-white"
    >
      <CinematicIntro />

      <CategorySection />

      {/* Section 2: Product Philosophy (55% Photography / 45% Content, 01 Nhẹ - 02 Thoáng - 03 Êm) */}
      <ProductPhilosophy />

      {/* Kinetic Marquee Ticker (Dòng chữ đang chạy) */}
      <MotionMarquee />

      {/* Section 3: Best Sellers */}
      <BestSellers />

      {/* Section 5: Brand Statement */}
      <BrandStatement />

      {/* Section 6: Final Cinematic CTA */}
      <FinalCTA />
    </div>
  );
}
