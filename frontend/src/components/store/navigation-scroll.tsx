import { useEffect } from "react";
import { useLocation } from "react-router-dom";

function scrollToPageTop() {
  const behavior = window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth";
  requestAnimationFrame(() => window.scrollTo({ top: 0, behavior }));
}

export function NavigationScroll() {
  const { pathname, search } = useLocation();

  useEffect(() => {
    scrollToPageTop();
  }, [pathname, search]);

  useEffect(() => {
    const handleSamePageLink = (event: MouseEvent) => {
      if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;

      const target = event.target;
      if (!(target instanceof Element)) return;

      const link = target.closest<HTMLAnchorElement>("a[href]");
      if (!link || link.target === "_blank" || link.hasAttribute("download")) return;

      const destination = new URL(link.href, window.location.href);
      const current = window.location;
      const isSamePage = destination.origin === current.origin
        && destination.pathname === current.pathname
        && destination.search === current.search
        && !destination.hash;

      if (isSamePage) scrollToPageTop();
    };

    document.addEventListener("click", handleSamePageLink, true);
    return () => document.removeEventListener("click", handleSamePageLink, true);
  }, []);

  return null;
}
