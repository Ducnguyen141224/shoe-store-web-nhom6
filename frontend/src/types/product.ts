export type ProductStatus = "new" | "bestseller" | "sale" | "standard";

export type Product = {
  id: number;
  name: string;
  slug: string;
  category: string;
  gender: "Nam" | "Nữ" | "Unisex";
  price: number;
  oldPrice?: number;
  status: ProductStatus;
  imageIndex: 0 | 1 | 2 | 3;
  imageUrl?: string;
  selectedColorId?: number | null;
  colors: { name: string; value: string }[];
  sizes: number[];
  unavailableSizes: number[];
  stock: number;
  description: string;
  material: string;
  variants?: import("@/services/catalog").Variant[];
  gallery?: import("@/services/catalog").CatalogImage[];
  api?: import("@/services/catalog").CatalogProduct;
};

export type CartItem = {
  id: string;
  product: Product;
  size: number;
  color: string;
  quantity: number;
};

export type OrderStatus = "Chờ xác nhận" | "Đã xác nhận" | "Đang giao hàng" | "Hoàn thành" | "Đã hủy";

export type DemoOrder = {
  code: string;
  customer: string;
  date: string;
  items: number;
  total: number;
  status: OrderStatus;
};
