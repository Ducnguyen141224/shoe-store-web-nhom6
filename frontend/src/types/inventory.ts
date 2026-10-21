export type InventoryMovementType =
  | "INITIAL_STOCK"
  | "PURCHASE_DEDUCTION"
  | "ORDER_CANCEL_RESTORE"
  | "MANUAL_ADJUSTMENT"
  | "RETURN_RESTORE";

export type VariantStock = {
  id: number;
  productId: number;
  sku: string;
  colorName: string;
  colorHex?: string;
  size: number;
  stockQuantity: number;
  version: number;
  updatedAt?: string;
};

export type VariantQuantityItem = {
  variantId: number;
  quantity: number;
};

export type VariantAvailabilityDetail = {
  variantId: number;
  sku: string;
  requestedQuantity: number;
  availableStock: number;
  inStock: boolean;
};

export type StockCheckResult = {
  available: boolean;
  details: VariantAvailabilityDetail[];
};

export type StockAdjustmentPayload = {
  variantId: number;
  newQuantity: number;
  reason: string;
  operationKey?: string;
};

export type InventoryMovement = {
  id: number;
  variantId: number;
  orderId?: number;
  orderCode?: string;
  quantityDelta: number;
  movementType: InventoryMovementType;
  previousStock: number;
  newStock: number;
  operationKey: string;
  reason?: string;
  operatedBy?: string;
  createdAt: string;
};
