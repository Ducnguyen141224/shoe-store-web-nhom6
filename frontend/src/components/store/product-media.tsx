import { cn } from "@/lib/utils";

const positions = ["0% 0%", "100% 0%", "0% 100%", "100% 100%"] as const;

type ProductMediaProps = {
  index: 0 | 1 | 2 | 3;
  src?: string;
  alt: string;
  className?: string;
};

export function ProductMedia({ index, src, alt, className }: ProductMediaProps) {
  if (src) {
    return (
      <img
        src={src}
        alt={alt}
        className={cn("w-full h-full object-contain mix-blend-multiply transition-transform duration-500 ease-out", className)}
        loading="lazy"
      />
    );
  }
  return (
    <div
      role="img"
      aria-label={alt}
      className={cn("product-media", className)}
      style={{ backgroundPosition: positions[index] }}
    />
  );
}

const categoryImages = [
  "https://images.unsplash.com/photo-1552346154-21d32810aba3?auto=format&fit=crop&w=1000&q=85",
  "https://images.unsplash.com/photo-1595950653106-6c9ebd614d3a?auto=format&fit=crop&w=1000&q=85",
  "https://images.unsplash.com/photo-1460353581641-37baddab0fa2?auto=format&fit=crop&w=1000&q=85",
  "https://images.unsplash.com/photo-1556906781-9a412961c28c?auto=format&fit=crop&w=1000&q=85",
];

export function CategoryMedia({ index, src, alt, className }: ProductMediaProps) {
  const imgSrc = src || categoryImages[index];
  if (imgSrc) {
    return (
      <img
        src={imgSrc}
        alt={alt}
        className={cn("w-full h-full object-cover object-center transition-transform duration-700 ease-out group-hover:scale-110", className)}
        loading="lazy"
      />
    );
  }
  return (
    <div
      role="img"
      aria-label={alt}
      className={cn("category-media", className)}
      style={{ backgroundPosition: positions[index] }}
    />
  );
}
