import { Eye, Search, Package, CheckCircle, Clock, Truck, FileText, ChevronDown, ChevronUp } from "lucide-react";
import { useState, useMemo } from "react";
import { DataTable } from "@/components/admin/data-table";
import { formatPrice, orders } from "@/data/products";
import type { DemoOrder } from "@/types/product";
import { ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";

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

  const filteredOrders = useMemo(() => {
    return orders.filter(order => {
      const matchesQuery = order.code.toLowerCase().includes(query.toLowerCase()) || 
                           order.customer.toLowerCase().includes(query.toLowerCase());
      const matchesStatus = statusFilter === "Tất cả trạng thái" || order.status === statusFilter;
      return matchesQuery && matchesStatus;
    });
  }, [query, statusFilter]);

  const columns = [
    { key: "code", label: "Mã đơn", render: (row: DemoOrder) => <strong>{row.code}</strong> }, 
    { key: "customer", label: "Khách hàng", render: (row: DemoOrder) => row.customer }, 
    { key: "date", label: "Ngày đặt", render: (row: DemoOrder) => row.date }, 
    { key: "items", label: "Sản phẩm", render: (row: DemoOrder) => `${row.items} món` }, 
    { key: "total", label: "Tổng tiền", render: (row: DemoOrder) => <span className="price">{formatPrice(row.total)}</span> }, 
    { key: "status", label: "Trạng thái", render: (row: DemoOrder) => (
      <select 
        className={`order-status-select ${statusClass[row.status]}`} 
        defaultValue={row.status} 
        aria-label={`Cập nhật trạng thái đơn ${row.code}`}
        onClick={(e) => e.stopPropagation()}
      >
        <option>Chờ xác nhận</option>
        <option>Đã xác nhận</option>
        <option>Đang giao hàng</option>
        <option>Hoàn thành</option>
        <option>Đã hủy</option>
      </select>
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
    <>
      <header className="admin-page-head">
        <div>
          <h1>Quản lý đơn hàng</h1>
          <p>Theo dõi, lọc, và cập nhật trạng thái giao hàng.</p>
        </div>
        <Button variant="outline" className="gap-2 font-bold">
          <FileText size={16} /> Xuất danh sách
        </Button>
      </header>

      <div className="metric-grid">
        <div className="metric-item">
          <div><Clock size={14} /> Chờ xác nhận</div>
          <strong className="text-orange-600">12</strong>
          <small>Cần xử lý ngay hôm nay</small>
        </div>
        <div className="metric-item">
          <div><Truck size={14} /> Đang giao hàng</div>
          <strong>48</strong>
          <small>Đang luân chuyển</small>
        </div>
        <div className="metric-item">
          <div><CheckCircle size={14} /> Hoàn thành (Tháng này)</div>
          <strong>345</strong>
          <small data-positive="true">↑ 24% so với tháng trước</small>
        </div>
        <div className="metric-item">
          <div><Package size={14} /> Tỷ lệ hoàn/hủy</div>
          <strong>2.4%</strong>
          <small data-positive="true">Rất thấp</small>
        </div>
      </div>

      <section className="admin-section">
        <div className="admin-toolbar flex flex-wrap gap-3">
          <label className="admin-filter-search flex-1 min-w-[200px]">
            <Search size={17} aria-hidden="true" />
            <span className="sr-only">Tìm đơn hàng</span>
            <input 
              type="search" 
              placeholder="Tìm mã đơn hoặc tên khách hàng..." 
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </label>
          <select 
            aria-label="Lọc trạng thái đơn hàng"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
          >
            <option>Tất cả trạng thái</option>
            <option>Chờ xác nhận</option>
            <option>Đã xác nhận</option>
            <option>Đang giao hàng</option>
            <option>Hoàn thành</option>
            <option>Đã hủy</option>
          </select>
          <input type="date" aria-label="Lọc theo ngày" className="border border-gray-200 rounded px-3 text-sm h-10" />
        </div>
        
        {filteredOrders.length > 0 ? (
          <div className="orders-table-wrapper rounded-xl border border-gray-200 bg-white overflow-hidden">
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
                      
                      <Button variant="cobalt" className="w-full">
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
            <Button variant="outline" onClick={() => { setQuery(""); setStatusFilter("Tất cả trạng thái"); }}>Xóa bộ lọc</Button>
          </div>
        )}
      </section>
    </>
  ); 
}
