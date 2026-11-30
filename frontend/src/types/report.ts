export interface DailyRevenuePoint {
  date: string;
  revenue: number;
  orderCount: number;
}

export interface TopProductItem {
  productCode: string;
  productName: string;
  quantitySold: number;
  totalRevenue: number;
}

export interface RecentOrderItem {
  orderId: number;
  orderCode: string;
  recipientName: string;
  orderedAt: string;
  totalAmount: number;
  status: string;
  paymentMethod: string;
}

export interface DashboardSummary {
  startDate: string;
  endDate: string;
  days: number;
  cashCollected: number | string;
  transferCollected: number | string;
  totalRevenue: number;
  totalOrders: number;
  totalProducts: number;
  averageOrderValue: number;
  totalStock: number;
  lowStockCount: number;
  revenueChart: DailyRevenuePoint[];
  orderStatusCounts: Record<string, number>;
  topSellingProducts: TopProductItem[];
  recentOrders: RecentOrderItem[];
}
