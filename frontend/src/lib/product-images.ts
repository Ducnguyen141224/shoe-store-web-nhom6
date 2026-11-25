import type { CatalogImage } from "@/services/catalog";

/** Color-specific photos take precedence; photos of another color are never a fallback. */
export function imagesForColor(images: readonly CatalogImage[] | undefined, colorId: number | null | undefined): CatalogImage[] {
  const ordered = [...(images ?? [])].sort((a, b) => Number(b.primaryImage) - Number(a.primaryImage) || a.position - b.position || a.id - b.id);
  const specific = colorId == null ? [] : ordered.filter(image => image.colorId === colorId);
  return [...specific, ...ordered.filter(image => image.colorId == null)];
}

export function initialColorName(product: {
  selectedColorId?: number | null;
  colors: { name: string }[];
  variants?: { color: { id: number; name: string } }[];
}): string {
  const selected = product.variants?.find(variant => variant.color.id === product.selectedColorId)?.color.name;
  return selected && product.colors.some(color => color.name === selected) ? selected : product.colors[0]?.name ?? "";
}
