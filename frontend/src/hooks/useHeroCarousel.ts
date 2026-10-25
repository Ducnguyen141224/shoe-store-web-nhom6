import { useLayoutEffect, useRef, useState } from "react";
import { flushSync } from "react-dom";
import gsap from "gsap";
import { useReducedMotion } from "@/hooks/useReducedMotion";
import type { HeroSlide } from "@/data/hero-slides";

type HoldReason = "hover" | "focus";
interface CarouselController {
  goTo: (index: number, manual?: boolean) => void;
  step: (direction: number) => void;
  hold: (reason: HoldReason, value: boolean) => void;
  togglePaused: () => void;
}

const decodedImages = new Map<string, Promise<HTMLImageElement>>();

function decodeImage(src: string) {
  const existing = decodedImages.get(src);
  if (existing) return existing;
  const promise = new Promise<HTMLImageElement>((resolve, reject) => {
    const image = new Image();
    const timeout = window.setTimeout(() => finish(new Error("Image timeout")), 12000);
    const finish = (error?: Error) => {
      window.clearTimeout(timeout);
      image.onload = null;
      image.onerror = null;
      if (error) reject(error);
      else resolve(image);
    };
    image.onload = () => { image.decode().then(() => finish(), () => finish()); };
    image.onerror = () => finish(new Error("Image unavailable"));
    image.src = src;
  }).catch(error => {
    decodedImages.delete(src);
    throw error;
  });
  decodedImages.set(src, promise);
  return promise;
}

export function useHeroCarousel(slides: HeroSlide[]) {
  const rootRef = useRef<HTMLElement>(null);
  const backgroundRef = useRef<HTMLImageElement>(null);
  const tileRef = useRef<HTMLDivElement>(null);
  const tileImageRef = useRef<HTMLImageElement>(null);
  const tileSourceRef = useRef<HTMLSourceElement>(null);
  const copyRef = useRef<HTMLDivElement>(null);
  const railRef = useRef<HTMLDivElement>(null);
  const progressRef = useRef<HTMLSpanElement>(null);
  const cardRefs = useRef<(HTMLButtonElement | null)[]>([]);
  const controller = useRef<CarouselController | null>(null);
  const activeRef = useRef(0);
  const pausedRef = useRef(false);
  const reducedMotion = useReducedMotion();
  const [activeIndex, setActiveIndex] = useState(0);
  const [backgroundIndex, setBackgroundIndex] = useState(0);
  const [paused, setPaused] = useState(false);
  const [visibleCards, setVisibleCards] = useState(2);
  const [announcement, setAnnouncement] = useState("");
  const [error, setError] = useState(false);

  useLayoutEffect(() => {
    const root = rootRef.current;
    const background = backgroundRef.current;
    const tile = tileRef.current;
    const tileImage = tileImageRef.current;
    const tileSource = tileSourceRef.current;
    const copy = copyRef.current;
    const rail = railRef.current;
    const progress = progressRef.current;
    const cards = cardRefs.current.filter((card): card is HTMLButtonElement => Boolean(card));
    if (!root || !background || !tile || !tileImage || !tileSource || !copy || !rail || !progress || cards.length !== slides.length) return;

    let disposed = false;
    let busy = false;
    let intendedIndex = activeRef.current;
    let queued: { index: number; manual: boolean } | null = null;
    let inView = true;
    const holds = { hover: false, focus: false };
    let entrance: gsap.core.Timeline | null = null;
    let transition: gsap.core.Timeline | null = null;
    let clock: gsap.core.Tween | null = null;
    let drift: gsap.core.Tween | null = null;
    const normalize = (index: number) => (index + slides.length) % slides.length;
    const distance = (index: number, current: number) => normalize(index - current);
    const asset = (index: number) => window.matchMedia("(max-width: 767px)").matches ? slides[index].mobileImage : slides[index].image;
    const children = () => Array.from(copy.children);
    const titleLines = () => Array.from(copy.querySelectorAll(".showcase-title-line > span"));
    const backdrop = root.querySelector(".showcase-backdrop");
    const chrome = Array.from(root.querySelectorAll(".showcase-topline, .showcase-bottom, .showcase-scroll-link"));
    const gap = () => parseFloat(getComputedStyle(rail).getPropertyValue("--showcase-card-gap")) || 18;
    const stride = () => cards[0].offsetWidth + gap();
    const position = (index: number, current: number) => (distance(index, current) - 1) * stride();

    const layoutCards = () => {
      cards.forEach((card, index) => gsap.set(card, {
        x: distance(index, activeRef.current) ? position(index, activeRef.current) : slides.length * stride(),
        autoAlpha: index === activeRef.current ? 0 : 1,
        scale: 1,
        willChange: "auto",
      }));
      setVisibleCards(Math.max(1, Math.floor((rail.clientWidth + gap()) / stride())));
    };
    const syncPlayback = () => {
      const held = disposed || reducedMotion || pausedRef.current || holds.hover || holds.focus || !inView || document.hidden;
      clock?.paused(held);
      drift?.paused(held);
      entrance?.paused(!inView || document.hidden);
      transition?.paused(!inView || document.hidden);
      root.dataset.playing = String(!held && !entrance);
    };
    const startDwell = () => {
      clock?.kill();
      drift?.kill();
      gsap.set(progress, { scaleX: 0 });
      gsap.set(background, { scale: 1 });
      if (disposed || reducedMotion) return;
      drift = gsap.to(background, { scale: 1.045, duration: 6, ease: "none" });
      clock = gsap.to(progress, {
        scaleX: 1, duration: 4.8, ease: "none",
        onComplete: () => { void goTo(normalize(activeRef.current + 1), false); },
      });
      void decodeImage(asset(normalize(activeRef.current + 1))).catch(() => undefined);
      syncPlayback();
    };
    const settle = (target: number, manual: boolean, restoreFocus = false) => {
      if (disposed) return;
      activeRef.current = target;
      intendedIndex = target;
      flushSync(() => {
        setActiveIndex(target);
        setBackgroundIndex(target);
        if (manual) setAnnouncement(`${target + 1} / ${slides.length}: ${slides[target].title.join(" ")}`);
      });
      gsap.set(tile, { autoAlpha: 0, clearProps: "transform,borderRadius,willChange" });
      gsap.set(tileImage, { clearProps: "transform" });
      gsap.set([...children(), ...titleLines()], { clearProps: "transform,opacity,visibility" });
      if (restoreFocus && (document.activeElement === document.body || copy.contains(document.activeElement))) {
        copy.querySelector("a")?.focus({ preventScroll: true });
      }
      layoutCards();
      root.dataset.phase = "idle";
      busy = false;
      transition = null;
      const next = queued;
      queued = null;
      if (next && next.index !== target) void goTo(next.index, next.manual);
      else startDwell();
    };

    const goTo = async (request: number, manual = true) => {
      const target = normalize(request);
      intendedIndex = target;
      if (disposed) return;
      if (busy) { queued = { index: target, manual }; return; }
      if (target === activeRef.current) return;
      const restoreFocus = manual && document.activeElement === cards[target];
      if (restoreFocus) {
        copy.querySelector("a")?.focus({ preventScroll: true });
      }
      busy = true;
      root.dataset.phase = "loading";
      clock?.kill();
      drift?.pause();
      setError(false);
      let decoded: HTMLImageElement;
      try {
        decoded = await decodeImage(asset(target));
      } catch {
        if (!disposed) {
          busy = false;
          root.dataset.phase = "idle";
          intendedIndex = activeRef.current;
          queued = null;
          setError(true);
          startDwell();
        }
        return;
      }
      if (disposed) return;
      if (reducedMotion) { settle(target, manual, restoreFocus); return; }

      const oldIndex = activeRef.current;
      const cardRect = cards[target].getBoundingClientRect();
      const bounds = root.getBoundingClientRect();
      const sx = cardRect.width / bounds.width;
      const sy = cardRect.height / bounds.height;
      const visible = cardRect.right > bounds.left && cardRect.left < bounds.right && cardRect.bottom > bounds.top && cardRect.top < bounds.bottom;
      tileSource.srcset = slides[target].mobileImage;
      tileImage.src = slides[target].image;
      const geometry = {
        x: visible ? cardRect.left - bounds.left : bounds.width * 0.7,
        y: visible ? cardRect.top - bounds.top : bounds.height * 0.3,
        scaleX: visible ? sx : 0.2,
        scaleY: visible ? sy : 0.5,
        radius: parseFloat(getComputedStyle(cards[target]).borderTopLeftRadius) || 20,
        positionX: window.matchMedia("(max-width: 767px)").matches ? 0.5 : slides[target].previewPosition,
      };
      // Counter-scale the photo so the expanding portrait frame never stretches the shoe.
      const paintTile = () => {
        const scale = Math.max(bounds.width * geometry.scaleX / decoded.naturalWidth, bounds.height * geometry.scaleY / decoded.naturalHeight);
        const imageScaleX = decoded.naturalWidth * scale / (bounds.width * geometry.scaleX);
        const imageScaleY = decoded.naturalHeight * scale / (bounds.height * geometry.scaleY);
        const imageX = bounds.width * (1 - imageScaleX) * geometry.positionX;
        const imageY = bounds.height * (1 - imageScaleY) * (slides[target].focalY ?? 0.5);
        tile.style.transform = `translate3d(${geometry.x}px, ${geometry.y}px, 0) scale(${geometry.scaleX}, ${geometry.scaleY})`;
        tile.style.borderRadius = `${geometry.radius / geometry.scaleX}px / ${geometry.radius / geometry.scaleY}px`;
        tileImage.style.transform = `translate3d(${imageX}px, ${imageY}px, 0) scale(${imageScaleX}, ${imageScaleY})`;
      };
      gsap.set(tile, { transformOrigin: "0 0", autoAlpha: 1, willChange: "transform" });
      paintTile();
      root.dataset.phase = "transitioning";
      transition = gsap.timeline({ onComplete: () => settle(target, manual, restoreFocus) });
      transition.to(children(), { y: -18, autoAlpha: 0, duration: 0.22, stagger: 0.025, ease: "power2.in" }, 0);
      transition.to(geometry, { x: 0, y: 0, scaleX: 1, scaleY: 1, radius: 0, positionX: 0.5, duration: 1.35, ease: "power3.inOut", onUpdate: paintTile }, 0);
      transition.call(() => {
        activeRef.current = target;
        flushSync(() => setActiveIndex(target));
        gsap.set(children(), { y: 24, autoAlpha: 0 });
        gsap.set(copy.querySelector("h1"), { y: 0, autoAlpha: 1 });
        gsap.set(titleLines(), { yPercent: 110 });
      }, [], 0.5);
      transition.to(titleLines(), { yPercent: 0, duration: 0.82, stagger: 0.075, ease: "power3.out" }, 0.57);
      transition.to(children().filter(element => element.tagName !== "H1"), {
        y: 0, autoAlpha: 1, duration: 0.64, stagger: 0.06, ease: "power3.out",
      }, 0.64);

      cards.forEach((card, index) => {
        const before = distance(index, oldIndex);
        const after = distance(index, target);
        if (!after) {
          transition!.to(card, { autoAlpha: 0, duration: 0.18 }, 0);
          return;
        }
        const x = position(index, target);
        if (!before || after - before > 1) gsap.set(card, { x: x + stride(), autoAlpha: 0 });
        transition!.to(card, { x, autoAlpha: 1, duration: 1.05, ease: "power3.inOut", willChange: "transform" }, 0.25);
      });
      syncPlayback();
    };

    controller.current = {
      goTo: (index, manual) => { void goTo(index, manual); },
      step: direction => { void goTo(normalize(intendedIndex + direction)); },
      hold: (reason, value) => { holds[reason] = value; syncPlayback(); },
      togglePaused: () => {
        pausedRef.current = !pausedRef.current;
        setPaused(pausedRef.current);
        if (!pausedRef.current) { holds.focus = false; holds.hover = false; }
        syncPlayback();
      },
    };
    layoutCards();
    gsap.set(tile, { autoAlpha: 0 });
    gsap.set([...children(), ...titleLines()], { clearProps: "transform,opacity,visibility" });
    root.dataset.phase = "idle";
    if (reducedMotion) {
      startDwell();
    } else {
      busy = true;
      root.dataset.phase = "entering";
      const enteringCards = cards.filter((_, index) => index !== activeRef.current)
        .sort((a, b) => distance(cards.indexOf(a), activeRef.current) - distance(cards.indexOf(b), activeRef.current));
      const details = children().filter(element => element.tagName !== "H1");
      entrance = gsap.timeline({ onComplete: () => {
        entrance = null;
        busy = false;
        root.dataset.phase = "idle";
        gsap.set([background, ...chrome, ...children(), ...titleLines(), ...(backdrop ? [backdrop] : [])], {
          clearProps: "transform,opacity,visibility,willChange",
        });
        layoutCards();
        const next = queued;
        queued = null;
        if (next && next.index !== activeRef.current) void goTo(next.index, next.manual);
        else startDwell();
      } });
      // One entrance timeline owns the first frame; autoplay starts only after it settles.
      if (backdrop) entrance.fromTo(backdrop, { opacity: 0.6 }, { opacity: 1, duration: 1.2, ease: "power2.out" }, 0);
      entrance.fromTo(background, { scale: 1.055 }, { scale: 1, duration: 1.45, ease: "power2.out" }, 0);
      entrance.fromTo(titleLines(), { yPercent: 110 }, { yPercent: 0, duration: 0.95, stagger: 0.1, ease: "power3.out" }, 0.18);
      entrance.fromTo(details, { y: 20, autoAlpha: 0 }, { y: 0, autoAlpha: 1, duration: 0.65, stagger: 0.1, ease: "power3.out" }, 0.28);
      enteringCards.forEach((card, index) => {
        const x = position(cards.indexOf(card), activeRef.current);
        entrance!.fromTo(card, { x: x + 80, autoAlpha: 0 }, {
          x, autoAlpha: 1, duration: 0.9, ease: "power3.out", willChange: "transform",
        }, 0.35 + index * 0.1);
      });
      entrance.fromTo(chrome, { y: 12, autoAlpha: 0 }, { y: 0, autoAlpha: 1, duration: 0.6, stagger: 0.08, ease: "power2.out" }, 0.35);
      syncPlayback();
    }

    const observer = new IntersectionObserver(([entry]) => {
      inView = entry.isIntersecting && entry.intersectionRatio > 0.15;
      syncPlayback();
    }, { threshold: [0, 0.15] });
    observer.observe(root);
    let width = root.offsetWidth;
    let height = root.offsetHeight;
    const resize = new ResizeObserver(() => {
      if (root.offsetWidth === width && root.offsetHeight === height) return;
      width = root.offsetWidth;
      height = root.offsetHeight;
      entrance?.progress(1);
      if (transition) transition.progress(1);
      layoutCards();
      void decodeImage(asset(normalize(activeRef.current + 1))).catch(() => undefined);
    });
    resize.observe(root);
    document.addEventListener("visibilitychange", syncPlayback);

    return () => {
      disposed = true;
      controller.current = null;
      observer.disconnect();
      resize.disconnect();
      document.removeEventListener("visibilitychange", syncPlayback);
      entrance?.kill();
      transition?.kill();
      clock?.kill();
      drift?.kill();
      const owned = [background, ...chrome, ...cards, ...children(), ...titleLines(), ...(backdrop ? [backdrop] : [])];
      gsap.killTweensOf([tile, tileImage, progress, ...owned]);
      gsap.set(owned, { clearProps: "transform,opacity,visibility,willChange" });
    };
  }, [slides, reducedMotion]);

  return {
    rootRef, backgroundRef, tileRef, tileImageRef, tileSourceRef, copyRef, railRef, progressRef, cardRefs,
    activeIndex, backgroundIndex, paused, visibleCards, reducedMotion, announcement, error,
    goTo: (index: number) => controller.current?.goTo(index),
    step: (direction: number) => controller.current?.step(direction),
    hold: (reason: HoldReason, value: boolean) => controller.current?.hold(reason, value),
    togglePaused: () => controller.current?.togglePaused(),
  };
}
