import type { ExchangeHolding } from "@/services/exchanges";
import type { OrderItem } from "@/services/order-api";

export type ExchangeLine = OrderItem & { selectionId: string; sourceExchangeId?: string };

// The order snapshot stays unchanged; each receipt is a separate quantity the customer holds.
export function exchangeLines(items: OrderItem[], holdings: ExchangeHolding[]): ExchangeLine[] {
  return holdings.filter(holding => holding.remainingQuantity > 0).flatMap(holding => {
    const original = items.find(item => item.id === holding.orderItemId);
    if (!original) return [];
    return [{ ...original, selectionId: holding.sourceExchangeId ? `exchange:${holding.sourceExchangeId}` : original.id,
      sourceExchangeId: holding.sourceExchangeId ?? undefined, colorName: holding.color, sizeLabel: holding.size,
      quantity: holding.remainingQuantity }];
  });
}
