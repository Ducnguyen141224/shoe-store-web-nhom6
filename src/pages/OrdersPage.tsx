import { useState } from "react";
import { Package, Search, ChevronDown, ChevronUp, MapPin, Truck, RotateCcw } from "lucide-react";
import { AccountNav } from "@/components/store/account-nav";
import { formatPrice, orders } from "@/data/products";
import { CategoryMedia, ProductMedia } from "@/components/store/product-media";
import { Button } from "@/components/ui/button";

const statusClass: Record<string, string> = { 
  "Chờ xác nhận": "status-pending", 
  "Đã xác nhận": "status-confirmed", 
  "Đang giao hàng": "status-shipping", 
  "Hoàn thành": "status-complete", 
  "Đã hủy": "status-cancelled" 
};

const tabs = ["Tất cả", "Chờ xác nhận", "Đang giao hàng", "Hoàn thành", "Đã hủy"];

export default function OrdersPage() { 
  const [activeTab, setActiveTab] = useState("Tất cả");
  const [search, setSearch] = useState("");
  const [expandedOrder, setExpandedOrder] = useState<string | null>(null);

  const filteredOrders = orders.filter(order => {
    const matchesTab = activeTab === "Tất cả" || order.status === activeTab;
    const matchesSearch = order.code.toLowerCase().includes(search.toLowerCase());
    return matchesTab && matchesSearch;
  });

  return (
    <div className="shell account-page">
      <AccountNav />
      <section className="account-content">
        <header className="mb-8">
          <h1 className="text-3xl font-black mb-2">Đơn hàng của bạn</h1>
          <p className="text-gray-500">Theo dõi tiến độ giao hàng và xem lại các đơn đã đặt.</p>
        </header>

        {/* Tabs & Search */}
        <div className="flex flex-col md:flex-row gap-4 justify-between mb-6 border-b border-gray-200 pb-4">
          <div className="flex gap-2 overflow-x-auto pb-2 md:pb-0 hide-scrollbar">
            {tabs.map(tab => (
              <button
                key={tab}
                onClick={() => setActiveTab(tab)}
                className={`px-4 py-2 text-sm font-bold whitespace-nowrap rounded-md transition-colors ${
                  activeTab === tab ? "bg-black text-white" : "bg-gray-100 text-gray-600 hover:bg-gray-200"
                }`}
              >
                {tab}
              </button>
            ))}
          </div>
          <div className="relative min-w-[260px]">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" size={16} />
            <input 
              type="text" 
              placeholder="Tìm mã đơn hàng..." 
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full pl-9 pr-4 py-2 border border-gray-200 rounded-md text-sm focus:outline-none focus:border-blue-600"
            />
          </div>
        </div>

        {/* Order List */}
        {filteredOrders.length > 0 ? (
          <div className="order-list">
            {filteredOrders.map((order) => (
              <div key={order.code} className="border border-gray-200 rounded-xl mb-4 overflow-hidden bg-white">
                <article 
                  className="p-4 flex flex-col md:flex-row gap-4 items-start md:items-center cursor-pointer hover:bg-gray-50 transition-colors"
                  onClick={() => setExpandedOrder(expandedOrder === order.code ? null : order.code)}
                >
                  {/* Order Thumbnail */}
                  <div className="w-16 h-16 rounded-md overflow-hidden bg-gray-100 shrink-0 border border-gray-200">
                     <ProductMedia index={0} alt="Sản phẩm" className="w-full h-full" />
                  </div>
                  
                  {/* Order Info Grid */}
                  <div className="flex-1 w-full grid grid-cols-1 md:grid-cols-4 gap-4 items-center">
                    <div className="grid gap-1 md:col-span-2">
                      <strong className="text-sm line-clamp-1">Giày Thể Thao SOLEVA Classic {order.items > 1 && `và ${order.items - 1} sản phẩm khác`}</strong>
                      <span className="text-xs text-gray-500">Trắng / 42</span>
                    </div>
                    <div className="grid gap-1 hidden md:grid">
                      <span className="text-[10px] text-gray-500 uppercase tracking-wider font-bold">Ngày đặt</span>
                      <strong className="text-sm">{order.date}</strong>
                    </div>
                    <div className="grid gap-1 hidden md:grid">
                      <span className="text-[10px] text-gray-500 uppercase tracking-wider font-bold">Tổng tiền</span>
                      <strong className="price text-sm">{formatPrice(order.total)}</strong>
                    </div>
                  </div>

                  <div className="flex shrink-0 gap-4 items-center w-full md:w-auto justify-between md:justify-end mt-2 md:mt-0">
                    <div className="grid gap-1 items-start md:items-end md:text-right">
                      <span className="text-[10px] text-gray-500 uppercase tracking-wider font-bold mb-1 block md:hidden">Trạng thái</span>
                      <strong className={`status-badge ${statusClass[order.status] || "status-pending"}`}>
                        {order.status}
                      </strong>
                    </div>
                    <button className="text-xs font-bold text-blue-600 underline underline-offset-2 flex items-center gap-1">
                      {expandedOrder === order.code ? (
                        <><ChevronUp size={14} /> Thu gọn</>
                      ) : (
                        <><ChevronDown size={14} /> Xem chi tiết</>
                      )}
                    </button>
                  </div>
                </article>
                
                {/* Expandable Details */}
                {expandedOrder === order.code && (
                  <div className="border-t border-gray-100 bg-gray-50 p-5 lg:p-6 grid gap-6">
                    {/* Items */}
                    <div>
                      <div className="flex justify-between items-center mb-4">
                        <h4 className="text-xs font-bold text-gray-500 uppercase tracking-wider">Sản phẩm đã đặt ({order.items})</h4>
                        <span className="text-xs font-mono text-gray-400">Mã đơn: {order.code}</span>
                      </div>
                      <div className="grid gap-4">
                        {/* Mocking order items based on quantity */}
                        {Array.from({ length: order.items }).map((_, i) => (
                          <div key={i} className="flex gap-4 items-center bg-white p-3 rounded-lg border border-gray-100">
                            <div className="w-16 h-16 rounded-md overflow-hidden bg-gray-100 shrink-0">
                              <ProductMedia index={(i % 3) as 0 | 1 | 2 | 3} alt="Sản phẩm" className="w-full h-full" />
                            </div>
                            <div className="flex-1 min-w-0">
                              <h5 className="font-bold text-sm truncate">Giày Thể Thao SOLEVA Classic</h5>
                              <p className="text-xs text-gray-500 mt-1">Trắng / 42</p>
                              <div className="flex items-center justify-between mt-2">
                                <span className="text-xs font-bold">x1</span>
                                <span className="text-sm font-bold">{formatPrice(order.total / order.items)}</span>
                              </div>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>

                    <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                      {/* Shipping Info */}
                      <div className="bg-white p-4 rounded-lg border border-gray-100">
                        <h4 className="text-xs font-bold text-gray-500 uppercase tracking-wider mb-3 flex items-center gap-2">
                          <MapPin size={14} /> Thông tin giao hàng
                        </h4>
                        <p className="text-sm font-bold mb-1">{order.customer}</p>
                        <p className="text-xs text-gray-600">0912 345 678</p>
                        <p className="text-xs text-gray-600 mt-1 line-clamp-2">12 Nguyễn Văn Bảo, Phường 4, Gò Vấp, TP. Hồ Chí Minh</p>
                      </div>
                      
                      {/* Tracking / Actions */}
                      <div className="bg-white p-4 rounded-lg border border-gray-100 flex flex-col justify-between">
                        <div>
                          <h4 className="text-xs font-bold text-gray-500 uppercase tracking-wider mb-3 flex items-center gap-2">
                            <Truck size={14} /> Vận chuyển
                          </h4>
                          <p className="text-sm">Giao hàng tiêu chuẩn</p>
                          <p className="text-xs text-gray-500 mt-1">Dự kiến giao vào: 05/09/2026</p>
                        </div>
                        <div className="mt-4 flex gap-2">
                          {order.status === "Hoàn thành" ? (
                            <>
                              <Button variant="outline" className="flex-1 text-xs h-9 text-yellow-600 border-yellow-200 hover:bg-yellow-50 hover:text-yellow-700">
                                ⭐ Đánh giá
                              </Button>
                              <Button variant="outline" className="flex-1 text-xs h-9">
                                <RotateCcw size={14} className="mr-2" /> Mua lại
                              </Button>
                            </>
                          ) : order.status === "Đã hủy" ? (
                            <Button variant="outline" className="w-full text-xs h-9">Mua lại</Button>
                          ) : (
                            <Button variant="outline" className="w-full text-xs h-9 text-red-600 hover:text-red-700 hover:bg-red-50">
                              Hủy đơn hàng
                            </Button>
                          )}
                        </div>
                      </div>
                    </div>
                  </div>
                )}
              </div>
            ))}
          </div>
        ) : (
          <div className="empty-state bg-gray-50 rounded-xl border border-gray-100 py-16">
            <Package size={48} className="text-gray-300 mx-auto" />
            <h2 className="text-lg font-bold mt-4">Chưa có đơn hàng nào</h2>
            <p className="text-gray-500 text-sm mt-2 max-w-sm mx-auto text-center">
              {search 
                ? "Không tìm thấy đơn hàng nào phù hợp với tìm kiếm." 
                : "Bạn chưa đặt mua sản phẩm nào. Hãy khám phá cửa hàng và chọn cho mình đôi giày ưng ý nhất nhé."}
            </p>
            {!search && (
              <a href="/san-pham" className="inline-flex h-11 items-center justify-center rounded-lg px-5 text-sm font-bold bg-[var(--cobalt)] text-white hover:bg-[var(--cobalt-hover)] mt-6">
                Tiếp tục mua sắm
              </a>
            )}
          </div>
        )}
      </section>
    </div>
  );
}
