import { Check, PackageOpen } from "lucide-react";
import { useMemo, useState, type CSSProperties } from "react";

import { productColorOptions, productSizeOptions } from "@/data/product-attributes";
import type { ProductVariantDraft } from "@/types/product-variant";

type ProductVariantBuilderProps = {
  baseSku: string;
};

export function ProductVariantBuilder({ baseSku }: ProductVariantBuilderProps) {
  const [selectedColorIds, setSelectedColorIds] = useState<string[]>([]);
  const [selectedSizes, setSelectedSizes] = useState<number[]>([]);
  const [stockByVariant, setStockByVariant] = useState<Record<string, string>>({});

  const normalizedBaseSku = baseSku.trim().toLocaleUpperCase("vi").replace(/\s+/g, "-") || "SKU";
  const variants = useMemo<ProductVariantDraft[]>(
    () =>
      selectedColorIds.flatMap((colorId) => {
        const color = productColorOptions.find((option) => option.id === colorId);
        if (!color) return [];

        return selectedSizes.map((size) => {
          const key = `${color.id}-${size}`;
          return {
            key,
            color,
            size,
            sku: `${normalizedBaseSku}-${color.skuCode}-${size}`,
            stock: Number(stockByVariant[key] || 0),
          };
        });
      }),
    [normalizedBaseSku, selectedColorIds, selectedSizes, stockByVariant],
  );

  const toggleColor = (colorId: string) => {
    setSelectedColorIds((current) =>
      current.includes(colorId) ? current.filter((id) => id !== colorId) : [...current, colorId],
    );
  };

  const toggleSize = (size: number) => {
    setSelectedSizes((current) =>
      current.includes(size) ? current.filter((value) => value !== size) : [...current, size],
    );
  };

  return (
    <section className="admin-variant-builder" aria-labelledby="variant-builder-title">
      <header className="admin-variant-builder-head">
        <div>
          <h3 id="variant-builder-title">Biến thể sản phẩm</h3>
          <p>Chọn từ danh mục chuẩn; hệ thống tự tạo từng tổ hợp màu và size.</p>
        </div>
        <span aria-live="polite">{variants.length} biến thể</span>
      </header>

      <div className="admin-variant-selectors">
        <fieldset className="admin-variant-selector">
          <legend>Màu sắc</legend>
          <p>Chỉ sử dụng màu đã được định nghĩa trong catalog.</p>
          <div className="admin-color-options">
            {productColorOptions.map((color) => {
              const selected = selectedColorIds.includes(color.id);
              return (
                <button
                  key={color.id}
                  type="button"
                  aria-pressed={selected}
                  onClick={() => toggleColor(color.id)}
                >
                  <span
                    className="admin-color-swatch"
                    style={{ "--variant-swatch": color.value } as CSSProperties}
                    aria-hidden="true"
                  >
                    {selected && <Check size={13} />}
                  </span>
                  {color.name}
                </button>
              );
            })}
          </div>
        </fieldset>

        <fieldset className="admin-variant-selector">
          <legend>Kích thước EU</legend>
          <p>Chọn các size đang được áp dụng cho mẫu giày này.</p>
          <div className="admin-size-options">
            {productSizeOptions.map((size) => (
              <button
                key={size}
                type="button"
                aria-pressed={selectedSizes.includes(size)}
                onClick={() => toggleSize(size)}
              >
                {size}
              </button>
            ))}
          </div>
        </fieldset>
      </div>

      {variants.length === 0 ? (
        <div className="admin-variant-empty">
          <PackageOpen size={22} aria-hidden="true" />
          <div>
            <strong>Chưa có biến thể</strong>
            <span>Chọn ít nhất một màu và một size để tạo danh sách tồn kho.</span>
          </div>
        </div>
      ) : (
        <div className="admin-variant-matrix">
          <div className="admin-variant-matrix-head" aria-hidden="true">
            <span>Màu sắc</span>
            <span>Size</span>
            <span>SKU dự kiến</span>
            <span>Tồn kho</span>
          </div>
          <ul aria-label="Danh sách biến thể sản phẩm">
            {variants.map((variant) => (
              <li key={variant.key}>
                <span className="admin-variant-color">
                  <span
                    className="admin-color-swatch"
                    style={{ "--variant-swatch": variant.color.value } as CSSProperties}
                    aria-hidden="true"
                  />
                  <strong>{variant.color.name}</strong>
                </span>
                <span className="admin-variant-size" data-label="Size">{variant.size}</span>
                <code>{variant.sku}</code>
                <label className="admin-variant-stock">
                  <span className="sr-only">Tồn kho {variant.color.name}, size {variant.size}</span>
                  <input
                    type="number"
                    min="0"
                    inputMode="numeric"
                    value={stockByVariant[variant.key] ?? ""}
                    onChange={(event) =>
                      setStockByVariant((current) => ({
                        ...current,
                        [variant.key]: event.target.value,
                      }))
                    }
                    placeholder="0"
                  />
                </label>
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  );
}
