import { useLayoutEffect, useRef } from "react";
import { Link } from "react-router-dom";
import { ArrowUpRight } from "lucide-react";
import gsap from "gsap";
import { ScrollTrigger } from "gsap/ScrollTrigger";
import { useReducedMotion } from "@/hooks/useReducedMotion";

gsap.registerPlugin(ScrollTrigger);

const editorialCategories = [
  { title: "Nhịp phố", subtitle: "Giày nam. Đường nét gọn, phong cách riêng.", tag: "01 / GIÀY NAM",
    href: "/san-pham?gioi-tinh=nam", image: "/images/home/hero/hero-campaign-desktop.webp",
    alt: "Sneaker trắng xanh phối cùng trang phục đường phố", position: "72% center" },
  { title: "Tự do từng bước", subtitle: "Giày nữ. Chọn đôi giày theo cách của bạn.", tag: "02 / GIÀY NỮ",
    href: "/san-pham?gioi-tinh=nu", image: "https://images.unsplash.com/photo-1595950653106-6c9ebd614d3a?auto=format&fit=crop&w=900&q=80",
    alt: "Đôi sneaker với các chi tiết màu pastel", position: "center" },
  { title: "Theo nhịp chạy", subtitle: "Giày chạy bộ. Sẵn sàng cho hành trình tiếp theo.", tag: "03 / CHẠY BỘ",
    href: "/san-pham?danh-muc=chay-bo", image: "/images/home/hero/soleva-court-desktop.webp",
    alt: "Giày chạy bộ trên sân thể thao đô thị", position: "38% center" },
  { title: "Dấu ấn của bạn", subtitle: "Giày thời trang. Một đôi giày, nhiều cách phối.", tag: "04 / THỜI TRANG",
    href: "/san-pham?danh-muc=thoi-trang", image: "https://images.unsplash.com/photo-1556906781-9a412961c28c?auto=format&fit=crop&w=900&q=80",
    alt: "Sneaker thời trang trong một bản phối đường phố", position: "center 65%" },
];

export function CategorySection() {
  const rootRef = useRef<HTMLElement>(null);
  const reducedMotion = useReducedMotion();

  useLayoutEffect(() => {
    if (!rootRef.current || reducedMotion) return;
    const media = gsap.matchMedia();
    media.add({ desktop: "(min-width: 768px)", mobile: "(max-width: 767px)" }, context => {
      const desktop = context.conditions?.desktop;
      gsap.fromTo(".collection-heading", { y: 44, autoAlpha: 0 }, {
        y: 0, autoAlpha: 1, duration: 0.7, ease: "power2.out",
        scrollTrigger: { trigger: ".collection-inner", start: "top 92%", once: true },
      });
      gsap.utils.toArray<HTMLElement>(".collection-item").forEach((item, index) => {
        const card = item.querySelector(".collection-editorial");
        const image = item.querySelector("img");
        if (!card || !image) return;
        // The stationary wrapper keeps scroll measurements independent of the animated card.
        gsap.fromTo(card, { autoAlpha: 0 }, {
          autoAlpha: 1, duration: 0.75, ease: "power2.out",
          scrollTrigger: { trigger: item, start: "top 94%", once: true },
        });
        gsap.fromTo(card, { y: desktop ? (index % 2 ? 130 : 100) : 56 }, {
          y: desktop ? (index % 2 ? -60 : -40) : -24, ease: "none",
          scrollTrigger: { trigger: item, start: "top bottom", end: "bottom top", scrub: 0.45 },
        });
        gsap.fromTo(image, { yPercent: desktop ? -6 : -4, scale: desktop ? 1.16 : 1.12 }, {
          yPercent: desktop ? 6 : 4, ease: "none",
          scrollTrigger: { trigger: item, start: "top bottom", end: "bottom top", scrub: 0.45 },
        });
      });
    }, rootRef);
    return () => media.revert();
  }, [reducedMotion]);

  return (
    <section ref={rootRef} className="collection-section" id="category-section" aria-labelledby="collection-title">
      <div className="collection-inner">
        <div className="collection-heading">
          <div><span className="collection-eyebrow">SOLEVA / BỘ SƯU TẬP</span>
            <h2 id="collection-title">Mỗi bước chân.<br /><span>Một chất riêng.</span></h2></div>
          <p>Từ những góc phố quen đến cung đường mới.<br />Tìm đôi giày dành cho nhịp sống của bạn.</p>
        </div>
        <div className="collection-grid">
          {editorialCategories.map(category => <div className="collection-item" key={category.tag}>
            <Link className="collection-editorial" to={category.href}>
              <div className="collection-image">
                <img src={category.image} alt={category.alt} style={{ objectPosition: category.position }}
                  width="900" height="1100" loading="lazy" decoding="async" />
                <span className="collection-tag">{category.tag}</span>
                <span className="collection-arrow" aria-hidden="true"><ArrowUpRight size={24} /></span>
              </div>
              <div className="collection-caption"><h3>{category.title}</h3><ArrowUpRight size={20} aria-hidden="true" /></div>
              <p>{category.subtitle}</p>
            </Link>
          </div>)}
        </div>
        <Link className="collection-all" to="/san-pham">Xem tất cả sản phẩm <ArrowUpRight size={19} aria-hidden="true" /></Link>
      </div>
    </section>
  );
}
