import React, { useEffect, useRef, useState } from "react";
import { useReducedMotion } from "@/hooks/useReducedMotion";

interface RevealTextProps {
  children: string;
  tag?: "h1" | "h2" | "h3" | "h4" | "p" | "span" | "div";
  className?: string;
  delay?: number; // in milliseconds
  duration?: number;
  splitBy?: "words" | "lines";
}

export function RevealText({
  children,
  tag = "div",
  className = "",
  delay = 0,
  duration = 0.8,
  splitBy = "words",
}: RevealTextProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const reducedMotion = useReducedMotion();
  const [isVisible, setIsVisible] = useState(() => reducedMotion);

  useEffect(() => {
    if (reducedMotion) return;

    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          setIsVisible(true);
          observer.disconnect();
        }
      },
      { threshold: 0.15 }
    );

    const el = containerRef.current;
    if (el) {
      observer.observe(el);
    }

    return () => observer.disconnect();
  }, [reducedMotion]);

  const items = splitBy === "words" ? children.split(" ") : [children];

  const content = (
    <div ref={containerRef} className={`overflow-hidden ${className}`}>
      {items.map((item, index) => (
        <span
          key={index}
          className="inline-block overflow-hidden align-top"
          style={{ marginRight: splitBy === "words" ? "0.26em" : "0" }}
        >
          <span
            className="inline-block transition-all ease-[cubic-bezier(0.16,1,0.3,1)]"
            style={{
              transform: isVisible || reducedMotion ? "translateY(0%)" : "translateY(110%)",
              opacity: isVisible || reducedMotion ? 1 : 0,
              transitionDuration: `${duration}s`,
              transitionDelay: `${delay + index * 40}ms`,
            }}
          >
            {item}
          </span>
        </span>
      ))}
    </div>
  );

  switch (tag) {
    case "h1":
      return <h1>{content}</h1>;
    case "h2":
      return <h2>{content}</h2>;
    case "h3":
      return <h3>{content}</h3>;
    case "h4":
      return <h4>{content}</h4>;
    case "p":
      return <p>{content}</p>;
    case "span":
      return <span>{content}</span>;
    default:
      return content;
  }
}
