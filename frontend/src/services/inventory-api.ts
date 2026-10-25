import { apiClient } from "@/lib/api-client";
import type {
  InventoryMovement,
  StockAdjustmentPayload,
  StockCheckResult,
  VariantQuantityItem,
  VariantStock,
} from "@/types/inventory";

export const inventoryApi = {
  getVariantStock(variantId: number): Promise<VariantStock> {
    return apiClient<VariantStock>(`/api/inventory/variants/${variantId}`);
  },

  getProductVariantsStock(productId: number): Promise<VariantStock[]> {
    return apiClient<VariantStock[]>(`/api/inventory/products/${productId}`);
  },

  checkAvailability(items: VariantQuantityItem[]): Promise<StockCheckResult> {
    return apiClient<StockCheckResult>("/api/inventory/check-availability", {
      method: "POST",
      body: JSON.stringify({ items }),
    });
  },

  adjustStock(payload: StockAdjustmentPayload, operator = "ADMIN"): Promise<VariantStock> {
    return apiClient<VariantStock>("/api/inventory/adjust", {
      method: "POST",
      headers: {
        "X-Operator-User": operator,
      },
      body: JSON.stringify(payload),
    });
  },

  getMovementHistory(variantId: number): Promise<InventoryMovement[]> {
    return apiClient<InventoryMovement[]>(`/api/inventory/movements/${variantId}`);
  },
};
