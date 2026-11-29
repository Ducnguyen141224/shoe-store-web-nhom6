import { useEffect, useRef, useState } from "react";
import { keepPreviousData, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { ArrowDownToLine, ChevronDown, ChevronUp, PackageOpen, RefreshCw, Search } from "lucide-react";
import { Button } from "@/components/ui/button";
import { OrderDetail } from "@/components/store/order-detail";
import { OrderStatusBadge, orderNextStep, QueuePagination, QueueStatusFilter } from "@/components/store/order-presentation";
import { useAuth } from "@/components/store/auth-provider";
import { reportApi } from "@/services/report-api";
import { api, ApiError, statusNames, money, dateTime, type OrderPage, type OrderView } from "@/services/order-api";

function FocusedOrder({ orderId, initialView, onClose }: { orderId: string; initialView?: OrderView; onClose: () => void }) {
  const { user } = useAuth();
  const heading = useRef<HTMLHeadingElement>(null);
  const query = useQuery({
    queryKey: ["orders", "detail", true, orderId],
    queryFn: () => api<OrderView>("/admin/orders/" + orderId),
    initialData: initialView, initialDataUpdatedAt: 0,
    retry: false, refetchInterval: 30000,
  });
  useEffect(() => {
    heading.current?.focus({ preventScroll: true });
    heading.current?.scrollIntoView({ block: "start" });
  }, [orderId]);
  return <section id={`order-detail-${orderId}`} className="order-focused-panel" aria-label="Đơn hàng đang xử lý" aria-busy={query.isFetching}>
    <header className="order-focused-heading">
      <div><p>Đang xử lý đơn hàng</p><h2 ref={heading} tabIndex={-1}>{query.data?.order.orderCode ?? "Đang tải đơn hàng…"}</h2></div>
      {query.data && <OrderStatusBadge status={query.data.order.status} />}
      <Button variant="outline" onClick={onClose}>Đóng xử lý đơn</Button>
    </header>
    <p className="order-guidance">Đơn được giữ mở sau mỗi bước xử lý. Chọn trạng thái khác, tìm kiếm hoặc đóng xử lý đơn để quay lại danh sách.</p>
    {query.isPending && <p role="status">Đang tải chi tiết đơn hàng…</p>}
    {query.error && <div className="order-feedback" role="alert"><p>{query.error.message}</p><Button variant="outline" onClick={() => void query.refetch()}>Tải lại đơn đang xử lý</Button></div>}
    {query.data && !query.error && user?.role === "ADMIN" && <a className="order-export-link" href={reportApi.getOrderPdfUrl(Number(orderId))}><ArrowDownToLine size={15} aria-hidden="true" />Tải phiếu đơn hàng PDF</a>}
    {query.data && !query.error && <OrderDetail view={query.data} admin refreshing={query.isFetching} />}
  </section>;
}

export function OrderWorkspace({ admin = false, initialStatus = "" }: { admin?: boolean; initialStatus?: string }) {
  const { user } = useAuth();
  const client = useQueryClient();
  const [params] = useSearchParams();
  const [q, setQ] = useState(params.get("q") ?? "");
  const [status, setStatus] = useState(params.get("status") ?? (params.get("q") ? "" : initialStatus));
  const [date, setDate] = useState(params.get("date") ?? "");
  const [page, setPage] = useState(0);
  const [expanded, setExpanded] = useState<string | null>(null);
  const query = useQuery({
    queryKey: ["orders", admin, q, status, date, page],
    queryFn: () => api<OrderPage>((admin ? "/admin/orders" : "/me/orders") + "?" + new URLSearchParams({ q, status, date, page: String(page), size: "10" })),
    retry: false, placeholderData: keepPreviousData, refetchInterval: 30000,
  });
  const changeStatus = (value: string) => { setStatus(value); setPage(0); setExpanded(null); };
  const records = query.data?.content.filter(view => !admin || view.order.id !== expanded) ?? [];
  const refresh = () => {
    void query.refetch();
    if (admin && expanded) void client.invalidateQueries({ queryKey: ["orders", "detail", true, expanded], exact: true });
  };
  return <section className={`order-workspace ${admin ? "admin-orders-page" : "account-content"}`}>
    <header className="order-workspace-heading"><div><h1>{admin ? "Theo dõi và xử lý đơn hàng" : "Đơn hàng của tôi"}</h1><p>{admin ? "Ưu tiên đơn chờ xác nhận. Mở từng đơn để kiểm tra và xử lý bước tiếp theo." : "Theo dõi giao hàng, thanh toán và các yêu cầu của bạn tại một nơi."}</p></div>
      {admin && user?.role === "ADMIN" && <a className="order-export-link" href={reportApi.getOrdersCsvUrl(status || undefined,q,date)}><ArrowDownToLine size={16} aria-hidden="true" />Xuất báo cáo</a>}
    </header>
    <div className="order-filter-panel">
      <QueueStatusFilter value={status} onChange={changeStatus} labels={statusNames} />
      <form className="order-filter-toolbar" onSubmit={e => e.preventDefault()}>
        <label className="field">{admin ? "Mã đơn hoặc người nhận" : "Mã đơn hàng"}<span className="order-search-input"><Search size={18} aria-hidden="true" /><input type="search" placeholder={admin ? "Nhập mã đơn hoặc tên người nhận…" : "Nhập mã đơn cần tìm…"} value={q} onChange={e => { setQ(e.target.value); setPage(0); setExpanded(null); }} /></span></label>
        <label className="field">Ngày đặt<input type="date" value={date} onChange={e => { setDate(e.target.value); setPage(0); setExpanded(null); }} /></label>
        <Button variant="outline" disabled={!q && !date && !status} onClick={() => { setQ(""); setDate(""); changeStatus(""); }}>Xóa bộ lọc</Button>
      </form>
    </div>
    {admin && expanded && <FocusedOrder key={expanded} orderId={expanded} initialView={query.data?.content.find(view => view.order.id === expanded)} onClose={() => setExpanded(null)} />}
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> đơn hàng {status ? `· ${statusNames[status as keyof typeof statusNames]}` : ""}</> : "Đang tải đơn hàng…"}{query.isFetching && query.data && <small> · Đang cập nhật…</small>}</span>
      <Button variant="ghost" size="sm" disabled={query.isFetching} onClick={refresh}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button>
    </div>
    {query.error && <div className="order-feedback" role="alert"><p>{query.error.message}</p>{query.error instanceof ApiError && query.error.status === 401 && <Link to="/dang-nhap">Đăng nhập</Link>}<Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></div>}
    {query.data && !query.error && <div aria-busy={query.isFetching} className="order-record-list">
      {!records.length && <div className="order-empty"><PackageOpen size={32} aria-hidden="true" /><strong>{admin && expanded ? "Không có đơn khác trong bộ lọc này" : "Không có đơn hàng phù hợp"}</strong><p>{admin && expanded ? "Tiếp tục xử lý đơn đang mở ở phía trên hoặc chọn bộ lọc khác." : "Thử trạng thái khác hoặc xóa bộ lọc để xem thêm đơn."}</p></div>}
      {records.map(view => {
        const { order, payment } = view;
        const open = expanded === order.id;
        return <article key={order.id} className="order-card order-record" data-expanded={open}>
          <div className="order-record-summary">
            <div className="order-record-identity"><h2>{order.orderCode}</h2><p>{dateTime(order.orderedAt)}</p>{admin && <><strong>{order.recipientName}</strong><p>{order.recipientPhone}</p></>}</div>
            <div className="order-record-status"><OrderStatusBadge status={order.status} />{payment && <OrderStatusBadge status={payment.status} payment />}</div>
            <div className="order-record-amount"><strong>{money(order.totalAmount)}</strong><span>{order.items.reduce((sum, item) => sum + item.quantity, 0)} sản phẩm · {order.paymentMethod === "COD" ? "COD" : "Chuyển khoản"}</span></div>
            <Button variant={open ? "outline" : admin ? "primary" : "outline"} aria-expanded={open} aria-controls={`order-detail-${order.id}`} onClick={() => setExpanded(open ? null : order.id)}>{open ? "Thu gọn" : admin ? "Mở xử lý" : "Xem chi tiết"}{open ? <ChevronUp size={16} aria-hidden="true" /> : <ChevronDown size={16} aria-hidden="true" />}</Button>
          </div>
          <div className="order-record-footer"><p title={order.items.map(item => `${item.productName} × ${item.quantity}`).join(", ")}>{order.items.slice(0, 2).map(item => `${item.productName} × ${item.quantity}`).join(" · ")}{order.items.length > 2 && ` · +${order.items.length - 2} mặt hàng`}</p><span>{orderNextStep(view, admin)}</span></div>
          {open && <div id={`order-detail-${order.id}`}>
            {admin && user?.role === "ADMIN" && <a className="order-export-link order-pdf-link" href={reportApi.getOrderPdfUrl(Number(order.id))}><ArrowDownToLine size={15} aria-hidden="true" />Tải phiếu đơn hàng PDF</a>}
            <OrderDetail view={view} admin={admin} />
          </div>}
        </article>;
      })}
    </div>}
    {!!query.data && <QueuePagination page={page} totalPages={Math.ceil(query.data.totalElements / query.data.size)} busy={query.isFetching} onChange={value => { setPage(value); setExpanded(null); }} />}
  </section>;
}
