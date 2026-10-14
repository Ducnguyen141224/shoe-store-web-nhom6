import type { ProductColorOption } from "@/types/product-variant";

// Dữ liệu minh họa tạm thời. Thay các export này bằng service API khi backend sẵn sàng.
export const productColorOptions: ProductColorOption[] = [
  { id: "white", name: "Trắng", value: "#F7F7F5", skuCode: "WH" },
  { id: "black", name: "Đen", value: "#17181A", skuCode: "BK" },
  { id: "gray", name: "Xám", value: "#777D86", skuCode: "GY" },
  { id: "silver", name: "Bạc", value: "#BFC4CC", skuCode: "SL" },
  { id: "cream", name: "Kem", value: "#E7E2D6", skuCode: "CR" },
  { id: "cobalt", name: "Cobalt", value: "#1746E0", skuCode: "CB" },
];

export const productSizeOptions = [36, 37, 38, 39, 40, 41, 42, 43, 44];
