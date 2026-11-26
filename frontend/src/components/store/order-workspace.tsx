import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { Button } from "@/components/ui/button";
import { OrderDetail } from "@/components/store/order-detail";
import { useAuth } from "@/components/store/auth-provider";
import { reportApi } from "@/services/report-api";
import { api, ApiError, statusNames, money, dateTime, type OrderPage } from "@/services/order-api";

export function OrderWorkspace({ admin = false, initialStatus = "" }: { admin?: boolean; initialStatus?: string }) {
  const { user } = useAuth();
  const [params] = useSearchParams();
  const [q, setQ] = useState(params.get("q") ?? "");
  const [status, setStatus] = useState(params.get("status") ?? (params.get("q") ? "" : initialStatus));
  const [date, setDate] = useState(params.get("date") ?? "");
  const [page, setPage] = useState(0);
  const [expanded, setExpanded] = useState<string | null>(null);
  const query = useQuery({
    queryKey: ["orders", admin, q, status, date, page],
    queryFn: () => api<OrderPage>((admin ? "/admin/orders" : "/me/orders") + "?" +
      new URLSearchParams({ q, status, date, page: String(page), size: "10" })),
    retry: false
  });
  return <section className={admin ? "admin-management-page admin-orders-page" : "account-content"}>
    {!admin && <header><h1>Đơn hàng của tôi</h1><p>Theo dõi trạng thái và thông tin các đơn đã đặt.</p></header>}
    {admin && user?.role === "ADMIN" && <a className="inline-flex underline my-3" href={reportApi.getOrdersCsvUrl(status || undefined,q,date)}>Xuất CSV theo bộ lọc</a>}
    <form className="order-filter-toolbar" onSubmit={e => e.preventDefault()}>
      <label className="field">Tìm mã đơn{admin ? " hoặc người nhận" : ""}<input type="search" value={q}
        onChange={e => { setQ(e.target.value); setPage(0); }} /></label>
      <label className="field">Trạng thái<select value={status} onChange={e => { setStatus(e.target.value); setPage(0); }}>
        <option value="">Tất cả</option>{Object.entries(statusNames).map(([code, label]) => <option key={code} value={code}>{label}</option>)}
      </select></label>
      <label className="field">Ngày đặt<input type="date" value={date} onChange={e => { setDate(e.target.value); setPage(0); }} /></label>
    </form>
    {query.isPending && <p role="status">Đang tải đơn hàng…</p>}
    {query.error && <div role="alert"><p>{query.error.message}</p>
      {query.error instanceof ApiError && query.error.status === 401 && <Link to="/dang-nhap">Đăng nhập</Link>}
      <Button variant="outline" onClick={() => void query.refetch()}>Thử lại</Button></div>}
    {query.data && !query.error && <>
      <p role="status">{query.data.totalElements} đơn hàng</p>
      {!query.data.content.length && <p className="admin-empty">Không có đơn phù hợp.</p>}
      <div className="grid gap-5">{query.data.content.map(view => <article key={view.order.id}
        className="order-card">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div><h2 className="font-bold break-all">{view.order.orderCode}</h2><p>{dateTime(view.order.orderedAt)} · {statusNames[view.order.status]}</p>
            {admin && <p>{view.order.recipientName} · {view.order.recipientEmail}</p>}
            <p>{money(view.order.totalAmount)} · {view.order.items.reduce((sum, item) => sum + item.quantity, 0)} sản phẩm</p></div>
          <Button variant="outline" aria-expanded={expanded === view.order.id}
            onClick={() => setExpanded(expanded === view.order.id ? null : view.order.id)}>{expanded === view.order.id ? "Thu gọn" : "Chi tiết"}</Button>
        </div>
        {expanded === view.order.id && <>
          {admin && user?.role === "ADMIN" && <a className="inline-flex underline my-3" href={reportApi.getOrderPdfUrl(Number(view.order.id))}>Tải phiếu đơn hàng PDF</a>}
          <OrderDetail view={view} admin={admin} />
        </>}
      </article>)}</div>
      <nav className="store-pagination" aria-label="Phân trang đơn hàng">
        <Button disabled={page === 0 || query.isFetching} onClick={() => setPage(page - 1)}>Trang trước</Button>
        <span>Trang {page + 1}</span>
        <Button disabled={(page + 1) * 10 >= query.data.totalElements || query.isFetching} onClick={() => setPage(page + 1)}>Trang sau</Button>
      </nav>
    </>}
  </section>;
}
