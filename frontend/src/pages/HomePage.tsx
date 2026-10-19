import { CinematicIntro } from "@/components/home/CinematicIntro";
import { SolevaSections } from "@/components/home/verdant/SolevaSections";

export default function HomePage() {
  return (
    <div className="home-page min-h-screen bg-white text-[#111111] selection:bg-[#262e1a] selection:text-white">
      <CinematicIntro />
      <SolevaSections />
    </div>
  );
}
