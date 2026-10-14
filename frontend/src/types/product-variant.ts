export type ProductColorOption = {
  id: string;
  name: string;
  value: string;
  skuCode: string;
};

export type ProductVariantDraft = {
  key: string;
  color: ProductColorOption;
  size: number;
  sku: string;
  stock: number;
};
