import { useEffect, useRef, useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { DataTable } from "@/components/admin/data-table";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { useCategories, json, type Category } from "@/services/catalog";
import { apiRequest } from "@/services/http";
type Values = { code: string; name: string; description: string; active: boolean };
export default function CategoriesAdminPage() {
  const confirm = useConfirmation();
  const query = useCategories(true), client = useQueryClient();
  const [editing, setEditing] = useState<Category | null | undefined>(), [search, setSearch] = useState("");
  const formRef = useRef<HTMLFormElement>(null);
  const { register, handleSubmit, reset } = useForm<Values>();
  const refresh = () => { void client.invalidateQueries({ queryKey: ["catalog"] }); };
  const save = useMutation({ mutationFn: (values: Values) => json("/admin/categories" + (editing ? "/" + editing.id : ""), { code: values.code, name: values.name, description: values.description, active: values.active }, editing ? "PUT" : "POST"),
    onSuccess: () => { setEditing(undefined); refresh(); } });
  const action = useMutation({ mutationFn: ({ category, remove }: { category: Category; remove: boolean }) => remove
    ? apiRequest("/admin/categories/" + category.id, { method: "DELETE" })
    : json("/admin/categories/" + category.id + "/status", { active: !category.active }, "PATCH"), onSuccess: refresh, onError: refresh });
  const edit = (category: Category | null) => { save.reset(); setEditing(category); reset(category ? { code: category.code, name: category.name, description: category.description ?? "", active: category.active } : { code: "", name: "", description: "", active: true }); };
  useEffect(() => {
    if (editing === undefined) return;
    const form = formRef.current;
    if (!form) return;
    const header = form.closest(".admin-workspace")?.querySelector<HTMLElement>(".admin-topbar");
    form.style.setProperty("--category-form-offset", `${(header?.offsetHeight ?? 0) + 16}px`);
    form.scrollIntoView({ block: "start", behavior: "instant" });
    const field = form.elements.namedItem("code");
    if (field instanceof HTMLInputElement) field.focus({ preventScroll: true });
  }, [editing]);
  const rows = query.data?.items.filter(c => (c.name + c.code).toLocaleLowerCase("vi").includes(search.toLocaleLowerCase("vi"))) ?? [];
  return <div className="admin-management-page admin-categories-page">
    <header className="admin-page-head"><Button className="admin-primary-action" onClick={() => edit(null)}>Thêm danh mục</Button></header>
    {editing !== undefined && <form ref={formRef} className="admin-form-section admin-form-grid admin-category-form" aria-label={editing ? "Sửa danh mục" : "Thêm danh mục"} onSubmit={handleSubmit(v => save.mutate(v))}>
      <h2 className="admin-span font-bold">{editing ? "Sửa danh mục" : "Thêm danh mục"}</h2>
      {(["code", "name"] as const).map((name, i) => <label className="field" key={name}>{["Mã danh mục", "Tên"][i]}<input required maxLength={name === "code" ? 64 : 160} {...register(name)} /></label>)}
      <label className="field admin-span">Mô tả<textarea maxLength={2000} {...register("description")} /></label>
      <label><input type="checkbox" {...register("active")} /> Hiển thị</label>
      <div className="flex gap-3"><Button type="submit" disabled={save.isPending}>Lưu danh mục</Button><Button type="button" variant="outline" onClick={() => setEditing(undefined)}>Đóng</Button></div>
      {save.error && <p role="alert" className="admin-span">{save.error.message}</p>}
    </form>}
    <section className="admin-section admin-category-panel"><div className="admin-panel-heading"><div><h2>Danh sách danh mục</h2><p>Nhóm sản phẩm hiển thị tại cửa hàng.</p></div><span>{rows.length} kết quả</span></div><div className="admin-toolbar"><label className="field">Tìm danh mục<input type="search" value={search} onChange={e => setSearch(e.target.value)} /></label></div>
    {query.isPending && <p role="status">Đang tải…</p>}{query.error && <p role="alert">{query.error.message}</p>}
    {query.data && !rows.length && <p>Chưa có danh mục phù hợp.</p>}
    <DataTable rows={rows} getKey={c => c.id} columns={[
      { key: "code", label: "Mã", render: c => c.code }, { key: "name", label: "Tên danh mục", render: c => c.name },
      { key: "status", label: "Trạng thái", render: c => c.active ? "Đang hiển thị" : "Đang ẩn" },
      { key: "actions", label: "Thao tác", render: c => <div className="flex flex-wrap gap-2"><Button variant="outline" onClick={() => edit(c)}>Sửa</Button>
        <Button variant="outline" disabled={action.isPending} onClick={() => action.mutate({ category: c, remove: false })}>{c.active ? "Ẩn" : "Hiện"}</Button>
        <Button variant="danger" disabled={action.isPending} onClick={async () => { if (await confirm({ title: "Xóa danh mục?", description: `Bạn muốn xóa danh mục “${c.name}”? Danh mục đang được sử dụng sẽ được hệ thống kiểm tra trước khi xóa.`, confirmLabel: "Xóa danh mục" })) action.mutate({ category: c, remove: true }); }}>Xóa</Button></div> }
    ]} /></section>
    {action.error && <p role="alert">{action.error.message}</p>}
  </div>;
}
