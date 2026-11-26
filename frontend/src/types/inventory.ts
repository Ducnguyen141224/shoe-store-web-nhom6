export type InventoryMovementType =
  | "INITIAL_STOCK"
  | "PURCHASE_DEDUCTION"
  | "ORDER_CANCEL_RESTORE"
  | "MANUAL_ADJUSTMENT"
  | "RETURN_RESTORE";

export type VariantStock = {
  id: number;
  productId: number;
  colorId: number;
  sizeId: number;
  sku: string;
  stockQuantity: number;
  active: boolean;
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
  expectedVersion: number;
  reason?: string;
  operationKey?: string;
  actorId?: number;
};

export type InventoryMovement = {
  id: number;
  variantId: number;
  orderId?: number;
  deltaQuantity: number;
  reason?: string;
  operationKey: string;
  actorId?: number;
  occurredAt: string;
};
