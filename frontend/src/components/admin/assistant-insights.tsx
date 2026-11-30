import { useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { ChevronDown, CircleCheck, Clock3, Database, Eye, Info, MessagesSquare, MousePointer2, RefreshCw, ShoppingCart, UploadCloud } from "lucide-react";
import { apiRequest } from "@/services/http";
import { interactionLabels, type InteractionSummary } from "@/services/interactions";
import { Button } from "@/components/ui/button";
import "./assistant-insights.css";

type CatalogSync = {
  enabled: boolean; queueAvailable: boolean;
  queue?: { pending: number; processing: number; retrying: number; lastSyncedAt: string | null };
};
const metrics = [
  { type: "PRODUCT_VIEW", icon: Eye, description: "Mở trang chi tiết sản phẩm" },
  { type: "CART_ADD", icon: ShoppingCart, description: "Thêm sản phẩm vào giỏ thành công" },
  { type: "AI_RECOMMENDATION_CLICK", icon: MousePointer2, description: "Mở sản phẩm từ gợi ý trong chat" },
] as const;

export function AssistantInsights() {
  const [days, setDays] = useState(30);
  const status = useQuery({ queryKey: ["assistant", "status"], retry: false, refetchInterval: 15000,
    queryFn: () => apiRequest<{ activeProfiles: string[]; ragEnabled: boolean; localConfigPresent: boolean; vectorStorePresent: boolean; catalogSync?: CatalogSync }>("/admin/assistant/status") });
  const tracking = useQuery({ queryKey: ["assistant", "tracking", days],
    queryFn: () => apiRequest<InteractionSummary>("/admin/assistant/tracking?days=" + days), retry: false });
  const index = useMutation({ mutationFn: () => apiRequest<{ queuedProducts: number; status: "QUEUED" }>("/admin/assistant/index", { method: "POST" }),
    onSuccess: () => { void status.refetch(); } });
  const topProducts = tracking.data?.topProducts.slice(0, 5) ?? [];
  const connection = status.data;
  const sync = connection?.catalogSync;
  const queue = sync?.queue;
  const connected = !status.isError && !!connection?.ragEnabled && connection.vectorStorePresent;
  const connectionLabel = status.isPending ? "Đang kiểm tra kết nối" : status.isError ? "Chưa cập nhật được trạng thái" : !connection ? "Chưa đọc được trạng thái"
    : !connection.ragEnabled ? "Chưa bật tra cứu catalog" : !connection.vectorStorePresent ? "Chưa khởi tạo vector"
      : sync && !sync.queueAvailable ? "Cần kiểm tra hàng đợi" : queue?.pending ? "Catalog đang được cập nhật" : "Đã kết nối catalog";

  return <section className="sales-panel assistant-insights" aria-labelledby="assistant-insights-title">
    <header className="ai-insights-header">
      <div className="ai-insights-title">
        <span className="ai-insights-mark" aria-hidden="true"><MessagesSquare size={21} strokeWidth={1.7} /></span>
        <div><h2 id="assistant-insights-title">Trợ lý AI & tương tác sản phẩm</h2>
          <p>Theo dõi sự quan tâm đến sản phẩm và dữ liệu tư vấn của Sole.</p></div>
      </div>
      <div className="ai-insights-controls">
        <label className="ai-insights-period"><span>Thời gian thống kê</span>
          <span className="ai-insights-select"><select value={days} onChange={event => setDays(Number(event.target.value))}>
            <option value={7}>7 ngày qua</option><option value={30}>30 ngày qua</option><option value={90}>90 ngày qua</option>
          </select><ChevronDown size={14} aria-hidden="true" /></span>
        </label>
        <Button variant="outline" className="ai-insights-refresh" disabled={tracking.isFetching || status.isFetching}
          onClick={() => { index.reset(); void tracking.refetch(); void status.refetch(); }}>
          <RefreshCw size={15} aria-hidden="true" className={tracking.isFetching || status.isFetching ? "ai-insights-spinning" : undefined} />Làm mới
        </Button>
        <Button className="ai-insights-sync-button" disabled={!connection || index.isPending || sync?.enabled === false}
          onClick={() => index.mutate()}><UploadCloud size={16} aria-hidden="true" />{index.isPending ? "Đang xếp hàng…" : "Đồng bộ catalog AI"}</Button>
      </div>
    </header>

    <div className="ai-insights-body">
      <div className="ai-insights-system" data-ready={connected}>
        <div className="ai-insights-connection">
          <span className="ai-insights-connection-icon" aria-hidden="true"><Database size={18} strokeWidth={1.7} /></span>
          <div><p className="ai-insights-connection-label"><span className="ai-insights-dot" />{connectionLabel}</p>
            <p className="ai-insights-connection-note">{sync ? "Đồng bộ tự động: " + (sync.enabled ? "Bật" : "Tắt") + " · Kiểm tra trạng thái mỗi 15 giây"
              : "Dữ liệu catalog giúp Sole tìm sản phẩm thực tế của cửa hàng."}</p></div>
        </div>
        {queue && <dl className="ai-insights-queue" aria-label="Hàng đợi đồng bộ catalog">
          <div title="Bao gồm tác vụ đang xử lý và đang chờ thử lại"><dt>Chưa hoàn tất</dt><dd>{queue.pending.toLocaleString("vi-VN")}</dd></div>
          <div><dt>Đang xử lý</dt><dd>{queue.processing.toLocaleString("vi-VN")}</dd></div>
          <div><dt>Chờ thử lại</dt><dd data-warning={queue.retrying > 0}>{queue.retrying.toLocaleString("vi-VN")}</dd></div>
        </dl>}
      </div>
      {connection && <details className="ai-insights-config">
        <summary>Cấu hình kết nối<ChevronDown size={13} aria-hidden="true" /></summary>
        <dl><div><dt>Profile backend</dt><dd>{connection.activeProfiles.join(", ") || "default"}</dd></div>
          <div><dt>RAG</dt><dd>{connection.ragEnabled ? "Bật" : "Tắt"}</dd></div>
          <div><dt>Vector store</dt><dd>{connection.vectorStorePresent ? "Đã khởi tạo" : "Chưa khởi tạo"}</dd></div></dl>
      </details>}
      {connection && !connection.ragEnabled && <p className="ai-insights-feedback" data-tone="error" role="alert">
        {!connection.activeProfiles.includes("local") ? "Backend chưa chạy với profile local. Chạy lại SolevaApplication với Active profiles = local."
          : !connection.localConfigPresent ? "Thiếu application-local.properties trong classpath. Build lại backend để copy resources."
            : "Profile local đang bật nhưng RAG đang tắt. Kiểm tra cấu hình RAG và biến môi trường ghi đè."}</p>}
      {connection?.ragEnabled && !connection.vectorStorePresent && <p className="ai-insights-feedback" data-tone="error" role="alert">RAG đã bật nhưng chưa khởi tạo vector store. Kiểm tra cấu hình Gemini embedding và MariaDB Vector.</p>}
      {sync && !sync.queueAvailable && <p className="ai-insights-feedback" data-tone="error" role="alert">Chưa đọc được hàng đợi đồng bộ. Kiểm tra migration V8 và kết nối MariaDB.</p>}
      {!!queue?.retrying && <p className="ai-insights-feedback" data-tone="warning"><Clock3 size={16} aria-hidden="true" />
        <span>Một số sản phẩm đang chờ thử lại. Kiểm tra kết nối hoặc hạn mức Gemini; thao tác lưu sản phẩm vẫn hoạt động.</span></p>}
      {status.error && <p className="ai-insights-feedback" data-tone="error" role="alert">Chưa đọc được trạng thái AI. {status.error.message}</p>}
      {index.isPending && <p className="ai-insights-feedback" role="status">Đang xếp hàng đồng bộ catalog…</p>}
      {index.error && <p className="ai-insights-feedback" data-tone="error" role="alert">{index.error.message}</p>}
      {index.data && <p className="ai-insights-feedback" data-tone="success" role="status"><CircleCheck size={16} aria-hidden="true" />
        <span>Đã xếp hàng {index.data.queuedProducts.toLocaleString("vi-VN")} sản phẩm. Hệ thống đang xử lý nền; trạng thái cập nhật mỗi 15 giây.</span></p>}

      <dl className="ai-insights-metrics" aria-label={"Tổng lượt tương tác trong " + days + " ngày"} aria-busy={tracking.isFetching}>
        {metrics.map(({ type, icon: Icon, description }) => <div className="ai-insights-metric" key={type}>
          <div className="ai-insights-metric-head"><dt>{interactionLabels[type]}</dt><span aria-hidden="true"><Icon size={17} strokeWidth={1.7} /></span></div>
          <dd>{tracking.data ? Number(tracking.data.counts.find(item => item.eventType === type)?.total ?? 0).toLocaleString("vi-VN") : "—"}
            <span>lượt / {days} ngày</span></dd>
          <p>{description}</p>
        </div>)}
      </dl>
      <p className="ai-insights-count-note"><Info size={14} aria-hidden="true" />Đếm lượt tương tác; một tài khoản có thể có nhiều lượt. Đây không phải số khách duy nhất hay tỷ lệ chuyển đổi.</p>

      <div className="ai-insights-table-heading"><h3>Tương tác theo sản phẩm</h3>
        <span>{tracking.data ? topProducts.length + " mục nổi bật" : tracking.isPending ? "Đang tải dữ liệu" : "Dữ liệu chưa sẵn sàng"}</span></div>
      {tracking.isPending && <p className="ai-insights-empty" role="status">Đang tải tương tác sản phẩm…</p>}
      {tracking.error && <p className="ai-insights-feedback" data-tone="error" role="alert">Chưa đọc được tương tác. Kiểm tra migration V6 và kết nối backend. {tracking.error.message}</p>}
      {tracking.data && (topProducts.length ? <div className="ai-insights-table-scroll" role="region" aria-label="Bảng tương tác sản phẩm" tabIndex={0}>
        <table className="ai-insights-table">
          <caption className="sr-only">Tối đa 5 nhóm sản phẩm và loại tương tác có nhiều lượt nhất trong {days} ngày.</caption>
          <thead><tr><th scope="col">Sản phẩm</th><th scope="col">Tương tác</th><th scope="col">Số lượt</th></tr></thead>
          <tbody>{topProducts.map((row, position) => {
            const Icon = metrics.find(metric => metric.type === row.eventType)?.icon ?? MousePointer2;
            return <tr key={row.productId + "-" + row.eventType}>
              <th scope="row"><div className="ai-insights-product"><span aria-hidden="true">{String(position + 1).padStart(2, "0")}</span>{row.productName}</div></th>
              <td><span className="ai-insights-event" data-ai={row.eventType === "AI_RECOMMENDATION_CLICK"}><Icon size={13} aria-hidden="true" />{interactionLabels[row.eventType]}</span></td>
              <td>{Number(row.total).toLocaleString("vi-VN")}</td>
            </tr>;
          })}</tbody>
        </table>
      </div> : <div className="ai-insights-empty"><Eye size={23} strokeWidth={1.5} aria-hidden="true" />
        <strong>Chưa có tương tác trong {days} ngày qua</strong><p>Số liệu sẽ xuất hiện khi tài khoản đăng nhập xem sản phẩm, thêm giỏ hoặc mở gợi ý từ Sole.</p></div>)}
      <p className="ai-insights-privacy">Chỉ hiển thị sự kiện sản phẩm; nội dung hội thoại không xuất hiện trong bảng thống kê.</p>
    </div>
  </section>;
}
