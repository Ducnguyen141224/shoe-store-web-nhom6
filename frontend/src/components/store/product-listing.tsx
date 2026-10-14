import * as Dialog from "@radix-ui/react-dialog";
import { Search, SlidersHorizontal, X } from "lucide-react";
import { useMemo, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { ProductCard } from "@/components/store/product-card";
import { Button } from "@/components/ui/button";
import { products } from "@/data/products";

const categories = ["Giày chạy bộ", "Giày thể thao", "Giày thời trang"];
const sizes = [36, 37, 38, 39, 40, 41, 42, 43, 44];

type Filters = { categories: string[]; sizes: number[]; gender: string };
const initialFilters: Filters = { categories: [], sizes: [], gender: "" };

function FilterPanel({ filters, setFilters }: { filters: Filters; setFilters: (value: Filters) => void }) {
  const toggleCategory = (category: string) => setFilters({ ...filters, categories: filters.categories.includes(category) ? filters.categories.filter((item) => item !== category) : [...filters.categories, category] });
  const toggleSize = (size: number) => setFilters({ ...filters, sizes: filters.sizes.includes(size) ? filters.sizes.filter((item) => item !== size) : [...filters.sizes, size] });
  return (
    <div className="filter-panel">
      <div className="filter-heading"><strong>Bộ lọc</strong><button onClick={() => setFilters(initialFilters)}>Xóa tất cả</button></div>
      <fieldset><legend>Danh mục</legend>{categories.map((category) => <label className="check-row" key={category}><input type="checkbox" checked={filters.categories.includes(category)} onChange={() => toggleCategory(category)} />{category}</label>)}</fieldset>
      <fieldset><legend>Đối tượng</legend>{["Nam", "Nữ", "Unisex"].map((gender) => <label className="check-row" key={gender}><input type="radio" name="gender" checked={filters.gender === gender} onChange={() => setFilters({ ...filters, gender })} />{gender}</label>)}</fieldset>
      <fieldset><legend>Size</legend><div className="size-filter-grid">{sizes.map((size) => <button type="button" data-active={filters.sizes.includes(size)} onClick={() => toggleSize(size)} key={size}>{size}</button>)}</div></fieldset>
    </div>
  );
}

export function ProductListing() {
  const [searchParams] = useSearchParams();
  const [filters, setFilters] = useState<Filters>(() => {
    const category = { "chay-bo": "Giày chạy bộ", "the-thao": "Giày thể thao", "thoi-trang": "Giày thời trang" }[searchParams.get("danh-muc") ?? ""];
    const gender = { nam: "Nam", nu: "Nữ", unisex: "Unisex" }[searchParams.get("gioi-tinh") ?? ""];
    return { categories: category ? [category] : [], sizes: [], gender: gender ?? "" };
  });
  const [query, setQuery] = useState("");
  const [sort, setSort] = useState(() => searchParams.get("sap-xep") === "moi" ? "new" : "popular");
  const activeCount = filters.categories.length + filters.sizes.length + (filters.gender ? 1 : 0);
  const filtered = useMemo(() => {
    const result = products.filter((product) => {
      const matchesQuery = product.name.toLocaleLowerCase("vi").includes(query.toLocaleLowerCase("vi"));
      const matchesCategory = filters.categories.length === 0 || filters.categories.includes(product.category);
      const matchesGender = !filters.gender || product.gender === filters.gender;
      const matchesSize = filters.sizes.length === 0 || filters.sizes.some((size) => product.sizes.includes(size) && !product.unavailableSizes.includes(size));
      return matchesQuery && matchesCategory && matchesGender && matchesSize;
    });
    return [...result].sort((a, b) => sort === "price-low" ? a.price - b.price : sort === "price-high" ? b.price - a.price : sort === "new" ? Number(b.status === "new") - Number(a.status === "new") : Number(b.status === "bestseller") - Number(a.status === "bestseller"));
  }, [filters, query, sort]);

  return (
    <div className="listing-layout">
      <aside className="desktop-filters" aria-label="Bộ lọc sản phẩm"><FilterPanel filters={filters} setFilters={setFilters} /></aside>
      <section className="listing-results" aria-live="polite">
        <div className="listing-toolbar">
          <label className="search-field"><Search size={18} aria-hidden="true" /><span className="sr-only">Tìm sản phẩm</span><input type="search" placeholder="Tìm theo tên sản phẩm" value={query} onChange={(event) => setQuery(event.target.value)} /></label>
          <Dialog.Root>
            <Dialog.Trigger asChild><Button variant="outline" className="mobile-filter-button"><SlidersHorizontal size={18} aria-hidden="true" /> Bộ lọc {activeCount > 0 && `(${activeCount})`}</Button></Dialog.Trigger>
            <Dialog.Portal><Dialog.Overlay className="mobile-drawer-overlay" /><Dialog.Content className="filter-sheet" aria-describedby={undefined}><div className="filter-sheet-head"><Dialog.Title>Bộ lọc sản phẩm</Dialog.Title><Dialog.Close asChild><button className="icon-button" aria-label="Đóng bộ lọc"><X size={21} aria-hidden="true" /></button></Dialog.Close></div><FilterPanel filters={filters} setFilters={setFilters} /><Dialog.Close asChild><Button variant="cobalt" className="w-full">Áp dụng {activeCount > 0 && `(${activeCount})`}</Button></Dialog.Close></Dialog.Content></Dialog.Portal>
          </Dialog.Root>
          <label className="sort-field"><span>Sắp xếp</span><select value={sort} onChange={(event) => setSort(event.target.value)}><option value="popular">Phổ biến</option><option value="new">Mới nhất</option><option value="price-low">Giá thấp đến cao</option><option value="price-high">Giá cao đến thấp</option></select></label>
        </div>
        <p className="product-count">{filtered.length} sản phẩm</p>
        {filtered.length > 0 ? <div className="listing-grid">{filtered.map((product) => <ProductCard product={product} key={product.id} />)}</div> : <div className="empty-state"><Search size={42} aria-hidden="true" /><h2>Không tìm thấy sản phẩm</h2><p>Hãy thử từ khóa khác hoặc xóa một vài bộ lọc đang chọn.</p><Button variant="outline" onClick={() => { setFilters(initialFilters); setQuery(""); }}>Xóa bộ lọc</Button></div>}
      </section>
    </div>
  );
}
