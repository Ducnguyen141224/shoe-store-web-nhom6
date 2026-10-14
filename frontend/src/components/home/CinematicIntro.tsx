import { useRef } from "react";
import { ArrowDown, ArrowLeft, ArrowRight, ArrowUpRight, Pause, Play } from "lucide-react";
import { Link } from "react-router-dom";
import { heroSlides } from "@/data/hero-slides";
import { useHeroCarousel } from "@/hooks/useHeroCarousel";

export function CinematicIntro() {
  const {
    rootRef, backgroundRef, tileRef, tileImageRef, tileSourceRef, copyRef, railRef, progressRef, cardRefs,
    activeIndex, backgroundIndex, paused, visibleCards, reducedMotion, announcement, error,
    hold, step, goTo, togglePaused,
  } = useHeroCarousel(heroSlides);
  const swipeStart = useRef<{ x: number; y: number } | null>(null);
  const suppressClickUntil = useRef(0);
  const slide = heroSlides[activeIndex];
  const background = heroSlides[backgroundIndex];
  const number = String(activeIndex + 1).padStart(2, "0");

  return (
    <section
      ref={rootRef}
      className="showcase-hero"
      aria-label="Bộ sưu tập SOLEVA"
      aria-roledescription="trình chiếu"
      data-active-slide={slide.id}
      data-phase="idle"
      data-paused={paused || reducedMotion}
      onFocusCapture={() => hold("focus", true)}
      onBlurCapture={event => {
        if (!event.currentTarget.contains(event.relatedTarget)) hold("focus", false);
      }}
      onKeyDown={event => {
        if (event.altKey || event.ctrlKey || event.metaKey) return;
        if (event.key === "ArrowRight" || event.key === "ArrowLeft") {
          event.preventDefault();
          step(event.key === "ArrowRight" ? 1 : -1);
        }
      }}
      onPointerDown={event => {
        suppressClickUntil.current = 0;
        if (event.pointerType === "mouse") return;
        swipeStart.current = { x: event.clientX, y: event.clientY };
      }}
      onPointerCancel={() => { swipeStart.current = null; }}
      onPointerUp={event => {
        const start = swipeStart.current;
        swipeStart.current = null;
        if (!start) return;
        const dx = event.clientX - start.x;
        const dy = event.clientY - start.y;
        if (Math.abs(dx) > 45 && Math.abs(dx) > Math.abs(dy) * 1.4) {
          suppressClickUntil.current = performance.now() + 400;
          step(dx < 0 ? 1 : -1);
        }
      }}
      onClickCapture={event => {
        if (event.detail > 0 && performance.now() < suppressClickUntil.current) {
          event.preventDefault();
          event.stopPropagation();
        }
      }}
    >
      <div className="showcase-backdrop" aria-hidden="true">
        <picture>
          <source media="(max-width: 767px)" srcSet={background.mobileImage} />
          <img ref={backgroundRef} src={background.image} alt="" width="1680" height="945"
            fetchPriority="high" decoding="async" />
        </picture>
      </div>
      <div ref={tileRef} className="showcase-expanding-tile" aria-hidden="true">
        <picture>
          <source ref={tileSourceRef} media="(max-width: 767px)" />
          <img ref={tileImageRef} alt="" decoding="async" />
        </picture>
      </div>
      <div className="showcase-scrim" aria-hidden="true" />

      <div className="showcase-topline" aria-hidden="true">
        <span>SOLEVA / THE EVERYDAY MOVEMENT</span>
        <span>ĐƯỜNG PHỐ. ĐƯỜNG CHẠY. BẠN.</span>
      </div>

      <div ref={copyRef} className="showcase-copy" role="group" aria-roledescription="slide"
        aria-label={`${number} / ${heroSlides.length}: ${slide.category}`}>
        <p className="showcase-category"><span />{slide.category}</p>
        <h1>{slide.title.map((line, index) => <span className="showcase-title-line" key={index}><span>{line}</span></span>)}</h1>
        <p className="showcase-description">{slide.description}</p>
        <Link className="showcase-shop" to={slide.href}>
          <span className="showcase-shop-icon"><ArrowUpRight size={23} aria-hidden="true" /></span>
          Khám phá bộ sưu tập
        </Link>
      </div>

      <div ref={railRef} className="showcase-rail" aria-label="Chọn bộ sưu tập"
        onPointerEnter={event => { if (event.pointerType === "mouse") hold("hover", true); }}
        onPointerLeave={() => hold("hover", false)}>
        {heroSlides.map((item, index) => {
          const offset = (index - activeIndex + heroSlides.length) % heroSlides.length;
          return (
            <button type="button" key={item.id} ref={el => { cardRefs.current[index] = el; }}
              className="showcase-card" data-slot={offset}
              aria-label={`Xem bộ sưu tập ${item.category.toLowerCase()}`}
              aria-hidden={offset === 0 ? true : undefined}
              tabIndex={offset > 0 && offset <= visibleCards ? 0 : -1}
              onClick={() => goTo(index)}>
              <picture>
                <source media="(max-width: 767px)" srcSet={item.previewMobile} />
                <img src={item.preview} alt={item.alt} width="720" height="405" decoding="async" draggable="false"
                  style={{ objectPosition: `${item.previewPosition * 100}% center` }} />
              </picture>
              <span className="showcase-card-shade" aria-hidden="true" />
              <span className="showcase-card-number" aria-hidden="true">{String(index + 1).padStart(2, "0")}</span>
              <span className="showcase-card-caption"><small>{item.category}</small>
                <strong>{item.title.join(" ")}</strong></span>
              <ArrowUpRight className="showcase-card-arrow" size={19} aria-hidden="true" />
            </button>
          );
        })}
      </div>

      <div className="showcase-bottom">
        <div className="showcase-controls"
          onPointerEnter={event => { if (event.pointerType === "mouse") hold("hover", true); }}
          onPointerLeave={() => hold("hover", false)}>
          <button type="button" onClick={() => step(-1)} aria-label="Bộ sưu tập trước"
            title="Bộ sưu tập trước"><ArrowLeft size={19} aria-hidden="true" /></button>
          <button type="button" onClick={() => step(1)} aria-label="Bộ sưu tập tiếp theo"
            title="Bộ sưu tập tiếp theo"><ArrowRight size={19} aria-hidden="true" /></button>
          {!reducedMotion && <button type="button" className="showcase-pause" onClick={togglePaused}
            aria-pressed={paused} title={paused ? "Tiếp tục trình chiếu" : "Tạm dừng trình chiếu"}
            aria-label={paused ? "Tiếp tục trình chiếu" : "Tạm dừng trình chiếu"}>
            {paused ? <Play size={15} aria-hidden="true" /> : <Pause size={15} aria-hidden="true" />}
          </button>}
        </div>
        <div className="showcase-progress" aria-hidden="true"><span ref={progressRef} /></div>
        <div className="showcase-count" aria-hidden="true"><span key={number}>{number}</span><small>/ 0{heroSlides.length}</small></div>
      </div>
      <a className="showcase-scroll-link" href="#category-section">Khám phá SOLEVA <ArrowDown size={14} aria-hidden="true" /></a>
      <span className="sr-only" role="status">{announcement}</span>
      {error && <p className="showcase-error" role="status">Ảnh chưa tải được. Vui lòng thử lại.</p>}
    </section>
  );
}
