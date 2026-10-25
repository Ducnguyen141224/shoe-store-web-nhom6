import { useId, useState } from "react";
import { formatPrice } from "@/lib/format";

export function DashboardChart({ days, mode, dailyPoints, metric = "revenue" }: {
  days: number; mode: "line" | "bar"; dailyPoints: { label: string; value: number }[]; metric?: "revenue" | "orders";
}) {
  const gradient = useId();
  const [active, setActive] = useState<number | null>(null);
  const maximum = Math.max(...dailyPoints.map(p => p.value), 1);
  const ceiling = metric === "orders" ? Math.ceil(maximum / 4) * 4 : maximum;
  const coords = dailyPoints.map((p, i) => ({ ...p, x: 62 + i / Math.max(dailyPoints.length - 1, 1) * 612, y: 202 - p.value / ceiling * 162 }));
  const line = coords.map(p => p.x + "," + p.y).join(" ");
  const valueText = (value: number) => metric === "orders" ? new Intl.NumberFormat("vi-VN").format(value) + " đơn" : formatPrice(value);
  const axisText = (value: number) => metric === "orders" ? String(Math.round(value)) : new Intl.NumberFormat("vi-VN", { notation: "compact", maximumFractionDigits: 1 }).format(value) + " ₫";
  const selected = active === null ? undefined : coords[active];
  return <div className="sales-revenue-chart">
    <svg viewBox="0 0 700 245" role="img" aria-label={(metric === "orders" ? "Số đơn" : "Giá trị đơn") + " trong " + days + " ngày"} onPointerLeave={() => setActive(null)}>
      <defs><linearGradient id={gradient} x1="0" x2="0" y1="0" y2="1"><stop offset="0%" stopColor="currentColor" stopOpacity=".22" /><stop offset="100%" stopColor="currentColor" stopOpacity=".015" /></linearGradient></defs>
      {[0,1,2,3,4].map(i => <g key={i}><line x1="62" x2="674" y1={202-i*40.5} y2={202-i*40.5} className="sales-chart-grid" /><text x="50" y={206-i*40.5} textAnchor="end" className="sales-axis-label">{axisText(ceiling*i/4)}</text></g>)}
      {mode === "line" ? <><polygon points={"62,202 " + line + " " + (coords.at(-1)?.x ?? 674) + ",202"} fill={"url(#" + gradient + ")"} /><polyline points={line} fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinejoin="round" strokeLinecap="round" /></> : coords.map(p=><rect key={p.label} x={p.x-612/Math.max(days,1)*.3} y={p.y} width={612/Math.max(days,1)*.6} height={202-p.y} rx="3" fill="currentColor" />)}
      {coords.filter((_,i)=> i%Math.max(1,Math.ceil(coords.length/6))===0 || i===coords.length-1).map(p=><text key={p.label} x={p.x} y="230" textAnchor="middle" className="sales-axis-label">{p.label.slice(0,5)}</text>)}
      {coords.map((p,i)=><rect key={p.label} x={Math.max(62,p.x-612/Math.max(coords.length-1,1)/2)} y="28" width={Math.max(8,612/Math.max(coords.length-1,1))} height="180" fill="transparent" onPointerEnter={()=>setActive(i)}><title>{p.label}: {valueText(p.value)}</title></rect>)}
      {selected && <g pointerEvents="none"><line x1={selected.x} x2={selected.x} y1="32" y2="202" className="sales-chart-marker" /><circle cx={selected.x} cy={selected.y} r="5" fill="currentColor" stroke="var(--admin-panel)" strokeWidth="3" /></g>}
    </svg>
    {selected && <p className="sales-chart-tooltip" role="status">{selected.label}<strong>{valueText(selected.value)}</strong></p>}
    <details className="sales-chart-data"><summary>Xem số liệu theo ngày</summary><div><table><caption>{metric === "revenue" ? "Giá trị đơn hàng" : "Số đơn hàng"} theo ngày</caption><thead><tr><th>Ngày</th><th>{metric === "revenue" ? "Giá trị" : "Số đơn"}</th></tr></thead><tbody>{dailyPoints.map(p=><tr key={p.label}><td>{p.label}</td><td>{valueText(p.value)}</td></tr>)}</tbody></table></div></details>
  </div>;
}
