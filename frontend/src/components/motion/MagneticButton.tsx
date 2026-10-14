import React, { useEffect, useRef } from "react";
import { useReducedMotion } from "@/hooks/useReducedMotion";

interface MagneticButtonProps extends React.HTMLAttributes<HTMLDivElement> {
  children: React.ReactNode;
  strength?: number;
  className?: string;
}

export function MagneticButton({
  children,
  strength = 0.28,
  className = "",
  ...props
}: MagneticButtonProps) {
  const ref = useRef<HTMLDivElement>(null);
  const boundsRef = useRef<DOMRect | null>(null);
  const pointerRef = useRef({ x: 0, y: 0 });
  const frameRef = useRef<number | null>(null);
  const cleanupTimerRef = useRef<number | null>(null);
  const reducedMotion = useReducedMotion();

  useEffect(() => () => {
    if (frameRef.current) window.cancelAnimationFrame(frameRef.current);
    if (cleanupTimerRef.current) window.clearTimeout(cleanupTimerRef.current);
  }, []);

  const handleMouseMove = (e: React.MouseEvent<HTMLDivElement>) => {
    const rect = boundsRef.current;
    if (reducedMotion || !ref.current || !rect) return;
    const centerX = rect.left + rect.width / 2;
    const centerY = rect.top + rect.height / 2;
    pointerRef.current = {
      x: (e.clientX - centerX) * strength,
      y: (e.clientY - centerY) * strength,
    };

    if (frameRef.current) return;
    frameRef.current = window.requestAnimationFrame(() => {
      frameRef.current = null;
      if (!ref.current) return;
      const { x, y } = pointerRef.current;
      ref.current.style.transform = `translate3d(${x}px, ${y}px, 0)`;
    });
  };

  const handleMouseEnter = () => {
    if (reducedMotion || !ref.current) return;
    boundsRef.current = ref.current.getBoundingClientRect();
    ref.current.style.willChange = "transform";
    ref.current.style.transition = "transform 0.12s cubic-bezier(0.2, 0.8, 0.4, 1)";
  };

  const handleMouseLeave = () => {
    boundsRef.current = null;
    if (!ref.current) return;
    if (frameRef.current) window.cancelAnimationFrame(frameRef.current);
    frameRef.current = null;
    ref.current.style.transition = "transform 0.5s cubic-bezier(0.16, 1, 0.3, 1)";
    ref.current.style.transform = "translate3d(0, 0, 0)";
    if (cleanupTimerRef.current) window.clearTimeout(cleanupTimerRef.current);
    cleanupTimerRef.current = window.setTimeout(() => {
      if (ref.current) ref.current.style.willChange = "auto";
    }, 520);
  };

  return (
    <div
      ref={ref}
      onMouseMove={handleMouseMove}
      onMouseEnter={handleMouseEnter}
      onMouseLeave={handleMouseLeave}
      className={`inline-block ${className}`}
      style={{
        transform: "translate3d(0, 0, 0)",
        transition: "transform 0.5s cubic-bezier(0.16, 1, 0.3, 1)",
      }}
      {...props}
    >
      {children}
    </div>
  );
}
