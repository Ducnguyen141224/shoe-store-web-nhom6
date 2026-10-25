import { useId } from "react";
import type { DemoOrder } from "@/types/product";
import { formatPrice } from "@/data/products";

export function DashboardChart({
  orders,
  end,
  days,
  mode,
  dailyPoints,
  isLive,
}: {
  orders: DemoOrder[];
  end: number;
  days: number;
  mode: "line" | "bar";
  dailyPoints?: { label: string; value: number }[];
  isLive?: boolean;
}) {
  const gradient = useId();
  const endDate = new Date(end);
  const start = new Date(endDate.getFullYear(), endDate.getMonth(), endDate.getDate() - days + 1);
  const points = (dailyPoints && dailyPoints.length > 0)
    ? dailyPoints
    : Array.from({ length: days }, (_, index) => {
        const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + index);
        const value = orders.filter(order => {
          const [d, m, y] = order.date.split("/").map(Number);
          const time = new Date(y, m - 1, d).getTime();
          return time >= start.getTime() && time <= date.getTime();
        }).reduce((sum, order) => sum + order.total, 0);
        return { label: date.toLocaleDateString("vi-VN", { day: "2-digit", month: "2-digit" }), value };
      });
  const total = points.reduce((sum, p) => sum + p.value, 0);
  const maximum = Math.max(...points.map(point => point.value), 1);
  const coords = points.map((point, index) => ({ ...point, x: 20 + index / Math.max(days - 1, 1) * 560, y: 160 - point.value / maximum * 130 }));
  const line = coords.map(point => `${point.x},${point.y}`).join(" ");
  return <div className="admin-revenue-chart"><svg viewBox="0 0 600 195" role="img" aria-label={`Doanh thu trong ${days} ngày, tổng ${formatPrice(total)}`}>
    <defs><linearGradient id={gradient} x1="0" x2="0" y1="0" y2="1"><stop offset="0%" stopColor="currentColor" stopOpacity=".18" /><stop offset="100%" stopColor="currentColor" stopOpacity="0" /></linearGradient></defs>
    {[30, 73, 116, 160].map(y => <line key={y} x1="20" x2="580" y1={y} y2={y} className="admin-chart-grid" />)}
    {mode === "line" ? <><polygon points={`20,160 ${line} 580,160`} fill={`url(#${gradient})`} /><polyline points={line} fill="none" stroke="currentColor" strokeWidth="3" strokeLinejoin="round" strokeLinecap="round" /><circle cx="580" cy={coords.at(-1)?.y ?? 160} r="5" fill="var(--admin-panel)" stroke="currentColor" strokeWidth="3" /></> : coords.map(point => <rect key={point.label} x={point.x - 560 / days / 3} y={point.y} width={560 / days * .6} height={160 - point.y} rx="3" fill="currentColor"><title>{point.label}: {formatPrice(point.value)}</title></rect>)}
    {coords.filter((_, index) => index % Math.ceil(days / 6) === 0 || index === days - 1).map(point => <text key={point.label} x={point.x} y="188" textAnchor="middle">{point.label}</text>)}
  </svg><span className="admin-chart-caption">{isLive ? "Dữ liệu thực tế từ máy chủ" : "Giá trị lũy kế · Dữ liệu minh họa đến " + endDate.toLocaleDateString("vi-VN")}</span></div>;
}
