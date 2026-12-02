import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { ProductCard } from "@/components/store/product-card";
import { Button } from "@/components/ui/button";
import { useAttributes, useCategories, useProductCards } from "@/services/catalog";

export function ProductListing() {
  const [params, setParams] = useSearchParams();
  const searchQuery = params.get("q") || "";
  const [searchInput, setSearchInput] = useState({ source: searchQuery, value: searchQuery, composing: false });
  // Only external URL changes replace the draft; never feed each keystroke through navigation.
  if (searchInput.source !== searchQuery) {
    setSearchInput({ source: searchQuery, value: searchQuery, composing: false });
  }
  useEffect(() => {
    if (searchInput.composing || searchInput.value === searchQuery) return;
    const timeout = window.setTimeout(() => {
      setParams(current => {
        const next = new URLSearchParams(current);
        if (searchInput.value) next.set("q", searchInput.value);
        else next.delete("q");
        next.delete("page");
        return next;
      }, { replace: true });
    }, 300);
    return () => window.clearTimeout(timeout);
  }, [searchInput.value, searchInput.composing, searchQuery, setParams]);
  const categories = useCategories(), attributes = useAttributes();
  const rawPage = Number(params.get("page") || 0);
  const page = Number.isInteger(rawPage) && rawPage >= 0 ? rawPage : 0;
  const gender = params.get("gender") || ({ nam: "MALE", nu: "FEMALE" }[params.get("gioi-tinh") || ""] ?? "");
  const requestedSlug = params.get("danh-muc") || "";
  const slugAliases: Record<string,string> = { "chay-bo": "giay-chay-bo", "the-thao": "giay-the-thao", "thoi-trang": "giay-thoi-trang" };
  const categoryId = params.get("categoryId") || categories.data?.items.find(c => c.slug === (slugAliases[requestedSlug] || requestedSlug))?.id;
  const resolvingCategory = Boolean(requestedSlug && !params.get("categoryId") && categories.isPending);
  const unknownCategory = Boolean(requestedSlug && !params.get("categoryId") && categories.isSuccess && !categoryId);
  const sort = params.get("sort") || (params.get("sap-xep") === "moi" ? "newest" : "newest");
  const onSale = params.get("giam-gia") === "true";
  const query = useProductCards({ q: params.get("q") || undefined, categoryId, gender: gender || undefined,
    colorIds: params.get("colorIds") || undefined, sizeIds: params.get("sizeIds") || undefined,
    minPrice: params.get("minPrice") || undefined, maxPrice: params.get("maxPrice") || undefined,
    onSale: onSale ? "true" : undefined, sort, page }, !resolvingCategory && !unknownCategory);
  const change = (key: string, value: string) => { const next = new URLSearchParams(params); if (value && !(key === "sort" && value === "newest")) next.set(key, value); else next.delete(key); if (key === "gender") next.delete("gioi-tinh"); if (key === "sort") next.delete("sap-xep"); if (key !== "page") next.delete("page"); setParams(next); };
  const activeCount = [categoryId, gender, params.get("colorIds"), params.get("sizeIds"), params.get("minPrice"), params.get("maxPrice")].filter(Boolean).length;
  const filters = <div className="filter-panel catalog-filter-panel">
      <div className="filter-heading"><strong>Bộ lọc</strong><button type="button" onClick={() => { setSearchInput({ source: searchQuery, value: "", composing: false }); setParams(onSale ? { "giam-gia": "true" } : {}); }}>Xóa tất cả</button></div>
      <fieldset><legend>Danh mục và đối tượng</legend>
      <label className="field">Danh mục<select value={String(categoryId ?? "")} onChange={e => { const next = new URLSearchParams(params); next.delete("danh-muc"); if (e.target.value) next.set("categoryId", e.target.value); else next.delete("categoryId"); next.delete("page"); setParams(next); }}>
        <option value="">Tất cả</option>{categories.data?.items.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <label className="field">Giới tính<select value={gender} onChange={e => change("gender", e.target.value)}><option value="">Tất cả</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option><option value="UNISEX">Unisex</option></select></label>
      </fieldset><fieldset><legend>Màu sắc và kích cỡ</legend>
      <label className="field">Màu<select value={params.get("colorIds") || ""} onChange={e => change("colorIds", e.target.value)}><option value="">Tất cả</option>{attributes.data?.colors.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <label className="field">Size<select value={params.get("sizeIds") || ""} onChange={e => change("sizeIds", e.target.value)}><option value="">Tất cả</option>{attributes.data?.sizes.map(s => <option key={s.id} value={s.id}>{s.label}</option>)}</select></label>
      </fieldset><fieldset><legend>Khoảng giá (VND)</legend>
      <label className="field">Giá từ<input type="number" min={0} value={params.get("minPrice") || ""} onChange={e => change("minPrice", e.target.value)} /></label>
      <label className="field">Đến<input type="number" min={0} value={params.get("maxPrice") || ""} onChange={e => change("maxPrice", e.target.value)} /></label>
      </fieldset>
    </div>;
  return <div className="listing-layout">
    <aside className="desktop-filters" aria-label="Bộ lọc sản phẩm">{filters}</aside>
    <section className="listing-results">
      <div className="listing-toolbar">
        <label className="search-field"><Search size={18} aria-hidden="true" /><span className="sr-only">Tìm sản phẩm</span><input type="search" placeholder="Tìm theo tên sản phẩm" value={searchInput.value}
          onChange={e => { const value = e.target.value; setSearchInput(current => ({ ...current, source: searchQuery, value })); }}
          onCompositionStart={() => setSearchInput(current => ({ ...current, composing: true }))}
          onCompositionEnd={e => setSearchInput({ source: searchQuery, value: e.currentTarget.value, composing: false })} /></label>
        <Dialog.Root><Dialog.Trigger asChild><Button variant="outline" className="mobile-filter-button"><SlidersHorizontal size={18} aria-hidden="true" />Bộ lọc{activeCount > 0 && ` (${activeCount})`}</Button></Dialog.Trigger>
          <Dialog.Portal><Dialog.Overlay className="mobile-drawer-overlay" /><Dialog.Content className="filter-sheet" aria-describedby={undefined}><div className="filter-sheet-head"><Dialog.Title>Bộ lọc sản phẩm</Dialog.Title><Dialog.Close asChild><button type="button" className="icon-button" aria-label="Đóng bộ lọc"><X size={21} aria-hidden="true" /></button></Dialog.Close></div>{filters}<Dialog.Close asChild><Button variant="cobalt" className="w-full">Xem sản phẩm</Button></Dialog.Close></Dialog.Content></Dialog.Portal>
        </Dialog.Root>
        <div className="sort-field">
          <span id="sort-label">Sắp xếp</span>
          <Select.Root value={sort} onValueChange={value => change("sort", value)}>
            <Select.Trigger className="sort-select-trigger" aria-labelledby="sort-label">
              <Select.Value />
              <Select.Icon asChild><ChevronDown size={16} aria-hidden="true" /></Select.Icon>
            </Select.Trigger>
            <Select.Portal>
              <Select.Content className="sort-select-content" position="popper" sideOffset={6} align="end">
                <Select.Viewport className="sort-select-viewport">
                  {[
                    ["newest", "Mới nhất"],
                    ["price-asc", "Giá thấp đến cao"],
                    ["price-desc", "Giá cao đến thấp"],
                  ].map(([value, label]) => (
                    <Select.Item key={value} value={value} className="sort-select-item">
                      <Select.ItemText>{label}</Select.ItemText>
                      <Select.ItemIndicator className="sort-select-check"><Check size={15} aria-hidden="true" /></Select.ItemIndicator>
                    </Select.Item>
                  ))}
                </Select.Viewport>
              </Select.Content>
            </Select.Portal>
          </Select.Root>
        </div>
      </div>
      {(resolvingCategory || (query.isPending && !unknownCategory)) && <p role="status">Đang tải sản phẩm…</p>}
      {(query.error || categories.error || attributes.error) && <p role="alert">{(query.error || categories.error || attributes.error)?.message} <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></p>}
      {unknownCategory && !categories.error && <><p className="product-count">0 sản phẩm</p><p className="empty-state">Không có sản phẩm phù hợp.</p></>}
      {query.data && !unknownCategory && <><p className="product-count">{query.data.totalElements} sản phẩm</p>
        {!query.data.items.length && <p className="empty-state">{onSale ? "Hiện chưa có sản phẩm giảm giá phù hợp với lựa chọn của bạn." : "Không có sản phẩm phù hợp."}</p>}
        <div className="listing-grid">{query.data.items.map(p => <ProductCard key={p.id} product={p} />)}</div>
        <nav className="store-pagination" aria-label="Phân trang sản phẩm">
          <Button disabled={page === 0} onClick={() => change("page", String(page - 1))}>Trang trước</Button>
          <span>{page + 1} / {Math.max(1, query.data.totalPages)}</span>
          <Button disabled={page + 1 >= query.data.totalPages} onClick={() => change("page", String(page + 1))}>Trang sau</Button>
        </nav></>}
    </section>
  </div>;
}
import * as Dialog from "@radix-ui/react-dialog";
import * as Select from "@radix-ui/react-select";
import { Check, ChevronDown, Search, SlidersHorizontal, X } from "lucide-react";
