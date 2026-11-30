export function localDateTime(iso: string | null) {
  if (!iso) return "";
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? "" : new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}

export function promotionEndIn(days: number, now = new Date()) {
  const end = new Date(now);
  end.setDate(end.getDate() + days);
  end.setHours(23, 59, 0, 0);
  return localDateTime(end.toISOString());
}

export function promotionPrice(price: string | null, type: "PERCENT" | "FIXED", value: string) {
  const base = Number(price), discount = Number(value);
  if (!Number.isFinite(base) || base <= 0 || !Number.isSafeInteger(discount) || discount < 1
      || (type === "PERCENT" ? discount > 99 : discount >= base)) return null;
  return Math.max(1, base - (type === "PERCENT" ? Math.round(base * discount / 100) : discount));
}

export const promotionStatusLabels = { DISABLED: "Đã tắt", SCHEDULED: "Sắp bắt đầu", EXPIRED: "Đã kết thúc", RUNNING: "Đang áp dụng" };

export function dateLabel(iso: string | null) {
  return iso ? new Date(iso).toLocaleString("vi-VN", { hour: "2-digit", minute: "2-digit", day: "2-digit", month: "2-digit", year: "numeric" }) : "Không giới hạn";
}
