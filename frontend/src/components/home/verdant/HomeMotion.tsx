import { motion, useReducedMotion, type HTMLMotionProps } from "motion/react";
import { Link } from "react-router-dom";
import { ArrowUpRight } from "lucide-react";
import { useEffect, useRef, useState, type ReactNode } from "react";

export const homeEase = [0.16, 1, 0.3, 1] as const;

export function Reveal({ children, delay = 0, className = "", ...props }: HTMLMotionProps<"div"> & { delay?: number }) {
  const reduced = useReducedMotion();
  const supportsObserver = typeof window !== "undefined" && "IntersectionObserver" in window;
  const element = useRef<HTMLDivElement>(null);
  const [visible, setVisible] = useState(false);
  useEffect(() => {
    if (reduced || !supportsObserver) return;
    const observer = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) { setVisible(true); observer.disconnect(); }
    }, { threshold: 0.12 });
    if (element.current) observer.observe(element.current);
    return () => observer.disconnect();
  }, [reduced, supportsObserver]);
  const shown = visible || reduced || !supportsObserver;
  return (
    <motion.div
      ref={element}
      initial={reduced || !supportsObserver ? false : { opacity: 0, y: 28 }}
      animate={{ opacity: shown ? 1 : 0, y: shown ? 0 : 28 }}
      transition={{ duration: 0.85, delay, ease: homeEase }}
      className={className}
      {...props}
    >{children}</motion.div>
  );
}

export function RollingText({ text }: { text: string }) {
  return (
    <span aria-hidden="true" className="sv-rolling-text">
      {Array.from(text).map((letter, index) => (
        <span className="sv-letter-window" key={index}>
          <span className="sv-letter" style={{ transitionDelay: `${index * 15}ms` }}>{letter === " " ? "\u00a0" : letter}</span>
          <span className="sv-letter sv-letter-copy" style={{ transitionDelay: `${index * 15}ms` }}>{letter === " " ? "\u00a0" : letter}</span>
        </span>
      ))}
    </span>
  );
}

export function ShopLink({ to, children, light = false, outline = false, className = "" }: {
  to: string; children: string; light?: boolean; outline?: boolean; className?: string;
}) {
  return (
    <Link to={to} aria-label={children} className={`sv-shop-link ${light ? "sv-shop-link-light" : ""} ${outline ? "sv-shop-link-outline" : ""} ${className}`}>
      <RollingText text={children} /><ArrowUpRight size={17} aria-hidden="true" />
    </Link>
  );
}

export function SectionHeading({ children, description }: { children: ReactNode; description?: string }) {
  return <Reveal className="mx-auto mb-14 max-w-4xl text-center md:mb-20">
    <h2 className="sv-section-heading">{children}</h2>
    {description && <p className="sv-section-description mx-auto mt-6 max-w-xl">{description}</p>}
  </Reveal>;
}
