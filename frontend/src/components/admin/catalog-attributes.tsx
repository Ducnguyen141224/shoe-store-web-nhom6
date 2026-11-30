import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useForm } from "react-hook-form";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import { apiRequest } from "@/services/http";
import { useAttributes, json, type Color, type ShoeSize } from "@/services/catalog";
type Values = { code: string; name: string; hexValue: string; label: string; system: string; sortOrder: number; active: boolean };
export function CatalogAttributes() {
  const confirm = useConfirmation();
  const query = useAttributes(true), client = useQueryClient();
  const [kind, setKind] = useState<"colors" | "sizes">("colors"), [editing, setEditing] = useState<Color | ShoeSize | null>();
  const { register, handleSubmit, reset } = useForm<Values>();
  const edit = (type: "colors" | "sizes", row: Color | ShoeSize | null) => { setKind(type); setEditing(row); reset({ code: "", name: "", hexValue: "#000000", label: "", system: "EU", sortOrder: 0, active: true, ...row }); };
  const refresh = () => { void client.invalidateQueries({ queryKey: ["catalog"] }); };
  const mutation = useMutation({ mutationFn: (v: Values) => json("/admin/" + kind + (editing ? "/" + editing.id : ""), kind === "colors"
    ? { code: v.code, name: v.name, hexValue: v.hexValue, active: v.active, version: editing?.version }
    : { code: v.code, label: v.label, system: v.system, sortOrder: Number(v.sortOrder), active: v.active, version: editing?.version }, editing ? "PUT" : "POST"), onSuccess: () => { setEditing(undefined); refresh(); } });
  const remove = useMutation({ mutationFn: ({ type, row }: { type: string; row: Color | ShoeSize }) => apiRequest("/admin/" + type + "/" + row.id + "?version=" + row.version, { method: "DELETE" }), onSuccess: refresh, onError: refresh });
  return <details className="admin-section catalog-attributes"><summary className="font-bold">Quản lý màu sắc và kích cỡ</summary>
    <div className="grid gap-5 mt-4 md:grid-cols-2">{(["colors", "sizes"] as const).map(type => <section key={type}><h2 className="font-bold">{type === "colors" ? "Màu sắc" : "Kích cỡ"}</h2><Button variant="outline" onClick={() => edit(type, null)}>Thêm mới</Button>
      {query.data?.[type].map(row => <div className="flex flex-wrap justify-between gap-2 border-b py-2" key={row.id}><span>{"name" in row ? row.name : row.system + " " + row.label} · {row.active ? "Hoạt động" : "Ẩn"}</span>
        <div className="flex gap-2"><Button variant="outline" onClick={() => edit(type, row)}>Sửa</Button><Button variant="danger" disabled={remove.isPending} onClick={async () => { if (await confirm({ title: type === "colors" ? "Xóa màu sắc?" : "Xóa kích cỡ?", description: `Bạn muốn xóa ${"name" in row ? row.name : row.system + " " + row.label}? Thuộc tính đang được sử dụng sẽ được hệ thống kiểm tra trước khi xóa.`, confirmLabel: "Xóa thuộc tính" })) remove.mutate({ type, row }); }}>Xóa</Button></div></div>)}
    </section>)}</div>
    {editing !== undefined && <form className="grid gap-3 my-5" onSubmit={handleSubmit(v => mutation.mutate(v))}>
      <h3 className="font-bold">{editing ? "Sửa" : "Thêm"} {kind === "colors" ? "màu" : "size"}</h3>
      <label className="field">Mã<input required maxLength={32} {...register("code")} /></label>
      {kind === "colors" ? <><label className="field">Tên màu<input required maxLength={80} {...register("name")} /></label><label className="field">Mã màu<input type="color" {...register("hexValue")} /></label></> : <>
        <label className="field">Nhãn size<input required maxLength={32} {...register("label")} /></label><label className="field">Hệ size<input required maxLength={16} {...register("system")} /></label><label className="field">Thứ tự<input type="number" min={0} step={1} {...register("sortOrder")} /></label></>}
      <label><input type="checkbox" {...register("active")} /> Hoạt động</label>
      <div className="flex gap-3"><Button type="submit" disabled={mutation.isPending}>Lưu</Button><Button variant="outline" type="button" onClick={() => setEditing(undefined)}>Đóng</Button></div>
    </form>}
    {(query.error || mutation.error || remove.error) && <p role="alert">{(query.error || mutation.error || remove.error)?.message}</p>}
  </details>;
}
