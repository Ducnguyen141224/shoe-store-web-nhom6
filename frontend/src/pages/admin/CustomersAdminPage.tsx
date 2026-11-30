import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckCircle2, ChevronDown, ChevronUp, Mail, Search, UserPlus } from "lucide-react";
import { useForm } from "react-hook-form";
import { useState } from "react";
import { z } from "zod";

import { AdminSelect } from "@/components/admin/admin-select";
import { DataTable } from "@/components/admin/data-table";
import { Button } from "@/components/ui/button";
import { useConfirmation } from "@/components/ui/confirmation-provider";
import {
  deleteCustomer, inviteCustomer, listCustomers, sendCustomerPasswordReset,
  setCustomerStatus, updateCustomer,
} from "@/services/customers";
import { ApiError } from "@/services/http";
import { reportApi } from "@/services/report-api";
import type { Customer } from "@/types/customer";
import type { CustomerGroup } from "@/types/auth";

const phonePattern = /^(0|\+84)[0-9]{9}$/;
const inviteSchema = z.object({
  fullName: z.string().trim().min(2, "Vui lòng nhập họ và tên."),
  email: z.email("Email chưa đúng định dạng."),
  phone: z.string().refine((value) => !value || phonePattern.test(value), "Số điện thoại chưa hợp lệ."),
  address: z.string(),
  dateOfBirth: z.string(),
});
type InviteValues = z.infer<typeof inviteSchema>;

const statusOptions = [
  { value: "ALL", label: "Tất cả trạng thái" },
  { value: "ACTIVE", label: "Hoạt động" },
  { value: "LOCKED", label: "Tạm khóa" },
  { value: "INVITED", label: "Chờ nhận lời mời" },
];
const groupOptions = [
  { value: "NEW", label: "Mới" },
  { value: "REGULAR", label: "Thường xuyên" },
  { value: "VIP", label: "VIP" },
];

function statusLabel(status: Customer["status"]) {
  return status === "ACTIVE" ? "Hoạt động" : status === "LOCKED" ? "Tạm khóa" : "Chờ nhận lời mời";
}

function money(value: string) {
  try { return `${new Intl.NumberFormat("vi-VN").format(BigInt(value))}đ`; }
  catch { return `${value}đ`; }
}

function date(value: string | null) {
  if (!value) return "Chưa có";
  const parsed = new Date(value.endsWith("Z") ? value : `${value}Z`);
  return Number.isNaN(parsed.getTime()) ? value : parsed.toLocaleDateString("vi-VN");
}

function CustomerDetails({ customer, changed }: { customer: Customer; changed: () => void }) {
  const confirm = useConfirmation();
  const [name, setName] = useState(customer.fullName);
  const [phone, setPhone] = useState(customer.phone ?? "");
  const [address, setAddress] = useState(customer.address ?? "");
  const [dateOfBirth, setDateOfBirth] = useState(customer.dateOfBirth ?? "");
  const [group, setGroup] = useState<CustomerGroup>(customer.customerGroup);
  const [message, setMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const syncKey = `${customer.version}|${customer.fullName}|${customer.phone ?? ""}|${customer.address ?? ""}|${customer.dateOfBirth ?? ""}|${customer.customerGroup}`;
  const [prevSyncKey, setPrevSyncKey] = useState(syncKey);
  if (prevSyncKey !== syncKey) {
    setPrevSyncKey(syncKey);
    setName(customer.fullName);
    setPhone(customer.phone ?? "");
    setAddress(customer.address ?? "");
    setDateOfBirth(customer.dateOfBirth ?? "");
    setGroup(customer.customerGroup);
  }

  const run = async (action: () => Promise<unknown>, success: string) => {
    setBusy(true); setError(null); setMessage(null);
    try { await action(); changed(); setMessage(success); }
    catch (cause) { setError(cause instanceof ApiError ? cause.message : "Thao tác không thành công."); }
    finally { setBusy(false); }
  };

  return <div className="bg-gray-50 border-t border-gray-200 p-6 grid grid-cols-1 lg:grid-cols-2 gap-6">
    <div className="bg-white p-5 rounded-xl border border-gray-200">
      <h3 className="font-bold text-base mb-4">Hồ sơ khách hàng #{customer.id}</h3>
      <p className="text-sm mb-4">{customer.email} · {statusLabel(customer.status)}</p>
      {error && <p className="field-error" role="alert">{error}</p>}
      {message && <p className="auth-success" role="status">{message}</p>}
      <form className="admin-product-form" onSubmit={(event) => {
        event.preventDefault();
        if (!name.trim() || (phone && !phonePattern.test(phone))) {
          setError("Kiểm tra lại họ tên và số điện thoại."); return;
        }
        void run(() => updateCustomer(customer, {
          fullName: name.trim(), phone, address, dateOfBirth, customerGroup: group,
        }), "Hồ sơ đã được cập nhật.");
      }}>
        <div className="field"><label htmlFor={`customer-name-${customer.id}`}>Họ và tên</label>
          <input id={`customer-name-${customer.id}`} value={name} onChange={(e) => setName(e.target.value)} required />
        </div>
        <div className="field"><label htmlFor={`customer-phone-${customer.id}`}>Số điện thoại</label>
          <input id={`customer-phone-${customer.id}`} type="tel" value={phone} onChange={(e) => setPhone(e.target.value)} />
        </div>
        <div className="field"><label htmlFor={`customer-address-${customer.id}`}>Địa chỉ</label>
          <input id={`customer-address-${customer.id}`} value={address} onChange={(e) => setAddress(e.target.value)} />
        </div>
        <div className="field"><label htmlFor={`customer-dob-${customer.id}`}>Ngày sinh</label>
          <input id={`customer-dob-${customer.id}`} type="date" value={dateOfBirth} onChange={(e) => setDateOfBirth(e.target.value)} />
        </div>
        <div className="field"><label htmlFor={`customer-group-${customer.id}`}>Nhóm khách hàng</label>
          <AdminSelect id={`customer-group-${customer.id}`} value={group}
            onValueChange={(value) => setGroup(value as CustomerGroup)} options={groupOptions} />
        </div>
        <Button type="submit" variant="cobalt" disabled={busy}>Lưu hồ sơ</Button>
      </form>
    </div>
    <div className="bg-white p-5 rounded-xl border border-gray-200">
      <h3 className="font-bold text-base mb-4">Tài khoản và mua sắm</h3>
      <dl className="text-sm space-y-2 mb-5">
        <div><dt className="text-gray-500">Ngày tham gia</dt><dd>{date(customer.createdAt)}</dd></div>
        <div><dt className="text-gray-500">Số đơn hàng</dt><dd>{customer.orderCount} đơn</dd></div>
        <div><dt className="text-gray-500">Tổng chi tiêu đã hoàn thành và thu tiền</dt><dd>{money(customer.totalSpent)}</dd></div>
      </dl>
      <div className="flex flex-wrap gap-2">
        {customer.status !== "INVITED" && <Button type="button" variant="outline" disabled={busy}
          onClick={() => void run(() => setCustomerStatus(customer.id, customer.status === "LOCKED" ? "ACTIVE" : "LOCKED"),
            customer.status === "LOCKED" ? "Đã mở khóa tài khoản." : "Đã khóa tài khoản.")}>
          {customer.status === "LOCKED" ? "Mở khóa" : "Khóa tài khoản"}
        </Button>}
        {customer.status === "ACTIVE" && <Button type="button" variant="outline" disabled={busy}
          onClick={() => void run(() => sendCustomerPasswordReset(customer.id), "Đã xếp email khôi phục vào hàng đợi.")}>
          <Mail size={15} aria-hidden="true" /> Gửi khôi phục
        </Button>}
        <Button type="button" variant="outline" disabled={busy || customer.orderCount > 0}
          onClick={async () => {
            if (await confirm({ title: "Xóa hồ sơ khách hàng?", description: `Bạn muốn xóa hồ sơ của ${customer.fullName}? Chỉ có thể xóa khách hàng chưa có đơn.`, confirmLabel: "Xóa hồ sơ" })) {
              void run(() => deleteCustomer(customer.id), "Đã xóa hồ sơ khách hàng.");
            }
          }}>Xóa hồ sơ</Button>
      </div>
      {customer.orderCount > 0 && <p className="text-xs text-gray-500 mt-3">Khách hàng đã có đơn không thể xóa.</p>}
    </div>
  </div>;
}

export default function CustomersAdminPage() {
  const queryClient = useQueryClient();
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("ALL");
  const [page, setPage] = useState(0);
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [group, setGroup] = useState<CustomerGroup>("NEW");
  const [notice, setNotice] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const form = useForm<InviteValues>({ resolver: zodResolver(inviteSchema),
    defaultValues: { fullName: "", email: "", phone: "", address: "", dateOfBirth: "" } });
  const customers = useQuery({
    queryKey: ["admin", "customers", query, status, page],
    queryFn: () => listCustomers(query, status === "ALL" ? "" : status, page),
    retry: false,
  });
  const rows = customers.data?.items ?? [];
  const refresh = () => { void queryClient.invalidateQueries({ queryKey: ["admin", "customers"] }); };

  const submitInvite = async (values: InviteValues) => {
    setActionError(null); setNotice(null);
    try {
      await inviteCustomer({
        fullName: values.fullName.trim(), email: values.email,
        phone: values.phone || undefined, address: values.address || undefined,
        dateOfBirth: values.dateOfBirth || undefined, customerGroup: group,
      });
      form.reset(); setGroup("NEW"); refresh();
      setNotice("Đã tạo lời mời và xếp email vào hàng đợi.");
    } catch (cause) {
      setActionError(cause instanceof ApiError ? cause.message : "Không tạo được lời mời.");
    }
  };

  const columns = [
    { key: "name", label: "Khách hàng", render: (row: Customer) => <span><strong className="block">{row.fullName}</strong><small>{row.email}</small></span> },
    { key: "phone", label: "Điện thoại", render: (row: Customer) => row.phone || "Chưa có" },
    { key: "joined", label: "Ngày đăng ký", render: (row: Customer) => date(row.createdAt) },
    { key: "orders", label: "Đơn hàng", render: (row: Customer) => `${row.orderCount} đơn` },
    { key: "spent", label: "Tổng chi tiêu", render: (row: Customer) => money(row.totalSpent) },
    { key: "status", label: "Trạng thái", render: (row: Customer) => <span className="status-badge">{statusLabel(row.status)}</span> },
    { key: "actions", label: "Thao tác", render: (row: Customer) => <button type="button"
      aria-expanded={expandedId === row.id} aria-controls={`customer-details-${row.id}`}
      onClick={() => setExpandedId(expandedId === row.id ? null : row.id)}>
      {expandedId === row.id ? <ChevronUp size={15} aria-hidden="true" /> : <ChevronDown size={15} aria-hidden="true" />}
      {expandedId === row.id ? "Đóng" : "Chi tiết"}
    </button> },
  ];

  return <div className="admin-management-page admin-customers-page">
    <header className="admin-page-head"><a href="#them-khach-hang" className="admin-primary-action">
      <UserPlus size={16} aria-hidden="true" /> Thêm khách hàng
    </a><a className="admin-primary-action" href={reportApi.getCustomersCsvUrl(query,status==="ALL"?"":status)}>Xuất CSV theo bộ lọc</a></header>
    {notice && <p className="auth-success" role="status"><CheckCircle2 size={16} aria-hidden="true" /> {notice}</p>}
    {actionError && <p className="field-error" role="alert">{actionError}</p>}
    <section className="admin-section">
      <div className="admin-toolbar admin-customer-filters">
        <label className="admin-filter-search flex-1 min-w-[240px]">
          <Search size={17} aria-hidden="true" /><span className="sr-only">Tìm khách hàng</span>
          <input type="search" value={query} onChange={(event) => { setQuery(event.target.value); setPage(0); }}
            placeholder="Tìm tên, email hoặc số điện thoại..." />
        </label>
        <AdminSelect aria-label="Lọc trạng thái khách hàng" value={status}
          onValueChange={(value) => { setStatus(value); setPage(0); }} options={statusOptions} />
      </div>
      {customers.isPending && <p role="status" className="admin-empty">Đang tải khách hàng...</p>}
      {customers.error && <div className="admin-empty" role="alert">
        <p>{customers.error instanceof ApiError ? customers.error.message : "Không tải được danh sách khách hàng."}</p>
        <button type="button" onClick={() => void customers.refetch()}>Thử lại</button>
      </div>}
      {customers.isSuccess && <>
        <p className="text-sm mb-3">{customers.data.totalElements} khách hàng phù hợp</p>
        <DataTable rows={rows.map((customer) => ({ ...customer,
          _expanded: expandedId === customer.id ? <div id={`customer-details-${customer.id}`}>
            <CustomerDetails key={customer.id} customer={customer} changed={refresh} />
          </div> : null,
        }))} columns={columns} getKey={(row) => row.id} />
        {rows.length === 0 && <div className="admin-empty"><p>Không có khách hàng phù hợp.</p>
          <button type="button" onClick={() => { setQuery(""); setStatus("ALL"); setPage(0); }}>Xóa bộ lọc</button>
        </div>}
        {customers.data.totalPages > 1 && <div className="flex gap-3 items-center justify-end py-4">
          <Button type="button" variant="outline" disabled={page === 0} onClick={() => setPage(page - 1)}>Trước</Button>
          <span>Trang {page + 1} / {customers.data.totalPages}</span>
          <Button type="button" variant="outline" disabled={page + 1 >= customers.data.totalPages}
            onClick={() => setPage(page + 1)}>Sau</Button>
        </div>}
      </>}
    </section>
    <section id="them-khach-hang" className="admin-form-section">
      <div className="panel-head"><div><h2>Mời khách hàng mới</h2>
        <p>Khách sẽ nhận liên kết đặt mật khẩu qua email.</p></div></div>
      <form className="admin-product-form" onSubmit={form.handleSubmit(submitInvite)} noValidate>
        <fieldset><legend>Thông tin cá nhân</legend><div className="admin-form-grid">
          <div className="field"><label htmlFor="invite-name">Họ và tên *</label>
            <input id="invite-name" required {...form.register("fullName")} />
            {form.formState.errors.fullName && <span className="field-error">{form.formState.errors.fullName.message}</span>}
          </div>
          <div className="field"><label htmlFor="invite-email">Email *</label>
            <input id="invite-email" type="email" required {...form.register("email")} />
            {form.formState.errors.email && <span className="field-error">{form.formState.errors.email.message}</span>}
          </div>
          <div className="field"><label htmlFor="invite-phone">Số điện thoại</label>
            <input id="invite-phone" type="tel" {...form.register("phone")} />
            {form.formState.errors.phone && <span className="field-error">{form.formState.errors.phone.message}</span>}
          </div>
          <div className="field"><label htmlFor="invite-dob">Ngày sinh</label>
            <input id="invite-dob" type="date" {...form.register("dateOfBirth")} />
          </div>
          <div className="field admin-span"><label htmlFor="invite-address">Địa chỉ</label>
            <input id="invite-address" {...form.register("address")} />
          </div>
          <div className="field"><label htmlFor="invite-group">Nhóm khách hàng</label>
            <AdminSelect id="invite-group" value={group}
              onValueChange={(value) => setGroup(value as CustomerGroup)} options={groupOptions} />
          </div>
        </div></fieldset>
        <div className="admin-form-actions">
          <Button type="button" variant="outline" onClick={() => form.reset()}>Xóa form</Button>
          <Button type="submit" variant="cobalt" disabled={form.formState.isSubmitting}>
            {form.formState.isSubmitting ? "Đang tạo..." : "Gửi lời mời"}
          </Button>
        </div>
      </form>
    </section>
  </div>;
}
