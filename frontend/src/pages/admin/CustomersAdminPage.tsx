import { 
  Eye, 
  Search, 
  UserPlus, 
  Mail, 
  Shield, 
  ChevronUp, 
  MapPin, 
  ShoppingBag, 
  Lock, 
  Unlock, 
  Trash2, 
  CheckCircle2, 
  Download,
  Phone,
  Calendar
} from "lucide-react";
import { useMemo, useState } from "react";
import { DataTable } from "@/components/admin/data-table";
import { Button } from "@/components/ui/button";

type Customer = { 
  id: number; 
  name: string; 
  email: string; 
  phone: string; 
  joined: string; 
  orders: number; 
  status: "Hoạt động" | "Mới" | "VIP" | "Tạm khóa"; 
  totalSpent: string;
  address?: string;
  dob?: string;
};

const initialCustomers: Customer[] = [
  { id: 1, name: "Nguyễn Minh Anh", email: "minhanh@example.com", phone: "0912 345 678", joined: "12/05/2026", orders: 8, status: "Hoạt động", totalSpent: "14.500.000đ", address: "12 Nguyễn Văn Bảo, P.4, Gò Vấp, TP.HCM", dob: "1998-05-14" },
  { id: 2, name: "Trần Quốc Bảo", email: "quocbao@example.com", phone: "0938 221 406", joined: "20/06/2026", orders: 4, status: "Hoạt động", totalSpent: "6.200.000đ", address: "45 Lê Lợi, Q.1, TP.HCM", dob: "1995-11-20" },
  { id: 3, name: "Lê Hoàng Yến", email: "hoangyen@example.com", phone: "0903 714 882", joined: "04/07/2026", orders: 6, status: "Hoạt động", totalSpent: "9.850.000đ", address: "88 Trần Hưng Đạo, Q.5, TP.HCM", dob: "2000-01-08" },
  { id: 4, name: "Phạm Gia Huy", email: "giahuy@example.com", phone: "0987 443 125", joined: "18/08/2026", orders: 1, status: "Mới", totalSpent: "1.250.000đ", address: "102 Điện Biên Phủ, Bình Thạnh, TP.HCM", dob: "2001-09-12" },
  { id: 5, name: "Đặng Thu Thảo", email: "thuthao99@example.com", phone: "0965 112 334", joined: "02/09/2026", orders: 0, status: "Mới", totalSpent: "0đ", address: "15 Quang Trung, Gò Vấp, TP.HCM", dob: "1999-03-25" },
  { id: 6, name: "Vũ Hải Đăng", email: "haidang.vu@example.com", phone: "0944 556 778", joined: "15/09/2026", orders: 12, status: "VIP", totalSpent: "32.400.000đ", address: "300 Nguyễn Thị Minh Khai, Q.3, TP.HCM", dob: "1992-07-04" }
];

export default function CustomersPage() {
  const [customers, setCustomers] = useState<Customer[]>(initialCustomers);
  const [query, setQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState("Tất cả trạng thái");
  const [expandedCustomer, setExpandedCustomer] = useState<number | null>(null);

  // Form State
  const [formName, setFormName] = useState("");
  const [formPhone, setFormPhone] = useState("");
  const [formEmail, setFormEmail] = useState("");
  const [formDob, setFormDob] = useState("");
  const [formAddress, setFormAddress] = useState("");
  const [formGroup, setFormGroup] = useState<"Mới" | "Hoạt động" | "VIP">("Mới");
  const [toastMessage, setToastMessage] = useState<string | null>(null);

  const showToast = (msg: string) => {
    setToastMessage(msg);
    setTimeout(() => setToastMessage(null), 3000);
  };

  const handleAddCustomer = (e: React.FormEvent) => {
    e.preventDefault();
    if (!formName || !formEmail) {
      showToast("Vui lòng điền họ tên và email!");
      return;
    }

    const newCustomer: Customer = {
      id: Date.now(),
      name: formName,
      email: formEmail,
      phone: formPhone || "Chưa cập nhật",
      joined: new Date().toLocaleDateString("vi-VN"),
      orders: 0,
      status: formGroup,
      totalSpent: "0đ",
      address: formAddress || "Chưa cập nhật",
      dob: formDob || undefined,
    };

    setCustomers([newCustomer, ...customers]);
    setFormName("");
    setFormPhone("");
    setFormEmail("");
    setFormDob("");
    setFormAddress("");
    showToast(`Đã thêm thành công khách hàng ${newCustomer.name}!`);
  };

  const toggleStatus = (id: number) => {
    setCustomers(customers.map(c => {
      if (c.id === id) {
        const nextStatus: Customer["status"] = c.status === "Tạm khóa" ? "Hoạt động" : "Tạm khóa";
        showToast(`Đã ${nextStatus === "Tạm khóa" ? "khóa" : "mở khóa"} tài khoản ${c.name}`);
        return { ...c, status: nextStatus };
      }
      return c;
    }));
  };

  const deleteCustomer = (id: number, name: string) => {
    if (confirm(`Bạn có chắc chắn muốn xóa hồ sơ khách hàng ${name}?`)) {
      setCustomers(customers.filter(c => c.id !== id));
      showToast(`Đã xóa khách hàng ${name}`);
      if (expandedCustomer === id) setExpandedCustomer(null);
    }
  };

  const rows = useMemo(() => {
    return customers.filter((customer) => {
      const matchesQuery = customer.name.toLocaleLowerCase("vi").includes(query.toLocaleLowerCase("vi")) || 
                           customer.email.toLocaleLowerCase().includes(query.toLocaleLowerCase()) ||
                           customer.phone.includes(query);
      const matchesStatus = statusFilter === "Tất cả trạng thái" || customer.status === statusFilter;
      return matchesQuery && matchesStatus;
    });
  }, [customers, query, statusFilter]);

  const columns = [
    { 
      key: "customer", 
      label: "Khách hàng", 
      render: (row: Customer) => (
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-full bg-slate-200 text-slate-700 flex items-center justify-center font-bold text-sm shrink-0">
            {row.name.charAt(0)}
          </div>
          <div>
            <strong className="block font-bold text-sm text-[var(--carbon)]">{row.name}</strong>
            <small className="block text-xs text-gray-500">{row.email}</small>
          </div>
        </div>
      ) 
    },
    { key: "phone", label: "Điện thoại", render: (row: Customer) => <span className="font-medium text-xs text-gray-700">{row.phone}</span> },
    { key: "joined", label: "Ngày đăng ký", render: (row: Customer) => <span className="text-xs text-gray-600">{row.joined}</span> },
    { key: "orders", label: "Đơn hàng", render: (row: Customer) => <span className="font-bold text-xs">{row.orders} đơn</span> },
    { key: "spent", label: "Tổng chi tiêu", render: (row: Customer) => <span className="price font-bold text-sm">{row.totalSpent}</span> },
    { key: "status", label: "Trạng thái", render: (row: Customer) => {
        let badgeClass = "status-confirmed"; // Mới
        if (row.status === "Hoạt động") badgeClass = "status-shipping";
        if (row.status === "VIP") badgeClass = "status-complete";
        if (row.status === "Tạm khóa") badgeClass = "status-cancelled";
        return <span className={`status-badge ${badgeClass}`}>{row.status}</span>;
      } 
    },
    { key: "actions", label: "Thao tác", render: (row: Customer) => (
        <div className="row-actions">
          <button 
            aria-label={`Xem chi tiết ${row.name}`}
            onClick={(e) => {
              e.stopPropagation();
              setExpandedCustomer(expandedCustomer === row.id ? null : row.id);
            }}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-md text-xs font-bold whitespace-nowrap border border-slate-200 bg-white text-slate-700 hover:bg-slate-50 hover:border-slate-300 shadow-sm transition-all"
          >
            {expandedCustomer === row.id ? <ChevronUp size={14} /> : <Eye size={14} />}
            <span>{expandedCustomer === row.id ? "Đóng" : "Chi tiết"}</span>
          </button>
        </div>
      )
    }
  ];

  return (
    <>
      {toastMessage && (
        <div className="fixed bottom-5 right-5 z-50 bg-slate-900 text-white px-4 py-3 rounded-lg shadow-xl flex items-center gap-2 text-sm animate-in fade-in slide-in-from-bottom-5">
          <CheckCircle2 size={16} className="text-emerald-400" />
          {toastMessage}
        </div>
      )}

      <header className="admin-page-head flex-col gap-4 sm:flex-row">
        <div>
          <h1>Quản lý khách hàng</h1>
          <p>Hồ sơ người dùng, phân nhóm và lịch sử tương tác dịch vụ.</p>
        </div>
        <div className="flex max-w-full flex-wrap gap-2">
          <Button variant="outline" onClick={() => showToast("Đã xuất danh sách khách hàng thành công!")} className="gap-2 text-xs font-bold h-10">
            <Download size={15} /> Xuất CSV
          </Button>
          <a href="#them-khach-hang" className="admin-primary-action inline-flex items-center gap-2">
            <UserPlus size={16} aria-hidden="true" />
            Thêm khách hàng
          </a>
        </div>
      </header>

      <div className="metric-grid">
        <div className="metric-item">
          <div><UserPlus size={14} /> Tổng khách hàng</div>
          <strong>{customers.length}</strong>
          <small data-positive="true">↑ 12% so với tháng trước</small>
        </div>
        <div className="metric-item">
          <div><Shield size={14} /> Khách hàng VIP</div>
          <strong>{customers.filter(c => c.status === "VIP").length}</strong>
          <small data-positive="true">Thành viên ưu tiên</small>
        </div>
        <div className="metric-item">
          <div><Mail size={14} /> Tỷ lệ mở Email</div>
          <strong>42.5%</strong>
          <small>Trung bình toàn hệ thống</small>
        </div>
        <div className="metric-item">
          <div><CheckCircle2 size={14} /> Đang hoạt động</div>
          <strong>{customers.filter(c => c.status === "Hoạt động" || c.status === "VIP").length}</strong>
          <small data-positive="true">Tài khoản hợp lệ</small>
        </div>
      </div>

      <section className="admin-section">
        <div className="admin-toolbar flex flex-wrap gap-3">
          <label className="admin-filter-search flex-1 min-w-[240px]">
            <Search size={17} aria-hidden="true" />
            <span className="sr-only">Tìm khách hàng</span>
            <input 
              type="search" 
              value={query} 
              onChange={(e) => setQuery(e.target.value)} 
              placeholder="Tìm tên, email hoặc số điện thoại..." 
            />
          </label>
          <select 
            aria-label="Lọc trạng thái khách hàng"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="h-10 border border-gray-200 rounded px-3 text-sm"
          >
            <option>Tất cả trạng thái</option>
            <option>Mới</option>
            <option>Hoạt động</option>
            <option>VIP</option>
            <option>Tạm khóa</option>
          </select>
        </div>

        <DataTable 
          rows={rows.map(customer => ({
            ...customer,
            _expanded: expandedCustomer === customer.id ? (
              <div className="bg-gray-50 border-t border-gray-200 p-6 m-0 shadow-inner grid grid-cols-1 md:grid-cols-2 gap-6">
                {/* Thông tin chi tiết */}
                <div className="bg-white p-5 rounded-xl border border-gray-200 shadow-sm flex flex-col justify-between">
                  <div>
                    <div className="flex items-center gap-3 pb-4 border-b border-gray-100 mb-4">
                      <div className="w-12 h-12 rounded-full bg-blue-600 text-white font-black text-lg flex items-center justify-center">
                        {customer.name.charAt(0)}
                      </div>
                      <div>
                        <h3 className="font-bold text-base text-[var(--carbon)]">{customer.name}</h3>
                        <span className="text-xs text-gray-500">ID tài khoản: #{customer.id}</span>
                      </div>
                    </div>

                    <div className="space-y-3 text-xs text-gray-600">
                      <div className="flex items-center gap-2">
                        <Mail size={14} className="text-gray-400" />
                        <span className="font-medium">{customer.email}</span>
                      </div>
                      <div className="flex items-center gap-2">
                        <Phone size={14} className="text-gray-400" />
                        <span className="font-medium">{customer.phone}</span>
                      </div>
                      <div className="flex items-start gap-2">
                        <MapPin size={14} className="text-gray-400 shrink-0 mt-0.5" />
                        <span className="font-medium">{customer.address || "Chưa có địa chỉ"}</span>
                      </div>
                      {customer.dob && (
                        <div className="flex items-center gap-2">
                          <Calendar size={14} className="text-gray-400" />
                          <span className="font-medium">Ngày sinh: {customer.dob}</span>
                        </div>
                      )}
                    </div>
                  </div>

                  <div className="pt-4 border-t border-gray-100 mt-4 flex gap-2">
                    <Button 
                      variant="outline" 
                      size="sm" 
                      onClick={() => toggleStatus(customer.id)}
                      className={`flex-1 gap-1 text-xs ${customer.status === "Tạm khóa" ? "text-emerald-700 hover:bg-emerald-50" : "text-amber-700 hover:bg-amber-50"}`}
                    >
                      {customer.status === "Tạm khóa" ? <Unlock size={14} /> : <Lock size={14} />}
                      {customer.status === "Tạm khóa" ? "Mở khóa tài khoản" : "Khóa tài khoản"}
                    </Button>
                    <Button 
                      variant="outline" 
                      size="sm" 
                      onClick={() => deleteCustomer(customer.id, customer.name)}
                      className="text-red-600 hover:bg-red-50 hover:text-red-700 text-xs gap-1"
                    >
                      <Trash2 size={14} /> Xóa hồ sơ
                    </Button>
                  </div>
                </div>

                {/* Thống kê đơn hàng mua sắm */}
                <div className="bg-white p-5 rounded-xl border border-gray-200 shadow-sm flex flex-col justify-between">
                  <div>
                    <h4 className="text-xs font-bold text-gray-500 uppercase tracking-wider mb-4 flex items-center gap-2">
                      <ShoppingBag size={14} /> Hoạt động mua sắm & Hệ thống
                    </h4>
                    
                    <div className="grid grid-cols-2 gap-3 mb-4">
                      <div className="bg-slate-50 p-3 rounded-lg border border-slate-100">
                        <span className="text-[10px] text-gray-500 font-bold block uppercase">Tổng đơn hàng</span>
                        <strong className="text-lg font-black text-[var(--carbon)]">{customer.orders} đơn</strong>
                      </div>
                      <div className="bg-slate-50 p-3 rounded-lg border border-slate-100">
                        <span className="text-[10px] text-gray-500 font-bold block uppercase">Tổng chi tiêu</span>
                        <strong className="text-lg font-black text-blue-600">{customer.totalSpent}</strong>
                      </div>
                    </div>

                    <div className="text-xs space-y-2">
                      <p className="flex justify-between py-1 border-b border-gray-100">
                        <span className="text-gray-500">Phân hạng tài khoản:</span>
                        <strong className="font-bold">{customer.status}</strong>
                      </p>
                      <p className="flex justify-between py-1 border-b border-gray-100">
                        <span className="text-gray-500">Ngày tham gia hệ thống:</span>
                        <span className="font-medium">{customer.joined}</span>
                      </p>
                      <p className="flex justify-between py-1">
                        <span className="text-gray-500">Đơn hàng gần nhất:</span>
                        <span className="font-medium">{customer.orders > 0 ? "31/08/2026" : "Chưa mua hàng"}</span>
                      </p>
                    </div>
                  </div>

                  <Button 
                    variant="outline" 
                    size="sm" 
                    onClick={() => showToast(`Đã gửi email hỗ trợ khôi phục tới ${customer.email}`)}
                    className="w-full mt-4 text-xs font-bold"
                  >
                    Gửi email hỗ trợ khách hàng
                  </Button>
                </div>
              </div>
            ) : null
          }))} 
          columns={columns} 
          getKey={(row) => row.id} 
        />

        {rows.length === 0 && (
          <div className="admin-empty">
            <p>Không tìm thấy khách hàng nào phù hợp với tìm kiếm của bạn.</p>
            <button onClick={() => { setQuery(""); setStatusFilter("Tất cả trạng thái"); }}>Xóa bộ lọc</button>
          </div>
        )}
      </section>

      {/* Form Thêm Khách Hàng */}
      <section id="them-khach-hang" className="admin-form-section">
        <div className="panel-head">
          <div>
            <h2>Thêm khách hàng mới</h2>
            <p>Tạo thủ công hồ sơ khách hàng vào hệ thống quản lý.</p>
          </div>
        </div>
        <form className="admin-product-form" onSubmit={handleAddCustomer}>
          <fieldset>
            <legend>Thông tin cá nhân</legend>
            <div className="admin-form-grid">
              <div className="field">
                <label htmlFor="customer-name">Họ và tên *</label>
                <input 
                  id="customer-name" 
                  required 
                  value={formName}
                  onChange={(e) => setFormName(e.target.value)}
                  placeholder="Ví dụ: Nguyễn Văn A" 
                />
              </div>
              <div className="field">
                <label htmlFor="customer-phone">Số điện thoại</label>
                <input 
                  id="customer-phone" 
                  type="tel" 
                  value={formPhone}
                  onChange={(e) => setFormPhone(e.target.value)}
                  placeholder="09xx xxx xxx" 
                />
              </div>
              <div className="field">
                <label htmlFor="customer-email">Email *</label>
                <input 
                  id="customer-email" 
                  type="email" 
                  required 
                  value={formEmail}
                  onChange={(e) => setFormEmail(e.target.value)}
                  placeholder="email@example.com" 
                />
              </div>
              <div className="field">
                <label htmlFor="customer-dob">Ngày sinh</label>
                <input 
                  id="customer-dob" 
                  type="date" 
                  value={formDob}
                  onChange={(e) => setFormDob(e.target.value)}
                />
              </div>
            </div>
          </fieldset>
          
          <fieldset>
            <legend>Địa chỉ mặc định</legend>
            <div className="admin-form-grid">
              <div className="field admin-span">
                <label htmlFor="customer-address">Số nhà, tên đường</label>
                <input 
                  id="customer-address" 
                  value={formAddress}
                  onChange={(e) => setFormAddress(e.target.value)}
                  placeholder="Ví dụ: 12 Nguyễn Văn Bảo, Phường 4, Gò Vấp" 
                />
              </div>
              <div className="field">
                <label htmlFor="customer-city">Tỉnh / Thành phố</label>
                <select id="customer-city" defaultValue="sg">
                  <option value="sg">TP. Hồ Chí Minh</option>
                  <option value="hn">Hà Nội</option>
                  <option value="dn">Đà Nẵng</option>
                </select>
              </div>
              <div className="field">
                <label htmlFor="customer-district">Quận / Huyện</label>
                <select id="customer-district" defaultValue="gv">
                  <option value="gv">Gò Vấp</option>
                  <option value="1">Quận 1</option>
                  <option value="3">Quận 3</option>
                </select>
              </div>
            </div>
          </fieldset>

          <fieldset>
            <legend>Cài đặt tài khoản</legend>
            <div className="admin-form-grid">
              <div className="field">
                <label htmlFor="customer-group">Nhóm / Phân hạng</label>
                <select 
                  id="customer-group"
                  value={formGroup}
                  onChange={(e) => setFormGroup(e.target.value as "Mới" | "Hoạt động" | "VIP")}
                >
                  <option value="Mới">Mới</option>
                  <option value="Hoạt động">Hoạt động</option>
                  <option value="VIP">VIP</option>
                </select>
              </div>
              <div className="field">
                <label className="remember-row mt-6 flex items-center gap-2 text-sm font-medium">
                  <input type="checkbox" defaultChecked /> Đăng ký nhận tin khuyến mãi (Newsletter)
                </label>
              </div>
            </div>
          </fieldset>

          <div className="admin-form-actions">
            <Button 
              variant="outline" 
              type="button"
              onClick={() => {
                setFormName("");
                setFormPhone("");
                setFormEmail("");
                setFormDob("");
                setFormAddress("");
              }}
            >
              Hủy / Xóa form
            </Button>
            <Button type="submit" variant="cobalt">Lưu khách hàng mới</Button>
          </div>
        </form>
      </section>
    </>
  );
}
