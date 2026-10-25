const statuses = ["Hoàn thành", "Đang giao hàng", "Đã xác nhận", "Chờ xác nhận", "Đã hủy"];
export function DashboardDistribution({ counts }: { counts: Record<string, number> }) {
  const entries = statuses.map((name, index) => ({ name, value: Number(counts[name] ?? 0), index }));
  const total = entries.reduce((sum, entry) => sum + entry.value, 0);
  const circumference = 2 * Math.PI * 72;
  return <div className="sales-donut-content">
    <div className="sales-donut">
      <svg viewBox="0 0 200 200" role="img" aria-label={total ? "Phân bổ " + total + " đơn hàng theo trạng thái" : "Chưa có đơn hàng"}>
        <circle cx="100" cy="100" r="72" fill="none" stroke="var(--admin-panel-muted)" strokeWidth="27" />
        {entries.map((entry, i) => {
          const offset = entries.slice(0, i).reduce((sum, p) => sum + p.value, 0);
          return total > 0 && entry.value > 0 ? <circle key={entry.name} className={"sales-ring sales-ring-" + entry.index} cx="100" cy="100" r="72" fill="none" strokeWidth="27" strokeDasharray={entry.value / total * circumference + " " + circumference} strokeDashoffset={-offset / total * circumference} transform="rotate(-90 100 100)"><title>{entry.name}: {entry.value} đơn</title></circle> : null;
        })}
      </svg>
      <div className="sales-donut-total"><strong>{new Intl.NumberFormat("vi-VN").format(total)}</strong><span>Tổng đơn hàng</span></div>
    </div>
    <ul className="sales-donut-legend">{entries.map(entry => <li key={entry.name}><i className={"sales-dot sales-dot-" + entry.index} aria-hidden="true" /><span>{entry.name}</span><strong>{total ? Math.round(entry.value / total * 100) : 0}%</strong><small>{entry.value} đơn</small></li>)}</ul>
  </div>;
}
