import { useQuery } from "@tanstack/react-query";
import { apiRequest, apiAsset } from "@/services/http";
import type { Product } from "@/types/product";
import { imagesForColor } from "@/lib/product-images";

export type Page<T> = { items: T[]; page: number; size: number; totalElements: number; totalPages: number };
export type Category = { id: number; code: string; name: string; slug: string; description: string | null; active: boolean };
export type Color = { id: number; version: number; code: string; name: string; hexValue: string; active: boolean };
export type ShoeSize = { id: number; version: number; code: string; label: string; system: string; sortOrder: number; active: boolean };
export type Attributes = { colors: Color[]; sizes: ShoeSize[]; genders: string[]; sortOptions: string[] };
export type CatalogProduct = { id: number; version: number; category: Category; code: string; name: string; slug: string;
  description: string | null; material: string | null; gender: "MALE" | "FEMALE" | "UNISEX"; price: string | null;
  compareAtPrice: string | null; lifecycleStatus: "DRAFT" | "ACTIVE" | "INACTIVE"; badges: string[]; publishedAt: string | null };
export type Variant = { variantId: number; version: number; sku: string; color: Color; size: ShoeSize; unitPrice: string;
  active: boolean; availableQuantity: number; available: boolean };
export type CatalogImage = { id: number; version: number; colorId: number | null; url: string | null; contentType: string;
  byteSize: number; width: number; height: number; altText: string; position: number; primaryImage: boolean; mediaKind: string; spriteIndex: number | null };
export type Detail = { product: CatalogProduct; primaryImage: CatalogImage | null; gallery: CatalogImage[]; colors: Color[];
  variants: Variant[]; selectedColorId: number | null; availableSizes: ShoeSize[]; selectedVariant: Variant | null; canAddToCart: boolean;
  reviews: { count: number; averageRating: number } };
export const json = <T>(path: string, body: unknown, method = "POST") => apiRequest<T>(path, { method, body: JSON.stringify(body) });
export function updateVariant(variantId: number, patch: {
  active: boolean;
  version: number;
  details?: { sku: string; colorId: number; sizeId: number };
}) {
  return json<{ productId: number; productVersion: number; variant: Variant }>(
    "/admin/variants/" + variantId, patch, "PATCH",
  );
}
export const queryString = (values: Record<string, string | number | undefined>) => new URLSearchParams(
  Object.entries(values).filter(([, value]) => value !== undefined && value !== "").map(([key, value]) => [key, String(value)])).toString();

export function storefront(detail: Detail): Product {
  const p = detail.product, variants = detail.variants;
  const primary = imagesForColor(detail.gallery, detail.selectedColorId)[0];
  const sizes = [...new Set(variants.map(v => Number(v.size.label)).filter(Number.isFinite))].sort((a,b) => a-b);
  return { id: p.id, name: p.name, slug: p.slug, category: p.category.name,
    gender: p.gender === "MALE" ? "Nam" : p.gender === "FEMALE" ? "Nữ" : "Unisex", price: Number(p.price ?? 0),
    oldPrice: p.compareAtPrice ? Number(p.compareAtPrice) : undefined,
    status: p.badges.includes("SALE") ? "sale" : p.badges.includes("NEW") ? "new" : "standard",
    imageIndex: (primary?.spriteIndex ?? 0) as 0 | 1 | 2 | 3, imageUrl: apiAsset(primary?.url),
    selectedColorId: detail.selectedColorId,
    colors: detail.colors.map(c => ({ name: c.name, value: c.hexValue })), sizes,
    unavailableSizes: sizes.filter(size => !variants.some(v => Number(v.size.label) === size && v.available)),
    stock: variants.reduce((sum, v) => sum + (v.available ? v.availableQuantity : 0), 0),
    description: p.description ?? "", material: p.material ?? "", variants, gallery: detail.gallery, api: p };
}
export const productDetailForColor = (productId: number, colorId: number) =>
  apiRequest<Detail>(`/products/${productId}/detail?${queryString({ colorId })}`);
export async function productCards(filter: Record<string, string | number | undefined> = {}) {
  const page = await apiRequest<Page<CatalogProduct>>("/products?" + queryString({ size: 12, ...filter }));
  const requestedColors = String(filter.colorIds ?? "").split(",").map(Number).filter(id => id > 0);
  const items = await Promise.all(page.items.map(async p => {
    let detail = await apiRequest<Detail>("/products/" + p.id + "/detail");
    const requested = detail.colors.find(color => requestedColors.includes(color.id));
    if (requested && requested.id !== detail.selectedColorId) detail = await productDetailForColor(p.id, requested.id);
    return storefront(detail);
  }));
  return { ...page, items };
}
export function useProductCards(filter: Record<string, string | number | undefined> = {}, enabled = true) {
  return useQuery({ queryKey: ["catalog", "cards", filter], queryFn: () => productCards(filter), staleTime: 30000, enabled });
}
export function useAttributes(admin = false) {
  return useQuery({ queryKey: ["catalog", "attributes", admin], queryFn: () => apiRequest<Attributes>((admin ? "/admin" : "") + "/catalog/attributes") });
}
export function useCategories(admin = false) {
  return useQuery({ queryKey: ["catalog", "categories", admin], queryFn: () => apiRequest<Page<Category>>((admin ? "/admin" : "") + "/categories?size=100") });
}
