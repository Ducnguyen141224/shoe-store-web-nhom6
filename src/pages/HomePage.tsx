import { ArrowRight, ChevronDown, ChevronLeft, ChevronRight, Headphones, Pause, Play, RotateCcw, ShieldCheck, Truck } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { CategoryMedia } from "@/components/store/product-media";
import { ProductCard } from "@/components/store/product-card";
import { products } from "@/data/products";
import { useScrollReveal } from "@/hooks/use-scroll-reveal";

const categories = [
  { name: "Nam", href: "/san-pham?gioi-tinh=nam", index: 0 as const },
  { name: "Nữ", href: "/san-pham?gioi-tinh=nu", index: 1 as const },
  { name: "Chạy bộ", href: "/san-pham?danh-muc=chay-bo", index: 2 as const },
  { name: "Court", href: "/san-pham?danh-muc=thoi-trang", index: 3 as const },
];

const values = [
  [Truck, "Miễn phí vận chuyển", "Đơn từ 1.500.000đ"],
  [RotateCcw, "Đổi trả dễ dàng", "Trong vòng 14 ngày"],
  [ShieldCheck, "Thanh toán an toàn", "Thông tin được bảo vệ"],
  [Headphones, "Hỗ trợ khách hàng", "08:00-22:00 hằng ngày"],
] as const;

const heroSlides = [
  { kind: "photo", className: "", alt: "Giày chạy bộ kỹ thuật màu xám trắng trong phòng thiết kế SOLEVA" },
  { kind: "sheet", className: "hero-sheet-0", alt: "Phong cách giày SOLEVA dành cho nam trong không gian kiến trúc hiện đại" },
  { kind: "sheet", className: "hero-sheet-1", alt: "Phong cách giày SOLEVA dành cho nữ với trang phục thể thao sáng màu" },
  { kind: "sheet", className: "hero-sheet-2", alt: "Giày chạy bộ SOLEVA chuyển động trên đường chạy thành phố" },
] as const;

export default function HomePage() {
  const pageRef = useRef<HTMLDivElement>(null);
  const heroRef = useRef<HTMLElement>(null);
  const [activeSlide, setActiveSlide] = useState(0);
  const [isPaused, setIsPaused] = useState(false);
  const [isInteracting, setIsInteracting] = useState(false);
  const [isHeroVisible, setIsHeroVisible] = useState(true);
  const [isDocumentVisible, setIsDocumentVisible] = useState(true);
  const [prefersReducedMotion, setPrefersReducedMotion] = useState(() => window.matchMedia("(prefers-reduced-motion: reduce)").matches);
  useScrollReveal(pageRef);

  useEffect(() => {
    const hero = heroRef.current;
    if (!hero || !("IntersectionObserver" in window)) return;

    const observer = new IntersectionObserver(
      ([entry]) => setIsHeroVisible(entry.isIntersecting),
      { threshold: 0.2 },
    );
    observer.observe(hero);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    const handleVisibility = () => setIsDocumentVisible(!document.hidden);
    document.addEventListener("visibilitychange", handleVisibility);
    return () => document.removeEventListener("visibilitychange", handleVisibility);
  }, []);

  useEffect(() => {
    const media = window.matchMedia("(prefers-reduced-motion: reduce)");
    const handleChange = () => setPrefersReducedMotion(media.matches);
    media.addEventListener("change", handleChange);
    return () => media.removeEventListener("change", handleChange);
  }, []);

  useEffect(() => {
    if (isPaused || isInteracting || !isHeroVisible || !isDocumentVisible || prefersReducedMotion) return;
    const timer = window.setInterval(
      () => setActiveSlide((current) => (current + 1) % heroSlides.length),
      7000,
    );
    return () => window.clearInterval(timer);
  }, [isDocumentVisible, isHeroVisible, isInteracting, isPaused, prefersReducedMotion]);

  const showPreviousSlide = () => setActiveSlide((current) => (current - 1 + heroSlides.length) % heroSlides.length);
  const showNextSlide = () => setActiveSlide((current) => (current + 1) % heroSlides.length);

  return (
    <div ref={pageRef} className="home-page">
      <div className="page-scroll-progress" aria-hidden="true" />

      <section ref={heroRef} className="home-hero hero-banner" aria-labelledby="hero-title" onFocusCapture={() => setIsInteracting(true)} onBlurCapture={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setIsInteracting(false); }}>
        <div className="hero-media">
          {heroSlides.map((slide, index) => (
            <div className="hero-slide" data-active={activeSlide === index} aria-hidden={activeSlide !== index} key={slide.alt}>
              {slide.kind === "photo" ? (
                <img src="/images/hero-lab-sneaker.png" alt={slide.alt} className="hero-image" />
              ) : (
                <div role="img" aria-label={slide.alt} className={`hero-slide-sheet ${slide.className}`} />
              )}
            </div>
          ))}
        </div>
        <div className="hero-scrim" />
        <div className="hero-scanline" aria-hidden="true" />
        <div className="measure-rail" aria-hidden="true"><span>300</span><span>250</span><span>200</span><span>150</span><span>100</span><span>50</span><span>00</span></div>
        <div className="shell hero-inner">
          <div className="hero-copy">
            <h1 id="hero-title"><span>ĐI THEO</span><span>CÁCH BẠN</span></h1>
            <p>Phom dáng mới cho từng nhịp chuyển động.</p>
            <div className="hero-actions">
              <Link to="/san-pham" className="hero-cta hero-cta-primary">Khám phá ngay <ArrowRight size={19} aria-hidden="true" /></Link>
              <a href="#bo-suu-tap" className="hero-cta hero-cta-secondary">Bộ sưu tập mới</a>
            </div>
          </div>
          <a className="hero-scroll-cue" href="#bo-suu-tap">
            <span>Cuộn để khám phá</span>
            <ChevronDown size={18} aria-hidden="true" />
          </a>
          <div className="hero-spec" aria-label="Thông số mẫu giày hero">
            <span>LAST: SVL-02</span><span>UPPER: MESH / SUEDE</span><span>OUTSOLE: EVA / RUBBER</span><span>SIZE: 36-44</span>
          </div>
        </div>
        <div className="hero-carousel-controls" role="group" aria-label="Điều khiển ảnh banner">
          <button type="button" className="hero-carousel-button" onClick={showPreviousSlide} aria-label="Ảnh banner trước"><ChevronLeft size={18} aria-hidden="true" /></button>
          <div className="hero-carousel-dots" aria-label={`Ảnh ${activeSlide + 1} trên ${heroSlides.length}`}>
            {heroSlides.map((slide, index) => <button type="button" data-active={activeSlide === index} onClick={() => setActiveSlide(index)} aria-label={`Hiển thị ảnh ${index + 1}`} aria-current={activeSlide === index ? "true" : undefined} key={slide.alt} />)}
          </div>
          <button type="button" className="hero-carousel-button" onClick={showNextSlide} aria-label="Ảnh banner tiếp theo"><ChevronRight size={18} aria-hidden="true" /></button>
          <button type="button" className="hero-carousel-button" onClick={() => setIsPaused((value) => !value)} aria-label={isPaused ? "Tiếp tục tự chuyển ảnh" : "Tạm dừng tự chuyển ảnh"}>{isPaused ? <Play size={17} aria-hidden="true" /> : <Pause size={17} aria-hidden="true" />}</button>
          <span className="sr-only" aria-live="polite">Đang hiển thị ảnh {activeSlide + 1} trên {heroSlides.length}</span>
        </div>
      </section>

      <div className="hero-motion-strip" aria-label="Tinh thần thiết kế SOLEVA">
        <span>CHUYỂN ĐỘNG</span><i aria-hidden="true" /><span>PHOM DÁNG</span><i aria-hidden="true" /><span>VẬT LIỆU</span><i aria-hidden="true" /><span>CÁ TÍNH</span>
      </div>

      <section id="bo-suu-tap" className="category-band" aria-labelledby="category-title">
        <div className="shell section-head" data-reveal="title"><h2 id="category-title" className="section-title">Chọn chuyển động của bạn</h2></div>
        <div className="category-grid" data-reveal="stagger">
          {categories.map((category) => (
            <Link className="category-card" to={category.href} key={category.name}>
              <CategoryMedia index={category.index} alt={`Bộ sưu tập giày ${category.name}`} />
              <span className="category-overlay"><strong>{category.name}</strong><span>Khám phá <ArrowRight size={17} aria-hidden="true" /></span></span>
            </Link>
          ))}
        </div>
      </section>

      <section className="page-block" aria-labelledby="new-title">
        <div className="shell">
          <div className="section-heading-row" data-reveal="title"><h2 id="new-title" className="section-title">Sản phẩm mới</h2><Link to="/san-pham?sap-xep=moi" className="text-link">Xem tất cả <ArrowRight size={17} aria-hidden="true" /></Link></div>
          <div className="product-grid" data-reveal="stagger">{products.slice(0, 4).map((product) => <ProductCard product={product} key={product.id} />)}</div>
        </div>
      </section>

      <section className="running-banner" aria-labelledby="running-title" data-reveal="banner">
        <CategoryMedia index={2} alt="Vận động viên chạy với giày SOLEVA trên đường chạy thành phố" />
        <div className="running-copy" data-reveal="title">
          <h2 id="running-title">RUN FURTHER</h2>
          <p>Đệm nhẹ, chuyển bước mượt, sẵn sàng cho quãng đường tiếp theo.</p>
          <Link to="/san-pham?danh-muc=chay-bo" className="hero-cta hero-cta-primary">Khám phá Running <ArrowRight size={19} aria-hidden="true" /></Link>
        </div>
      </section>

      <section className="page-block best-band" aria-labelledby="best-title">
        <div className="shell">
          <div className="section-heading-row" data-reveal="title"><h2 id="best-title" className="section-title">Bán chạy nhất</h2><p className="body-copy">Những phom giày được chọn nhiều nhất tuần này.</p></div>
          <div className="product-grid product-grid-offset" data-reveal="stagger">{products.filter((product) => product.status === "bestseller").concat(products.slice(4, 5)).map((product) => <ProductCard product={product} key={product.id} />)}</div>
        </div>
      </section>

      <section className="shell value-row" aria-label="Quyền lợi mua sắm" data-reveal="stagger">
        {values.map(([Icon, title, detail]) => (
          <div className="value-item" key={title}><Icon size={23} strokeWidth={1.7} aria-hidden="true" /><div><strong>{title}</strong><span>{detail}</span></div></div>
        ))}
      </section>
    </div>
  );
}
