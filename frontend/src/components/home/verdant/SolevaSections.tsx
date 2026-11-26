import { useEffect, useRef, useState } from "react";
import { AnimatePresence, motion, useReducedMotion, useScroll, useTransform } from "motion/react";
import { ArrowLeft, ArrowRight, ArrowUpRight, ChevronDown, Footprints, Layers3, MoveUpRight, Pause, PersonStanding, Play, Sparkles, Zap } from "lucide-react";
import { Link } from "react-router-dom";
import { ProductMedia } from "@/components/store/product-media";
import { formatPrice } from "@/lib/format";
import { useProductCards } from "@/services/catalog";
import { homeEase, Reveal, RollingText, SectionHeading, ShopLink } from "./HomeMotion";
import "./soleva-verdant.css";

const campaign = "/images/home/hero/soleva-city-crosswalk.jpg";
const sneaker = "/images/home/soleva-sneaker-cutout-v2.webp";

function MovementStatement() {
  const words = ["SOLEVA", "EVERYDAY", "RUNNING", "COURT", "STREET"];
  return <section id="category-section" className="sv-statement scroll-mt-8" aria-labelledby="sv-statement-heading">
    <div className="sv-marquee-label">ĐƯỜNG PHỐ. ĐƯỜNG CHẠY. BẠN.</div>
    <div className="sv-marquee" aria-label="SOLEVA — Everyday, Running, Court, Street">
      <div className="sv-marquee-track" aria-hidden="true">
        {[0, 1, 2].map(copy => <div className="sv-marquee-set" key={copy}>{words.map((word, index) => <span key={word} className={index === 0 ? "sv-marquee-brand" : ""}>
          <span className="sv-marquee-mark">{index % 2 ? <MoveUpRight size={21} /> : <Footprints size={22} />}</span>{word}
        </span>)}</div>)}
      </div>
    </div>
    <Reveal className="sv-statement-body">
      <h2 id="sv-statement-heading">Chúng tôi tin rằng một đôi giày <span>phù hợp</span> có thể biến từng bước chân <span>thường ngày</span> thành chuyển động <span>của riêng bạn.</span></h2>
    </Reveal>
  </section>;
}

const steps = [
  { title: "Chọn phom", text: "Đường chạy hay đường phố. Bắt đầu từ cách bạn muốn chuyển động.", image: "/images/home/hero/soleva-city-preview.webp", alt: "Sneaker trắng xanh dành cho đường phố", href: "/san-pham", speed: 40 },
  { title: "Tìm size", text: "Xem size và màu còn sẵn ngay trong từng trang sản phẩm.", image: "/images/home/story/upper.webp", alt: "Chi tiết thân và dây giày Soleva", href: "/san-pham?danh-muc=chay-bo", speed: 30 },
  { title: "Phối chất riêng", text: "Gam màu tối giản hay một điểm nhấn mới. Bạn là người quyết định.", image: "/images/home/hero/soleva-studio-preview.webp", alt: "Sneaker màu pastel trong studio", href: "/san-pham?danh-muc=thoi-trang", speed: 25 },
  { title: "Sẵn sàng đi", text: "Thêm lựa chọn vào giỏ, hoàn tất đơn hàng và bắt đầu hành trình.", image: "/images/home/hero/soleva-track-preview.webp", alt: "Giày thể thao xanh lime trên đường chạy", href: "/san-pham?danh-muc=the-thao", speed: 20 },
];

function FindYourMovement() {
  const ref = useRef<HTMLElement>(null);
  const reduced = useReducedMotion();
  const { scrollYProgress } = useScroll({ target: ref, offset: ["start end", "end start"] });
  const backgroundY = useTransform(scrollYProgress, [0, 1], ["-5%", "5%"]);
  return <section ref={ref} id="sv-experience" className="sv-process relative isolate overflow-hidden py-24 md:py-28" aria-labelledby="sv-process-heading">
    <motion.img src="/images/hero-lab-sneaker-1280.webp" alt="" loading="lazy" aria-hidden="true" className="sv-process-backdrop" style={{ y: reduced ? 0 : backgroundY }} />
    <div className="sv-process-wash" aria-hidden="true" />
    <div className="sv-container relative z-10">
      <SectionHeading description="Từ lựa chọn đầu tiên đến bước chân tiếp theo. Tìm một đôi giày thật sự thuộc về bạn.">
        <span id="sv-process-heading">Đúng đôi giày.<br /><span className="sv-tone">Đúng nhịp của bạn.</span></span>
      </SectionHeading>
      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4 lg:gap-5">
        {steps.map((step, index) => <Reveal key={step.title} delay={index * 0.12} className="sv-step-card">
          <Link to={step.href} className="sv-step-link" aria-label={`${step.title} — khám phá sản phẩm`}>
            <div className="sv-orbit">
              <div className={`sv-orbit-track sv-orbit-track-${index}`} style={{ animationDuration: `${step.speed}s` }} aria-hidden="true"><span /></div>
              <div className="sv-orbit-photo"><img src={step.image} alt={step.alt} width="180" height="180" loading="lazy" /></div>
            </div>
            <h3 className="mt-8 text-[22px] font-bold tracking-tight">{step.title}</h3>
            <p className="mt-3 text-[15px] leading-relaxed text-[var(--sv-muted)]">{step.text}</p>
            <ArrowUpRight className="sv-step-arrow" size={17} aria-hidden="true" />
          </Link>
        </Reveal>)}
      </div>
    </div>
  </section>;
}

function EverydaySelection() {
  const carousel = useRef<HTMLDivElement>(null);
  const interactionUntil = useRef(0);
  const reduced = useReducedMotion();
  const [paused, setPaused] = useState(false);
  const [edges, setEdges] = useState({ previous: false, next: true });
  const query = useProductCards({ size: 5, sort: "newest" });
  const selection = query.data?.items ?? [];
  useEffect(() => {
    const rail = carousel.current;
    if (!rail) return;
    const updateEdges = () => {
      const previous = rail.scrollLeft > 2;
      const next = rail.scrollLeft + rail.clientWidth < rail.scrollWidth - 2;
      setEdges(current => current.previous === previous && current.next === next ? current : { previous, next });
    };
    const observer = new ResizeObserver(updateEdges);
    observer.observe(rail);
    rail.addEventListener("scroll", updateEdges, { passive: true });
    const frame = requestAnimationFrame(updateEdges);
    return () => { observer.disconnect(); rail.removeEventListener("scroll", updateEdges); cancelAnimationFrame(frame); };
  }, [selection.length]);
  useEffect(() => {
    const rail = carousel.current;
    const section = rail?.closest("section");
    if (!rail || !section || reduced || paused) return;
    let frame = 0;
    let lastTime = 0;
    let position = rail.scrollLeft;
    let direction = 1;
    let visible = false;
    let hovered = false;
    let focused = section.contains(document.activeElement);
    interactionUntil.current = performance.now() + 1200;
    const stop = () => { cancelAnimationFrame(frame); frame = 0; lastTime = 0; };
    const tick = (time: number) => {
      const elapsed = lastTime ? Math.min(time - lastTime, 40) : 0;
      lastTime = time;
      if (time >= interactionUntil.current) {
        // Keep fractional progress at low speeds; reconcile touch and button scrolling.
        if (Math.abs(rail.scrollLeft - position) > 2) position = rail.scrollLeft;
        const limit = rail.scrollWidth - rail.clientWidth;
        position = Math.max(0, Math.min(limit, position + direction * elapsed * .022));
        rail.scrollLeft = position;
        if (position >= limit) direction = -1;
        else if (position <= 0) direction = 1;
      } else position = rail.scrollLeft;
      frame = requestAnimationFrame(tick);
    };
    const sync = () => {
      stop();
      if (visible && !document.hidden && !hovered && !focused) frame = requestAnimationFrame(tick);
    };
    const enter = () => { hovered = true; sync(); };
    const leave = () => { hovered = false; sync(); };
    const focusIn = () => { focused = true; sync(); };
    const focusOut = (event: FocusEvent) => { focused = section.contains(event.relatedTarget as Node | null); sync(); };
    const interact = () => { interactionUntil.current = performance.now() + 3500; };
    const observer = new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; sync(); });
    observer.observe(rail);
    section.addEventListener("mouseenter", enter);
    section.addEventListener("mouseleave", leave);
    section.addEventListener("focusin", focusIn);
    section.addEventListener("focusout", focusOut);
    rail.addEventListener("pointerdown", interact, { passive: true });
    rail.addEventListener("wheel", interact, { passive: true });
    document.addEventListener("visibilitychange", sync);
    return () => {
      stop();
      observer.disconnect();
      section.removeEventListener("mouseenter", enter);
      section.removeEventListener("mouseleave", leave);
      section.removeEventListener("focusin", focusIn);
      section.removeEventListener("focusout", focusOut);
      rail.removeEventListener("pointerdown", interact);
      rail.removeEventListener("wheel", interact);
      document.removeEventListener("visibilitychange", sync);
    };
  }, [paused, reduced]);
  const scroll = (direction: number) => {
    const rail = carousel.current;
    if (!rail) return;
    const card = rail.querySelector<HTMLElement>("article");
    const gap = Number.parseFloat(getComputedStyle(rail).columnGap) || 0;
    interactionUntil.current = performance.now() + 3500;
    rail.scrollBy({ left: direction * ((card?.offsetWidth ?? 350) + gap), behavior: reduced ? "instant" : "smooth" });
  };
  return <section className="sv-products overflow-hidden bg-white py-24 md:py-28" aria-labelledby="sv-products-heading">
    <div className="sv-container">
      <div className="mb-12 flex items-end justify-between gap-6 md:mb-14">
        <Reveal><h2 id="sv-products-heading" className="sv-section-heading max-w-3xl">Đôi giày tiếp theo<br /><span className="sv-tone">của bạn.</span></h2></Reveal>
        <div className="mb-2 flex shrink-0 gap-2">
          {!reduced && <button onClick={() => setPaused(value => !value)} className="sv-round-button" aria-label={paused ? "Tiếp tục chuyển động sản phẩm" : "Tạm dừng chuyển động sản phẩm"} aria-pressed={paused} aria-controls="sv-product-rail">{paused ? <Play size={17} /> : <Pause size={17} />}</button>}
          <button onClick={() => scroll(-1)} disabled={!edges.previous} className="sv-round-button" aria-label="Xem sản phẩm trước" aria-controls="sv-product-rail"><ArrowLeft size={19} /></button>
          <button onClick={() => scroll(1)} disabled={!edges.next} className="sv-round-button" aria-label="Xem sản phẩm tiếp theo" aria-controls="sv-product-rail"><ArrowRight size={19} /></button>
        </div>
      </div>
      <div ref={carousel} id="sv-product-rail" className="sv-product-carousel" role="region" aria-label="Các sản phẩm nổi bật" tabIndex={0}>
        {query.isPending && <p role="status">Đang tải sản phẩm…</p>}
        {query.error && <p role="alert">{query.error.message} <button onClick={() => void query.refetch()}>Thử lại</button></p>}
        {query.data && !selection.length && <p>Chưa có sản phẩm đang bán.</p>}
        {selection.map(product => <article key={product.id} className="sv-product-card group">
          <Link to={`/san-pham/${product.slug}`} className="sv-product-image" aria-label={`Xem ${product.name}`}>
            <ProductMedia index={product.imageIndex} src={product.imageUrl} alt={product.name} className="transition-transform duration-700 group-hover:scale-105" />
            <span className="sv-product-category">{product.category}</span>
            <span className="sv-product-open"><ArrowUpRight size={20} aria-hidden="true" /></span>
          </Link>
          <div className="flex flex-1 flex-col px-5 pb-6 pt-5">
            <div className="mb-5 flex items-center gap-1.5" aria-label={`Màu: ${product.colors.map(color => color.name).join(', ')}`}>
              {product.colors.map(color => <span key={color.name} className="sv-color-swatch" style={{ backgroundColor: color.value }} title={color.name} />)}
              <span className="ml-2 text-xs text-[var(--sv-muted)]">{product.gender}</span>
            </div>
            <Link to={`/san-pham/${product.slug}`}><h3 className="text-[20px] font-semibold tracking-tight">{product.name}</h3></Link>
            <p className="mt-2 min-h-12 text-sm leading-relaxed text-[var(--sv-muted)]">{product.description}</p>
            <div className="mt-auto flex flex-wrap items-baseline gap-3 pt-7 text-[15px] font-semibold tabular-nums"><span>{formatPrice(product.price)}</span>{product.oldPrice && <del className="text-xs font-normal text-[var(--sv-muted)]">{formatPrice(product.oldPrice)}</del>}</div>
          </div>
        </article>)}
      </div>
      <div className="mt-10 flex flex-col items-start justify-between gap-6 border-t border-[var(--sv-line)] pt-8 sm:flex-row sm:items-center">
        <ShopLink to="/san-pham">Khám phá tất cả</ShopLink>
        <p className="max-w-sm text-left text-sm leading-relaxed text-[var(--sv-muted)] sm:text-right">Một nhịp chạy. Một ngày xuống phố.<br />Luôn có một đôi giày dành cho bạn.</p>
      </div>
    </div>
  </section>;
}

const collections = [
  { title: "Giày chạy bộ", text: "Nhẹ và linh hoạt, theo từng nhịp chạy hằng ngày.", href: "/san-pham?danh-muc=chay-bo", icon: Zap },
  { title: "Giày thời trang", text: "Đường nét gọn gàng. Phối theo cách bạn thích.", href: "/san-pham?danh-muc=thoi-trang", icon: Layers3 },
  { title: "Giày thể thao", text: "Mang tinh thần chuyển động vào mọi lịch trình.", href: "/san-pham?danh-muc=the-thao", icon: Footprints },
  { title: "Dành cho nam", text: "Những lựa chọn đồng hành từ công việc đến cuối tuần.", href: "/san-pham?gioi-tinh=nam", icon: PersonStanding },
  { title: "Dành cho nữ", text: "Một chút màu sắc. Một phong cách rất riêng.", href: "/san-pham?gioi-tinh=nu", icon: MoveUpRight },
  { title: "Vừa cập bến", text: "Khám phá các mẫu giày mới trong bộ sưu tập.", href: "/san-pham?sap-xep=moi", icon: Sparkles },
];

function Collections() {
  const reduced = useReducedMotion();
  return <section id="sv-collections" className="sv-collections relative isolate overflow-hidden py-24 md:py-28" aria-labelledby="sv-collections-heading">
    <div className="sv-collection-scene" aria-hidden="true">
      <motion.img src={sneaker} alt="" loading="lazy" animate={reduced ? {} : { y: [12, -18, 12], rotate: [-16, -9, -16], scale: [1, 1.035, 1] }} transition={{ duration: 18, repeat: Infinity, ease: "easeInOut" }} />
      <div className="sv-collection-halo" />
    </div>
    <div className="sv-container relative z-10">
      <SectionHeading description="Không có một kiểu chuyển động cho tất cả. Chỉ có đôi giày phù hợp với cuộc sống của bạn.">
        <span id="sv-collections-heading">Cho mọi hành trình.<br /><span className="sv-tone">Cho riêng bạn.</span></span>
      </SectionHeading>
      <div className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3">
        {collections.map(({ title, text, href, icon: Icon }, index) => <Reveal key={title} delay={index * 0.08}>
          <Link to={href} className="sv-collection-card group">
            <span className="sv-collection-icon"><Icon size={21} strokeWidth={1.6} aria-hidden="true" /></span>
            <h3 className="mt-5 text-[27px] font-semibold leading-tight tracking-tight md:text-[31px]">{title}</h3>
            <p className="mt-4 max-w-64 text-[15px] leading-relaxed text-[var(--sv-muted)]">{text}</p>
            <ArrowUpRight className="sv-collection-arrow" size={19} aria-hidden="true" />
          </Link>
        </Reveal>)}
      </div>
    </div>
  </section>;
}

const faqItems = [
  { question: "Làm sao để tìm đôi giày phù hợp với tôi?", answer: "Bạn có thể khám phá theo ba nhóm: giày chạy bộ, giày thể thao và giày thời trang. Trang sản phẩm có bộ lọc danh mục, giới tính, size và mức giá để thu hẹp lựa chọn theo nhu cầu của bạn." },
  { question: "Tôi có thể xem size và màu còn sẵn ở đâu?", answer: "Mở trang chi tiết của mẫu giày bạn thích để xem màu sắc, các size và tình trạng còn hàng. Chọn size, màu và số lượng trước khi thêm sản phẩm vào giỏ." },
  { question: "Làm thế nào để đặt hàng trên SOLEVA?", answer: "Chọn sản phẩm, size và màu, sau đó thêm vào giỏ hàng. Tại giỏ hàng, kiểm tra các lựa chọn và tiếp tục đến bước thanh toán để nhập thông tin nhận hàng." },
  { question: "Tôi có thể thay đổi lựa chọn trong giỏ hàng không?", answer: "Bạn có thể điều chỉnh số lượng hoặc xóa sản phẩm trực tiếp trong giỏ hàng. Để đổi size hoặc màu, hãy xóa lựa chọn cũ rồi thêm lại đúng phiên bản bạn muốn từ trang chi tiết sản phẩm." },
  { question: "Tôi tìm thông tin chất liệu sản phẩm ở đâu?", answer: "Mỗi trang chi tiết sản phẩm có phần mô tả và chất liệu, cùng hình ảnh, màu sắc và bảng lựa chọn size. Những thông tin này giúp bạn so sánh trước khi đặt hàng." },
  { question: "Tôi có thể tìm những mẫu mới nhất như thế nào?", answer: "Chọn “Sản phẩm mới” trên thanh điều hướng hoặc “Vừa cập bến” trong phần bộ sưu tập. Bạn cũng có thể chọn cách sắp xếp “Mới nhất” ngay trên trang sản phẩm." },
  { question: "Đây có phải cửa hàng đang bán hàng thực tế không?", answer: "SOLEVA hiện là website thương mại điện tử minh họa. Danh mục, giá và quy trình mua sắm được dùng để trình bày trải nghiệm; đơn hàng chưa được kết nối đến hệ thống bán hàng thực tế." },
];

function Questions() {
  const [active, setActive] = useState<number | null>(null);
  const reduced = useReducedMotion();
  return <section id="sv-faq" className="sv-faq bg-white py-24 md:py-28" aria-labelledby="sv-faq-heading">
    <div className="sv-container">
      <SectionHeading description="Một vài điều bạn có thể muốn biết trước khi tìm thấy đôi giày tiếp theo của mình.">
        <span id="sv-faq-heading">Bạn hỏi.<br className="sm:hidden" /> <span className="sv-tone">SOLEVA trả lời.</span></span>
      </SectionHeading>
      <div className="mx-auto grid max-w-4xl gap-4">
        {faqItems.map((item, index) => <Reveal key={item.question} delay={index * 0.035}>
          <div className="sv-faq-card" data-open={active === index}>
            {active === index && <motion.div layoutId="soleva-faq-line" className="sv-faq-active-line" transition={{ duration: 0.3 }} />}
            <h3><button type="button" className="sv-faq-trigger" onClick={() => setActive(active === index ? null : index)} aria-expanded={active === index} aria-controls={`sv-answer-${index}`} id={`sv-question-${index}`}>
              <span className="sv-faq-number">{String(index + 1).padStart(2, "0")}</span>
              <span className="flex-1 text-left">{item.question}</span>
              <span className="sv-faq-chevron"><ChevronDown size={17} aria-hidden="true" /></span>
            </button></h3>
            <AnimatePresence initial={false}>
              {active === index && <motion.div id={`sv-answer-${index}`} role="region" aria-labelledby={`sv-question-${index}`} initial={{ height: 0, opacity: 0 }} animate={{ height: "auto", opacity: 1 }} exit={{ height: 0, opacity: 0 }} transition={{ duration: reduced ? 0 : 0.35, ease: homeEase }} className="overflow-hidden">
                <p className="sv-faq-answer">{item.answer}</p>
              </motion.div>}
            </AnimatePresence>
          </div>
        </Reveal>)}
      </div>
    </div>
  </section>;
}

function NewChapter() {
  const reduced = useReducedMotion();
  return <footer className="sv-footer relative isolate flex min-h-[780px] flex-col justify-between overflow-hidden text-white" aria-labelledby="sv-footer-heading">
    <motion.img src={campaign} alt="" aria-hidden="true" loading="lazy" className="sv-footer-photo" animate={reduced ? {} : { scale: [1.04, 1.13, 1.04], x: [0, -18, 0] }} transition={{ duration: 24, repeat: Infinity, ease: "easeInOut" }} />
    <div className="sv-footer-shade" aria-hidden="true" />
    <div className="relative z-10 mx-auto flex w-full max-w-4xl flex-1 flex-col items-center justify-center px-6 py-28 text-center">
      <Reveal><h2 id="sv-footer-heading" className="sv-section-heading text-white">Chương tiếp theo.<br />Bắt đầu từ bạn.</h2></Reveal>
      <Reveal delay={0.15}><p className="mx-auto mb-9 mt-7 max-w-lg text-base leading-relaxed text-white/85">Phố quen hay cung đường mới. Mang theo một đôi giày phù hợp, và bước tiếp theo cách của riêng mình.</p></Reveal>
      <Reveal delay={0.3}><ShopLink to="/san-pham" light>Tìm đôi giày của bạn</ShopLink></Reveal>
    </div>
    <Reveal className="sv-footer-glass relative z-10">
      <div className="flex flex-col items-center justify-between gap-4 sm:flex-row">
        <Link to="/" className="text-xl font-bold tracking-[0.12em]">SOLEVA</Link>
        <span className="sv-footer-rule" aria-hidden="true" />
        <span className="text-[13px] text-white/85">© {new Date().getFullYear()} SOLEVA. Bước theo cách bạn.</span>
      </div>
      <nav className="mt-10 flex flex-wrap items-center justify-center gap-x-8 gap-y-5 pb-8 md:gap-x-14" aria-label="Điều hướng cuối trang">
        {[{ label: "Bộ sưu tập", to: "/san-pham" }, { label: "Giày nam", to: "/san-pham?gioi-tinh=nam" }, { label: "Giày nữ", to: "/san-pham?gioi-tinh=nu" }, { label: "Sản phẩm mới", to: "/san-pham?sap-xep=moi" }, { label: "Tài khoản", to: "/tai-khoan" }, { label: "Liên hệ", to: "/lien-he" }, { label: "Chính sách", to: "/chinh-sach/shipping" }].map(item => <Link className="sv-footer-link" key={item.label} to={item.to} aria-label={item.label}><RollingText text={item.label} /></Link>)}
        <a className="sv-footer-link" href="#sv-faq">Hỏi đáp</a>
      </nav>
      <div className="flex flex-col justify-between gap-2 border-t border-white/20 pt-5 text-center text-xs leading-relaxed text-white/75 sm:flex-row sm:text-left"><span>Website và dữ liệu sản phẩm dùng cho mục đích minh họa.</span><span>Việt Nam · VND</span></div>
    </Reveal>
  </footer>;
}

export function SolevaSections() {
  return <div className="soleva-verdant"><MovementStatement /><FindYourMovement /><EverydaySelection /><Collections /><Questions /><NewChapter /></div>;
}
