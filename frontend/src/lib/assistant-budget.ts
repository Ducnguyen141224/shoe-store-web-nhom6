import { formatPrice } from "@/lib/format";
import type { AssistantComparison } from "@/services/assistant";

export function assistantBudgetLabel(needs: AssistantComparison["needs"]): string | null {
  if (needs.minPrice != null && needs.maxPrice != null)
    return `Từ ${formatPrice(Number(needs.minPrice))} đến ${formatPrice(Number(needs.maxPrice))}`;
  if (needs.minPrice != null) return `Từ ${formatPrice(Number(needs.minPrice))} trở lên`;
  if (needs.maxPrice != null) return `Tối đa ${formatPrice(Number(needs.maxPrice))}`;
  return needs.unlimitedBudget ? "Không giới hạn ngân sách" : null;
}
