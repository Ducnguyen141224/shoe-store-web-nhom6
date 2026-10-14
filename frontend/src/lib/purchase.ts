import type { CartItem } from "@/types/product";

export const FREE_SHIPPING_THRESHOLD = 1500000;
export const SHIPPING_FEE = 30000;

export function shippingFee(subtotal: number) {
  return subtotal >= FREE_SHIPPING_THRESHOLD ? 0 : SHIPPING_FEE;
}

export type DemoReceipt = {
  items: CartItem[];
  subtotal: number;
  shipping: number;
  recipient: string;
  phone: string;
  address: string;
};
