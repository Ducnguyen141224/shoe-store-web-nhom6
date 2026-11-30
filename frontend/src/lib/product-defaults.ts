import type { Attributes, Variant } from "@/services/catalog";

export function suggestedSku(productCode: string, color: Attributes["colors"][number], size: Attributes["sizes"][number]) {
  const value = `${productCode}-${color.code}-${size.code}`.toUpperCase();
  return value.length <= 100 ? value : `${productCode.slice(0, 40)}-C${color.id}-S${size.id}`.toUpperCase();
}

export function nextVariantOptions(attributes: Attributes, variants: Variant[], preferredColorId = "") {
  const colors = attributes.colors.filter(color => color.active);
  const ordered = [...colors.filter(color => String(color.id) === preferredColorId), ...colors.filter(color => String(color.id) !== preferredColorId)];
  for (const color of ordered) {
    const size = attributes.sizes.find(size => size.active && !variants.some(variant => variant.color.id === color.id && variant.size.id === size.id));
    if (size) return { colorId: String(color.id), sizeId: String(size.id) };
  }
  return { colorId: "", sizeId: "" };
}

export function suggestedDescription(name: string, category: string, gender: string, material: string) {
  if (!name.trim()) return "";
  const audience = gender === "MALE" ? "nam" : gender === "FEMALE" ? "nữ" : "nam và nữ";
  return `${name.trim()}${category ? ` thuộc danh mục ${category}` : ""}, dành cho ${audience}.${material.trim() ? ` Chất liệu: ${material.trim()}.` : ""}`;
}
