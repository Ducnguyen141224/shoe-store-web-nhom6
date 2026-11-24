import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import type { AssistantComparison } from "@/services/assistant";
import { formatPrice } from "@/lib/format";

const purposeLabels: Record<string, string> = {
  "di hang ngay": "Đi hằng ngày",
  "di hoc": "Đi học", "di lam": "Đi làm", "di choi": "Đi chơi", "di bo": "Đi bộ",
  "chay bo": "Chạy bộ", "tap gym": "Tập gym", "tap luyen": "Tập luyện",
  "du lich": "Du lịch", "dao pho": "Dạo phố", "choi the thao": "Chơi thể thao",
};
const colorLabels: Record<string, string> = {
  den: "Đen", trang: "Trắng", xanh: "Xanh", do: "Đỏ", hong: "Hồng", vang: "Vàng", nau: "Nâu", xam: "Xám", be: "Be",
};

export function AssistantComparisonTable({ comparison, onProductClick }: {
  comparison: AssistantComparison;
  onProductClick: (productId: number) => void;
}) {
  const { products, needs, questions, notices } = comparison;
  const requirements = [
    needs.purpose ? purposeLabels[needs.purpose] ?? needs.purpose : null,
    needs.maxPrice != null ? `Tối đa ${formatPrice(Number(needs.maxPrice))}` : needs.unlimitedBudget ? "Không giới hạn ngân sách" : null,
    needs.color ? `Màu ${colorLabels[needs.color] ?? needs.color}` : null,
    needs.size ? `Size ${needs.size}` : null,
    needs.gender,
  ].filter(Boolean);
  const rows: { label: string; value: (product: AssistantComparison["products"][number]) => ReactNode }[] = [
    { label: "Giá bán", value: p => p.price != null ? formatPrice(Number(p.price)) : "Chưa có giá" },
    { label: "Danh mục", value: p => p.category || "Chưa có thông tin" },
    { label: "Đối tượng", value: p => p.gender },
    { label: "Chất liệu", value: p => p.material?.trim() || "Chưa có thông tin" },
    { label: "Mô tả", value: p => p.description?.trim()
      ? <details><summary className="min-h-9 cursor-pointer underline underline-offset-2">Đọc mô tả</summary><p className="mt-1 whitespace-pre-wrap">{p.description}</p></details>
      : "Chưa có thông tin" },
    { label: "Màu và size còn hàng", value: p => p.variants.length
      ? <details><summary className="min-h-9 cursor-pointer underline underline-offset-2">{p.variants.length} lựa chọn</summary>
          <ul className="mt-1 space-y-1">{p.variants.map(v => <li key={`${v.color}-${v.size}`}>{v.color} · {v.size} · còn {v.quantity} đôi</li>)}</ul>
        </details>
      : "Hiện hết hàng" },
    { label: "Đối chiếu điều kiện", value: p => p.limitations.length
      ? <ul className="space-y-1">{p.limitations.map(reason => <li key={reason}>{reason}</li>)}</ul>
      : "Đáp ứng điều kiện giá, màu, size đã nêu" },
  ];

  return <section aria-label="So sánh sản phẩm" className="mt-2 w-full min-w-0 rounded-xl border border-black/20 p-3 text-xs leading-relaxed">
    <p className="font-semibold">So sánh {products.length} sản phẩm</p>
    {requirements.length > 0 && <p className="mt-1 text-black/70">Nhu cầu của bạn · {requirements.join(" · ")}</p>}
    {products.length > 0 && <>
      <p className="mt-2 text-[11px] text-black/65">Cuộn ngang để xem các sản phẩm. Giá và tồn kho được kiểm tra tại thời điểm so sánh.</p>
      <div role="region" aria-label="Bảng so sánh có thể cuộn ngang" tabIndex={0}
        className="mt-2 max-w-full overflow-x-auto rounded border border-black/10 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2">
        <table className="w-full border-collapse text-left">
          <caption className="sr-only">Đối chiếu sản phẩm theo nhu cầu và thông tin cửa hàng</caption>
          <thead><tr>
            <th scope="col" className="sticky left-0 z-10 min-w-28 border-b border-black/15 bg-neutral-100 p-2 align-top">Tiêu chí</th>
            {products.map((product, index) => <th scope="col" key={product.id} className="min-w-44 max-w-56 break-words border-b border-l border-black/15 p-2 align-top">
              <span className="block text-[10px] font-normal text-black/60">Sản phẩm {index + 1}</span>
              <Link to={`/san-pham/${encodeURIComponent(product.slug)}`} onClick={() => onProductClick(product.id)}
                className="inline-flex min-h-9 items-center underline underline-offset-2 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2">{product.name}</Link>
            </th>)}
          </tr></thead>
          <tbody>{rows.map(row => <tr key={row.label}>
            <th scope="row" className="sticky left-0 z-10 border-t border-black/10 bg-neutral-50 p-2 align-top font-medium">{row.label}</th>
            {products.map(product => <td key={product.id} className="border-l border-t border-black/10 p-2 align-top">{row.value(product)}</td>)}
          </tr>)}</tbody>
        </table>
      </div>
    </>}
    {notices.length > 0 && <ul className="mt-3 space-y-1">{notices.map(notice => <li key={notice}>{notice}</li>)}</ul>}
    {questions.length > 0 && <div className="mt-3 border-t border-black/10 pt-2">
      <p className="font-medium">Bạn cho Sole biết thêm nhé</p>
      <ul className="mt-1 list-disc space-y-1 pl-4">{questions.map(question => <li key={question}>{question}</li>)}</ul>
      <p className="mt-2 text-black/65">Trả lời trong ô chat để tiếp tục chọn mẫu phù hợp.</p>
    </div>}
  </section>;
}
