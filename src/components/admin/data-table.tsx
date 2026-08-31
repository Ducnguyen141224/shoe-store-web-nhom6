import type { ReactNode } from "react";

type Column<T> = { key: string; label: string; render: (row: T) => ReactNode };
export function DataTable<T>({ rows, columns, getKey }: { rows: T[]; columns: Column<T>[]; getKey: (row: T) => string | number }) {
  return <div className="admin-table-wrap"><table className="admin-table"><thead><tr>{columns.map((column) => <th key={column.key}>{column.label}</th>)}</tr></thead><tbody>{rows.map((row) => <tr key={getKey(row)}>{columns.map((column) => <td data-label={column.label} key={column.key}>{column.render(row)}</td>)}</tr>)}</tbody></table></div>;
}
