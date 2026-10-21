import { Eye, Search, Clock3, Truck, Download, ChevronUp, PackageCheck, WalletCards } from "lucide-react";
import { useState, useMemo } from "react";
import { DataTable } from "@/components/admin/data-table";
import { AdminSelect } from "@/components/admin/admin-select";
import { formatPrice, orders } from "@/data/products";
import type { DemoOrder } from "@/types/product";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";
import { reportApi } from "@/services/report-api";

const statusClass: Record<string, string> = { 
  "Chờ xác nhận": "status-pending", 
  "Đã xác nhận": "status-confirmed", 
  "Đang giao hàng": "status-shipping", 
  "Hoàn thành": "status-complete", 
  "Đã hủy": "status-cancelled" 
};

export default function AdminOrdersPage() { 
  const [query, setQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState("Tất cả trạng thái");
  const [expandedOrder, setExpandedOrder] = useState<string | null>(null);
  const [orderList, setOrderList] = useState(orders);
  const [dateFilter, setDateFilter] = useState("");
  const [isExporting, setIsExporting] = useState(false);

  const handleExportOrders = async () => {
    setIsExporting(true);
    try {
      await reportApi.downloadOrdersCsv(statusFilter !== "Tất cả trạng thái" ? statusFilter : undefined);
    } catch {
      const csv = [
        "Mã đơn,Khách hàng,Ngày đặt,Số món,Tổng tiền,Trạng thái",
        ...filteredOrders.map(o => [o.code, o.customer, o.date, o.items, o.total, o.status].join(","))
      ].join("\r\n");
      const url = URL.createObjectURL(new Blob(["\uFEFF", csv], { type: "text/csv;charset=utf-8;" }));
      const link = document.createElement("a");
      link.href = url;
      link.download = "soleva-orders-list.csv";
      link.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } finally {
      setIsExporting(false);
    }
  };

  const handlePrintPdf = async (orderCode: string) => {
    try {
      await reportApi.downloadOrderPdf(1);
    } catch {
      alert(`Đang xem đơn mẫu [${orderCode}]. Vui lòng khởi động backend để tạo PDF động.`);
    }
  };

  const overview = [
    { icon: PackageCheck, label: "Tổng đơn", value: orderList.length, note: "Trong danh sách" },
    { icon: Clock3, label: "Chờ xác nhận", value: orderList.filter(order => order.status === "Chờ xác nhận").length, note: "Cần xử lý" },
    { icon: Truck, label: "Đang giao", value: orderList.filter(order => order.status === "Đang giao hàng").length, note: "Trên đường giao" },
    { icon: WalletCards, label: "Giá trị hoạt động", value: formatPrice(orderList.filter(order => order.status !== "Đã hủy").reduce((total, order) => total + order.total, 0)), note: "Không gồm đơn hủy" },
  ];

  const filteredOrders = useMemo(() => {
    return orderList.filter(order => {
      const matchesQuery = order.code.toLowerCase().includes(query.toLowerCase()) || 
                           order.customer.toLowerCase().includes(query.toLowerCase());
      const matchesStatus = statusFilter === "Tất cả trạng thái" || order.status === statusFilter;
      const [day, month, year] = order.date.split("/");
      const matchesDate = !dateFilter || `${year}-${month}-${day}` === dateFilter;
      return matchesQuery && matchesStatus && matchesDate;
    });
  }, [orderList, query, statusFilter, dateFilter]);

  const columns = [
    { key: "code", label: "Mã đơn", render: (row: DemoOrder) => <strong>{row.code}</strong> }, 
    { key: "customer", label: "Khách hàng", render: (row: DemoOrder) => row.customer }, 
    { key: "date", label: "Ngày đặt", render: (row: DemoOrder) => row.date }, 
    { key: "items", label: "Sản phẩm", render: (row: DemoOrder) => `${row.items} món` }, 
    { key: "total", label: "Tổng tiền", render: (row: DemoOrder) => <span className="price">{formatPrice(row.total)}</span> }, 
    { key: "status", label: "Trạng thái", render: (row: DemoOrder) => (
      <AdminSelect
        className={`order-status-select ${statusClass[row.status]}`} 
        value={row.status}
        onValueChange={value => setOrderList(current => current.map(order => order.code === row.code ? { ...order, status: value as DemoOrder["status"] } : order))}
        aria-label={`Cập nhật trạng thái đơn ${row.code}`}
        options={["Chờ xác nhận", "Đã xác nhận", "Đang giao hàng", "Hoàn thành", "Đã hủy"]}
      />
    )}, 
    { key: "actions", label: "Chi tiết", render: (row: DemoOrder) => (
      <div className="row-actions">
        <button 
          aria-label={expandedOrder === row.code ? `Thu gọn đơn ${row.code}` : `Xem chi tiết đơn ${row.code}`}
          onClick={(e) => {
            e.stopPropagation();
            setExpandedOrder(expandedOrder === row.code ? null : row.code);
          }}
          className="flex items-center gap-1 bg-gray-100 hover:bg-gray-200 px-3 py-1.5 rounded text-sm font-bold transition-colors"
        >
          {expandedOrder === row.code ? <ChevronUp size={16} /> : <Eye size={16} />}
          {expandedOrder === row.code ? "Đóng" : "Xem"}
        </button>
      </div>
    )}
  ]; 

  return (
    <div className="admin-management-page admin-orders-page">
      <header className="admin-page-head admin-management-head">
        <button
          type="button"
          className="admin-primary-action"
          onClick={handleExportOrders}
          disabled={isExporting}
          aria-label="Xuất danh sách đơn hàng sang CSV"
          title="Xuất CSV danh sách đơn hàng (Đã lọc)"
        >
          <Download size={17} aria-hidden="true" />
          {isExporting ? "Đang xuất..." : "Xuất danh sách"}
        </button>
      </header>

      <dl className="admin-summary-rail" aria-label="Tổng quan đơn hàng">
        {overview.map(({ icon: Icon, label, value, note }) => (
          <div className="admin-summary-item" key={label}>
            <dt><Icon size={16} aria-hidden="true" />{label}</dt>
            <dd>{value}</dd>
            <small>{note}</small>
          </div>
        ))}
      </dl>

      <section className="admin-section admin-data-panel" aria-labelledby="order-list-title">
        <div className="admin-panel-heading">
          <div><h2 id="order-list-title">Danh sách đơn hàng</h2><p>Ưu tiên các đơn đang chờ xác nhận và đang trong quá trình giao.</p></div>
          <span>{filteredOrders.length} đơn hàng</span>
        </div>
        <div className="admin-toolbar admin-filter-grid admin-order-filters">
          <label className="admin-control admin-control-search">
            <span>Tìm kiếm</span>
            <span className="admin-control-input">
              <Search size={17} aria-hidden="true" />
              <input type="search" aria-label="Tìm đơn hàng" placeholder="Mã đơn hoặc tên khách hàng" value={query} onChange={event => setQuery(event.target.value)} />
            </span>
          </label>
          <div className="admin-control">
            <span>Trạng thái</span>
          <AdminSelect
            aria-label="Lọc trạng thái đơn hàng"
            value={statusFilter}
            onValueChange={setStatusFilter}
            options={["Tất cả trạng thái", "Chờ xác nhận", "Đã xác nhận", "Đang giao hàng", "Hoàn thành", "Đã hủy"]}
          />
          </div>
          <label className="admin-control">
            <span>Ngày đặt</span>
            <input type="date" aria-label="Lọc theo ngày" value={dateFilter} onChange={event => setDateFilter(event.target.value)} />
          </label>
        </div>
        
        {filteredOrders.length > 0 ? (
          <div className="orders-table-wrapper">
            <DataTable 
              rows={filteredOrders.map(order => ({
                ...order,
                _expanded: expandedOrder === order.code ? (
                  <div className="bg-gray-50 border-t border-gray-100 p-6 grid grid-cols-1 lg:grid-cols-3 gap-6 m-0 shadow-inner">
                    {/* Sản phẩm */}
                    <div className="lg:col-span-2">
                      <h4 className="text-xs font-bold text-gray-500 uppercase tracking-wider mb-4">Chi tiết sản phẩm</h4>
                      <div className="grid gap-3">
                        {Array.from({ length: order.items }).map((_, i) => (
                          <div key={i} className="flex gap-4 items-center bg-white p-3 rounded-lg border border-gray-100">
                            <div className="w-16 h-16 rounded-md overflow-hidden bg-gray-100 shrink-0">
                              <ProductMedia index={(i % 3) as 0 | 1 | 2 | 3} alt="Sản phẩm" className="w-full h-full" />
                            </div>
                            <div className="flex-1 min-w-0">
                              <h5 className="font-bold text-sm truncate">Giày Thể Thao SOLEVA Classic</h5>
                              <p className="text-xs text-gray-500 mt-1">Trắng / 42</p>
                            </div>
                            <div className="text-right">
                              <span className="text-xs text-gray-500 block mb-1">Số lượng: 1</span>
                              <strong className="text-sm">{formatPrice(order.total / order.items)}</strong>
                            </div>
                          </div>
                        ))}
                      </div>
                      
                      <div className="mt-4 flex justify-end">
                        <div className="w-64 space-y-2">
                          <div className="flex justify-between text-sm"><span className="text-gray-500">Tạm tính:</span> <span>{formatPrice(order.total - 30000)}</span></div>
                          <div className="flex justify-between text-sm"><span className="text-gray-500">Phí vận chuyển:</span> <span>30.000đ</span></div>
                          <div className="flex justify-between text-sm"><span className="text-gray-500">Giảm giá:</span> <span>0đ</span></div>
                          <div className="flex justify-between text-base font-bold pt-2 border-t border-gray-200">
                            <span>Tổng cộng:</span> 
                            <span className="text-[var(--danger)]">{formatPrice(order.total)}</span>
                          </div>
                        </div>
                      </div>
                    </div>
                    
                    {/* Thông tin khách hàng & Giao hàng */}
                    <div className="flex flex-col gap-6">
                      <div className="bg-white p-4 rounded-lg border border-gray-100">
                        <h4 className="text-xs font-bold text-gray-500 uppercase tracking-wider mb-3">Thông tin khách hàng</h4>
                        <div className="flex items-center gap-3 mb-3">
                          <div className="w-10 h-10 rounded-full bg-blue-100 text-blue-700 flex items-center justify-center font-bold">
                            {order.customer.charAt(0)}
                          </div>
                          <div>
                            <p className="font-bold text-sm">{order.customer}</p>
                            <p className="text-xs text-gray-500">Thành viên từ 2026</p>
                          </div>
                        </div>
                        <div className="space-y-1.5 text-sm">
                          <p className="flex justify-between"><span className="text-gray-500">Điện thoại:</span> <strong>0912 345 678</strong></p>
                          <p className="flex justify-between"><span className="text-gray-500">Email:</span> <strong>khachhang@example.com</strong></p>
                        </div>
                      </div>
                      
                      <div className="bg-white p-4 rounded-lg border border-gray-100">
                        <h4 className="text-xs font-bold text-gray-500 uppercase tracking-wider mb-3">Giao hàng & Thanh toán</h4>
                        <div className="space-y-3 text-sm">
                          <div>
                            <span className="text-gray-500 block mb-1 text-xs">Địa chỉ giao hàng:</span>
                            <p className="font-medium line-clamp-2">12 Nguyễn Văn Bảo, Phường 4, Gò Vấp, TP. Hồ Chí Minh</p>
                          </div>
                          <div>
                            <span className="text-gray-500 block mb-1 text-xs">Phương thức thanh toán:</span>
                            <p className="font-medium flex items-center gap-2">
                              <span className="px-2 py-0.5 rounded text-[10px] bg-green-100 text-green-800 uppercase font-bold">COD</span>
                              Thanh toán khi nhận hàng
                            </p>
                          </div>
                        </div>
                      </div>
                      
                      <Button
                        variant="cobalt"
                        className="w-full"
                        onClick={() => handlePrintPdf(order.code)}
                        aria-label={`In hóa đơn PDF cho đơn ${order.code}`}
                      >
                        In hóa đơn (PDF)
                      </Button>
                    </div>
                  </div>
                ) : null
              }))} 
              columns={columns} 
              getKey={(row) => row.code} 
            />
          </div>
        ) : (
          <div className="admin-empty">
            <p>Không tìm thấy đơn hàng nào phù hợp với tìm kiếm của bạn.</p>
            <Button variant="outline" onClick={() => { setQuery(""); setStatusFilter("Tất cả trạng thái"); setDateFilter(""); }}>Xóa bộ lọc</Button>
          </div>
        )}
      </section>
    </div>
  ); 
}
