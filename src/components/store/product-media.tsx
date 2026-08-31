import { cn } from "@/lib/utils";

const positions = ["0% 0%", "100% 0%", "0% 100%", "100% 100%"] as const;

type ProductMediaProps = {
  index: 0 | 1 | 2 | 3;
  alt: string;
  className?: string;
};

export function ProductMedia({ index, alt, className }: ProductMediaProps) {
  return (
    <div
      role="img"
      aria-label={alt}
      className={cn("product-media", className)}
      style={{ backgroundPosition: positions[index] }}
    />
  );
}

export function CategoryMedia({ index, alt, className }: ProductMediaProps) {
  return (
    <div
      role="img"
      aria-label={alt}
      className={cn("category-media", className)}
      style={{ backgroundPosition: positions[index] }}
    />
  );
}
