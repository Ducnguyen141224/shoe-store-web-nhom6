import { HeroCampaign } from "@/components/home/HeroCampaign";
import { ProductPhilosophy } from "@/components/home/ProductPhilosophy";
import { MotionMarquee } from "@/components/home/MotionMarquee";
import { BestSellers } from "@/components/home/BestSellers";
import { CategorySection } from "@/components/home/CategorySection";
import { BrandStatement } from "@/components/home/BrandStatement";
import { ReviewsSection } from "@/components/home/ReviewsSection";
import { FinalCTA } from "@/components/home/FinalCTA";

export default function HomePage() {
  return (
    <div
      className="home-page min-h-screen bg-white text-[#111111] overflow-x-hidden selection:bg-[#111111] selection:text-white"
    >
      {/* Section 1: Hero Campaign (100svh Editorial Real Shoe Photography) */}
      <HeroCampaign />

      {/* Section 2: Product Philosophy (55% Photography / 45% Content, 01 Nhẹ - 02 Thoáng - 03 Êm) */}
      <ProductPhilosophy />

      {/* Kinetic Marquee Ticker (Dòng chữ đang chạy) */}
      <MotionMarquee />

      {/* 5. Best Sellers (Curated 2D Editorial Photography) */}
      <BestSellers />

      {/* 6. Shop By Category (Large Editorial Perspective Cards) */}
      <CategorySection />

      {/* 7. Brand Statement (Massive Kinetic Typography Reveal) */}
      <BrandStatement />

      {/* 8. Verified Reviews (Clean Community Voices) */}
      <ReviewsSection />

      {/* 9. Final CTA (Find Your Next Pair + Slow 3D Ambient Shoe) */}
      <FinalCTA />
    </div>
  );
}
