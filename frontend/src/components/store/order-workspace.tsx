import { useCallback, useRef, useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { ArrowDownToLine, ChevronDown, ChevronUp, Clock3, PackageOpen, RefreshCw, Search } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { OrderDetail } from "@/components/store/order-detail";
import { OrderStatusBadge, orderNextStep, QueuePagination, QueueStatusFilter } from "@/components/store/order-presentation";
import { useAuth } from "@/components/store/auth-provider";
import { reportApi } from "@/services/report-api";
import { api, ApiError, statusNames, money, dateTime, type OrderPage, type OrderStatus } from "@/services/order-api";

export function OrderWorkspace({ admin = false, initialStatus = "", statusCounts, claimCount = 0 }: { admin?: boolean; initialStatus?: string; statusCounts?: Record<string, number>; claimCount?: number }) {
  const { user } = useAuth();
  const [params] = useSearchParams();
  const [q, setQ] = useState(params.get("q") ?? "");
  const [status, setStatus] = useState(params.get("status") ?? (params.get("q") || params.get("claim") ? "" : initialStatus));
  const [claim, setClaim] = useState(params.get("claim") ?? "");
  const [date, setDate] = useState(params.get("date") ?? "");
  const [page, setPage] = useState(0);
  const [expanded, setExpanded] = useState<string | null>(null);

  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const handleTransitioned = useCallback((nextStatus: OrderStatus, orderId: string, orderCode: string, message: string) => {
    if (admin) {
      if (status !== "" && status !== nextStatus) {
        setExpanded(null);
      } else {
        setExpanded(orderId);
      }
      setNotice({ id: ++noticeId.current, message, type: "success" });
      return;
    }
    setStatus(nextStatus);
    setClaim("");
    setPage(0);
    setExpanded(orderId);
    setQ(orderCode);
    setNotice({ id: ++noticeId.current, message, type: "success" });
  }, [admin, status]);
  const query = useQuery({
    queryKey: ["orders", admin, q, status, date, claim, page],
    queryFn: () => api<OrderPage>((admin ? "/admin/orders" : "/me/orders") + "?" + new URLSearchParams({ q, status, date, ...(admin && claim ? { claim } : {}), page: String(page), size: "10" })),
    retry: false, placeholderData: keepPreviousData, refetchInterval: 30000,
  });
  const changeStatus = (value: string) => { setStatus(value); setPage(0); setExpanded(null); };
  return <section className={`order-workspace ${admin ? "admin-orders-page" : "account-content"}`}>
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <header className="order-workspace-heading"><div><h1>{admin ? "Theo dõi và xử lý đơn hàng" : "Đơn hàng của tôi"}</h1><p>{admin ? "Ưu tiên đơn chờ xác nhận. Mở từng đơn để kiểm tra và xử lý bước tiếp theo." : "Theo dõi giao hàng, thanh toán và các yêu cầu của bạn tại một nơi."}</p></div>
      {admin && user?.role === "ADMIN" && <a className="order-export-link" href={reportApi.getOrdersCsvUrl(status || undefined,q,date)}><ArrowDownToLine size={16} aria-hidden="true" />Xuất báo cáo</a>}
    </header>
    <div className="order-filter-panel">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <QueueStatusFilter value={status} onChange={changeStatus} labels={statusNames} counts={statusCounts} attentionStatuses={admin ? ["PENDING_CONFIRMATION"] : []} />
        {admin && <Button type="button" variant={claim === "REPORTED" ? "primary" : "outline"} size="sm"
          aria-pressed={claim === "REPORTED"}
          onClick={() => {
            const nextClaim = claim === "REPORTED" ? "" : "REPORTED";
            if (nextClaim === "REPORTED") {
              setStatus("");
              setExpanded(null);
            }
            setClaim(nextClaim);
            setPage(0);
          }}>
          Khiếu nại QR{claimCount > 0 ? <span className="ops-filter-badge">{claimCount}</span> : null}
        </Button>}
      </div>
      <form className="order-filter-toolbar" onSubmit={e => e.preventDefault()}>
        <label className="field">{admin ? "Mã đơn hoặc người nhận" : "Mã đơn hàng"}<span className="order-search-input"><Search size={18} aria-hidden="true" /><input type="search" placeholder={admin ? "Nhập mã đơn hoặc tên người nhận…" : "Nhập mã đơn cần tìm…"} value={q} onChange={e => { setQ(e.target.value); setPage(0); }} /></span></label>
        <label className="field">Ngày đặt<input type="date" value={date} onChange={e => { setDate(e.target.value); setPage(0); }} /></label>
        <Button variant="outline" disabled={!q && !date && !status && !claim} onClick={() => { setQ(""); setDate(""); setClaim(""); changeStatus(""); }}>Xóa bộ lọc</Button>
      </form>
    </div>
    {admin && claim === "REPORTED" && <div className="payment-status-banner" data-tone="waiting" role="status">
      <Clock3 size={18} aria-hidden="true" />
      <div className="flex-1"><strong>Đang lọc các đơn QR khách báo đã chuyển khoản</strong><p>Mở từng đơn để đối soát giao dịch trong ứng dụng ngân hàng hoặc từ chối khiếu nại.</p></div>
      <Button variant="outline" size="sm" onClick={() => { setClaim(""); setPage(0); }}>Xem tất cả đơn</Button>
    </div>}
    <div className="order-results-heading" role="status"><span>{query.data ? <><strong>{query.data.totalElements}</strong> đơn hàng {status ? `· ${statusNames[status as keyof typeof statusNames]}` : claim === "REPORTED" ? "· Khiếu nại thanh toán QR" : ""}</> : "Đang tải đơn hàng…"}{query.isFetching && query.data && <small> · Đang cập nhật…</small>}</span>
      <Button variant="ghost" size="sm" disabled={query.isFetching} onClick={() => void query.refetch()}><RefreshCw size={15} aria-hidden="true" />Làm mới</Button>
    </div>
    {query.error && <div className="order-feedback" role="alert"><p>{query.error.message}</p>{query.error instanceof ApiError && query.error.status === 401 && <Link to="/dang-nhap">Đăng nhập</Link>}<Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></div>}
    {query.data && !query.error && <div aria-busy={query.isFetching} className="order-record-list">
      {!query.data.content.length && <div className="order-empty"><PackageOpen size={32} aria-hidden="true" /><strong>Không có đơn hàng phù hợp</strong><p>Thử trạng thái khác hoặc xóa bộ lọc để xem thêm đơn.</p></div>}
      {query.data.content.map(view => {
        const { order, payment } = view;
        const open = expanded === order.id;
        return <article key={order.id} className="order-card order-record" data-expanded={open}>
          <div className="order-record-summary">
            <div className="order-record-identity"><h2>{order.orderCode}</h2><p>{dateTime(order.orderedAt)}</p>{admin && <><strong>{order.recipientName}</strong><p>{order.recipientPhone}</p></>}</div>
            <div className="order-record-status"><OrderStatusBadge status={order.status} />{payment && <OrderStatusBadge status={payment.status} payment />}{payment?.claim_status === "REPORTED" && <OrderStatusBadge status="CLAIM_REPORTED" label="Khách báo đã CK" />}{!admin && payment?.status === "REFUND_PENDING" && payment?.missing_refund_bank && <OrderStatusBadge status="CLAIM_REPORTED" label="Cần nhập STK hoàn tiền" />}</div>
            <div className="order-record-amount"><strong>{money(order.totalAmount)}</strong><span>{order.items.reduce((sum, item) => sum + item.quantity, 0)} sản phẩm · {order.paymentMethod === "COD" ? "COD" : "Chuyển khoản"}</span></div>
            <Button variant={open ? "outline" : admin ? "primary" : "outline"} aria-expanded={open} aria-controls={`order-detail-${order.id}`} onClick={() => setExpanded(open ? null : order.id)}>{open ? "Thu gọn" : admin ? "Mở xử lý" : "Xem chi tiết"}{open ? <ChevronUp size={16} aria-hidden="true" /> : <ChevronDown size={16} aria-hidden="true" />}</Button>
          </div>
          <div className="order-record-footer"><p title={order.items.map(item => `${item.productName} × ${item.quantity}`).join(", ")}>{order.items.slice(0, 2).map(item => `${item.productName} × ${item.quantity}`).join(" · ")}{order.items.length > 2 && ` · +${order.items.length - 2} mặt hàng`}</p><span>{orderNextStep(view, admin)}</span></div>
          {open && <div id={`order-detail-${order.id}`}>
            {admin && <a className="order-export-link order-pdf-link" href={reportApi.getOrderPdfUrl(Number(order.id))}><ArrowDownToLine size={15} aria-hidden="true" />Tải phiếu đơn hàng PDF</a>}
            <OrderDetail view={view} admin={admin} onTransitioned={handleTransitioned} />
          </div>}
        </article>;
      })}
    </div>}
    {!!query.data && <QueuePagination page={page} totalPages={Math.ceil(query.data.totalElements / query.data.size)} busy={query.isFetching} onChange={value => { setPage(value); setExpanded(null); }} />}
  </section>;
}
