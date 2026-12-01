import { useCallback, useRef, useState } from "react";
import { useMutation, useQueries, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { exchangesApi, exchangeStatuses, type Exchange } from "@/services/exchanges";
import { dateTime, type OrderDetail, type OrderItem } from "@/services/order-api";
import {
  OrderStatusBadge,
  ProcessingTimeline,
  ReturnShipmentBox,
  ReturnWarehouseHeader,
} from "@/components/store/order-presentation";

const EXCHANGE_REASON_CHIPS = [
  "Size hơi chật / rộng so với chân, giày chưa sử dụng và còn nguyên hộp.",
  "Muốn đổi sang màu khác dễ phối đồ hơn, sản phẩm còn nguyên tem mác.",
  "Đặt nhầm kích cỡ, sản phẩm mới 100% chưa mang ra ngoài.",
] as const;

type LineDraft = {
  variantId: string;
  quantity: number;
  reason: string;
  requestKey: string;
};

function newDraft(): LineDraft {
  return { variantId: "", quantity: 1, reason: "", requestKey: crypto.randomUUID() };
}

class PartialBatchError extends Error {
  succeededIds: string[];
  constructor(message: string, succeededIds: string[]) {
    super(message);
    this.succeededIds = succeededIds;
  }
}

function BatchExchangeForm({
  items,
  drafts,
  onUpdateDraft,
  onRefreshAllKeys,
  onRemoveItem,
  onPartialSuccess,
  onDone,
  onClose,
  notify,
}: {
  items: OrderItem[];
  drafts: Record<string, LineDraft>;
  onUpdateDraft: (itemId: string, patch: Partial<LineDraft>) => void;
  onRefreshAllKeys: () => void;
  onRemoveItem: (itemId: string) => void;
  onPartialSuccess: (succeededIds: string[]) => void;
  onDone: (createdCount: number) => void;
  onClose: () => void;
  notify: (msg: string, type: "success" | "error") => void;
}) {
  const [sharedReason, setSharedReason] = useState("");
  const [separateReasons, setSeparateReasons] = useState(false);

  const optionQueries = useQueries({
    queries: items.map(item => ({
      queryKey: ["exchange-options", item.id],
      queryFn: () => exchangesApi.options(item.id),
      staleTime: 0,
    })),
  });

  const policyMessage = optionQueries.find(q => q.data?.eligible)?.data?.message;
  const hasAnyEligible = optionQueries.some(q => q.data?.eligible);
  const useSeparateReasons = items.length > 1 && separateReasons;

  const lineStates = items.map((item, idx) => {
    const query = optionQueries[idx];
    const opt = query?.data;
    const draft = drafts[item.id] ?? newDraft();
    const usedElsewhere = (variantId: string) =>
      items.reduce(
        (sum, other) =>
          other.id !== item.id && drafts[other.id]?.variantId === variantId
            ? sum + (drafts[other.id]?.quantity ?? 0)
            : sum,
        0,
      );
    const variants = (opt?.variants ?? []).map(v => ({
      ...v,
      available: Math.max(0, v.stock - usedElsewhere(v.id)),
    }));
    const selected = variants.find(v => v.id === draft.variantId);
    const max = opt && selected ? Math.min(opt.remainingQuantity, selected.available) : 0;
    const effectiveReason = (useSeparateReasons ? draft.reason : sharedReason).trim();
    const valid = Boolean(
      opt?.eligible &&
        selected &&
        Number.isInteger(draft.quantity) &&
        draft.quantity >= 1 &&
        draft.quantity <= max &&
        effectiveReason.length > 0,
    );
    return { item, query, opt, draft, variants, selected, max, effectiveReason, valid };
  });

  const allLoaded = optionQueries.every(q => !q.isPending);
  const allReady = items.length > 0 && allLoaded && lineStates.every(line => line.valid);

  const save = useMutation({
    mutationFn: async () => {
      const succeededIds: string[] = [];
      for (const line of lineStates) {
        try {
          await exchangesApi.create({
            requestKey: line.draft.requestKey,
            orderItemId: line.item.id,
            replacementVariantId: line.draft.variantId,
            quantity: line.draft.quantity,
            reason: line.effectiveReason,
          });
          succeededIds.push(line.item.id);
        } catch (error) {
          const message = error instanceof Error ? error.message : "Không thể gửi yêu cầu đổi hàng.";
          throw new PartialBatchError(message, succeededIds);
        }
      }
      return succeededIds.length;
    },
    onSuccess: createdCount => {
      notify(
        createdCount > 1
          ? `Đã gửi ${createdCount} yêu cầu đổi hàng. Cửa hàng sẽ xem xét và giữ size cho từng sản phẩm.`
          : "Đã gửi yêu cầu đổi hàng. Cửa hàng sẽ xem xét và giữ size cho bạn.",
        "success",
      );
      onDone(createdCount);
    },
    onError: error => {
      if (error instanceof PartialBatchError && error.succeededIds.length > 0) {
        onPartialSuccess(error.succeededIds);
        notify(
          `Đã gửi ${error.succeededIds.length} yêu cầu đổi hàng; sản phẩm còn lại chưa gửi được: ${error.message}`,
          "error",
        );
        return;
      }
      notify(error.message, "error");
    },
  });

  return <form
    className="grid gap-4 rounded-xl border border-[var(--rule)] p-4"
    onSubmit={e => {
      e.preventDefault();
      if (!allReady) return;
      save.mutate();
    }}
  >
    <div className="flex flex-wrap items-center justify-between gap-2">
      <h4 className="font-bold">
        {items.length > 1
          ? `Đăng ký đổi hàng cho ${items.length} sản phẩm`
          : `Đổi ${items[0].productName} · ${items[0].colorName} · Size ${items[0].sizeLabel}`}
      </h4>
      {policyMessage && <p className="text-xs text-[var(--order-text)]">{policyMessage}</p>}
    </div>

    <div className="grid gap-3">
      {lineStates.map(({ item, query, opt, draft, variants, selected, max }, idx) => (
        <div key={item.id} className="grid gap-3 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <strong className="text-sm">
              {items.length > 1 ? `${idx + 1}. ` : ""}
              {item.productName} · {item.colorName} · Size {item.sizeLabel}
            </strong>
            {items.length > 1 && (
              <Button type="button" size="sm" variant="ghost" disabled={save.isPending} onClick={() => onRemoveItem(item.id)}>
                Bỏ chọn
              </Button>
            )}
          </div>

          {query.isPending && <p role="status" className="text-sm">Đang kiểm tra khả năng đổi và tồn kho…</p>}
          {query.error && (
            <p role="alert" className="text-sm">
              {query.error.message}{" "}
              <Button type="button" size="sm" variant="outline" onClick={() => void query.refetch()}>
                Thử lại
              </Button>
            </p>
          )}
          {opt && !opt.eligible && (
            <div className="flex flex-wrap items-center justify-between gap-2 text-sm text-[var(--danger)]">
              <p>{opt.message}</p>
              <Button type="button" size="sm" variant="outline" disabled={save.isPending} onClick={() => onRemoveItem(item.id)}>
                Gỡ khỏi danh sách
              </Button>
            </div>
          )}

          {opt?.eligible && (
            <div className="grid gap-3">
              <div className="grid gap-3 sm:grid-cols-[minmax(0,1fr)_180px]">
                <label className="field">
                  Size/màu muốn đổi
                  <select
                    required
                    value={draft.variantId}
                    disabled={save.isPending}
                    onChange={e => onUpdateDraft(item.id, { variantId: e.target.value, quantity: 1 })}
                  >
                    <option value="">Chọn size/màu khác</option>
                    {variants.map(v => (
                      <option key={v.id} value={v.id} disabled={v.available <= 0 && draft.variantId !== v.id}>
                        {v.color} · Size {v.size} · Còn {v.available}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="field">
                  Số lượng đổi (tối đa {opt.remainingQuantity})
                  <input
                    required
                    type="number"
                    min={1}
                    max={max || 1}
                    disabled={save.isPending || !selected || max < 1}
                    value={draft.quantity}
                    onChange={e => onUpdateDraft(item.id, { quantity: Number(e.target.value) })}
                  />
                </label>
              </div>
              {useSeparateReasons && (
                <label className="field">
                  Lý do đổi riêng cho sản phẩm này
                  <input
                    required
                    maxLength={1000}
                    disabled={save.isPending}
                    value={draft.reason}
                    placeholder="Ví dụ: size hơi chật, sản phẩm chưa sử dụng."
                    onChange={e => onUpdateDraft(item.id, { reason: e.target.value })}
                  />
                </label>
              )}
            </div>
          )}
        </div>
      ))}
    </div>

    {hasAnyEligible && (
      <div className="grid gap-3">
        {items.length > 1 && (
          <label className="flex items-start gap-2.5 text-sm cursor-pointer">
            <input
              type="checkbox"
              className="mt-0.5 size-4 shrink-0 accent-[var(--cobalt)] cursor-pointer"
              checked={separateReasons}
              disabled={save.isPending}
              onChange={e => {
                setSeparateReasons(e.target.checked);
                onRefreshAllKeys();
              }}
            />
            <span>Nhập lý do riêng cho từng sản phẩm</span>
          </label>
        )}

        {!useSeparateReasons && (
          <div className="grid gap-2">
            <div className="order-reason-chips" aria-label="Gợi ý lý do đổi hàng">
              {EXCHANGE_REASON_CHIPS.map(chip => (
                <button
                  type="button"
                  key={chip}
                  disabled={save.isPending}
                  onClick={() => {
                    setSharedReason(chip);
                    onRefreshAllKeys();
                  }}
                >
                  {chip}
                </button>
              ))}
            </div>
            <label className="field">
              {items.length > 1
                ? `Lý do và tình trạng chung (${items.length} sản phẩm)`
                : "Lý do và tình trạng sản phẩm"}
              <textarea
                required
                maxLength={1000}
                rows={3}
                disabled={save.isPending}
                value={sharedReason}
                onChange={e => {
                  setSharedReason(e.target.value);
                  onRefreshAllKeys();
                }}
                placeholder="Ví dụ: size hơi chật, sản phẩm chưa sử dụng."
              />
            </label>
          </div>
        )}

        <p className="text-sm text-[var(--order-text)]">
          Sau khi cửa hàng duyệt, size thay thế sẽ được giữ chỗ trong 7 ngày để bạn gửi hàng đổi về.
        </p>
      </div>
    )}

    {save.error && <p role="alert" className="text-sm text-[var(--danger)]">{save.error.message}</p>}

    <div className="flex flex-wrap gap-2">
      {hasAnyEligible && (
        <Button type="submit" disabled={save.isPending || !allReady}>
          {save.isPending
            ? "Đang gửi…"
            : items.length > 1
              ? `Gửi yêu cầu đổi (${items.length} sản phẩm)`
              : "Gửi yêu cầu đổi hàng"}
        </Button>
      )}
      <Button type="button" variant="outline" disabled={save.isPending} onClick={onClose}>
        Đóng
      </Button>
    </div>
  </form>;
}

export function OrderExchanges({ order }: { order: OrderDetail }) {
  const client = useQueryClient();
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [drafts, setDrafts] = useState<Record<string, LineDraft>>({});
  const [excludedShipmentIds, setExcludedShipmentIds] = useState<string[]>([]);
  const [page, setPage] = useState(0);
  const [cancelTarget, setCancelTarget] = useState<Exchange | null>(null);
  const [shipmentError, setShipmentError] = useState<string | null>(null);
  const [notice, setNotice] = useState<{ id: number; message: string; type: "success" | "error" } | null>(null);
  const noticeId = useRef(0);
  const closeNotice = useCallback(() => setNotice(null), []);
  const notify = (message: string, type: "success" | "error") => setNotice({ id: ++noticeId.current, message, type });

  const query = useQuery({
    queryKey: ["exchanges", "mine", order.id, page],
    queryFn: () => exchangesApi.list(false, order.id, "", page),
    refetchInterval: 30000,
  });

  const refresh = async () => {
    await Promise.all(
      ["exchanges", "exchange-options", "after-sales", "catalog"].map(queryKey =>
        client.invalidateQueries({ queryKey: [queryKey] }),
      ),
    );
  };

  const shipment = useMutation({
    mutationFn: async ({
      targets,
      carrier,
      trackingCode,
    }: {
      targets: Exchange[];
      carrier: string;
      trackingCode: string;
    }) => {
      const succeeded: string[] = [];
      for (const target of targets) {
        try {
          await exchangesApi.submitShipment(target.id, carrier, trackingCode, target.version);
          succeeded.push(target.id);
        } catch (error) {
          const message = error instanceof Error ? error.message : "Không thể cập nhật vận đơn.";
          throw new Error(
            succeeded.length > 0
              ? `Đã cập nhật vận đơn cho ${succeeded.length} yêu cầu; yêu cầu còn lại gặp lỗi: ${message}`
              : message,
          );
        }
      }
      return targets.length;
    },
    onSuccess: count => {
      setShipmentError(null);
      setExcludedShipmentIds([]);
      notify(
        count > 1
          ? `Đã cập nhật mã vận đơn gửi hàng cho ${count} yêu cầu đổi và gia hạn giữ size.`
          : "Đã cập nhật mã vận đơn gửi hàng đổi và gia hạn giữ size.",
        "success",
      );
      void refresh();
    },
    onError: error => {
      setShipmentError(error.message);
      void refresh();
    },
  });

  const cancel = useMutation({
    mutationFn: exchangesApi.cancel,
    onSuccess: () => {
      setCancelTarget(null);
      notify("Đã hủy yêu cầu đổi hàng.", "success");
      void refresh();
    },
    onError: error => {
      setCancelTarget(null);
      notify(error.message, "error");
      void refresh();
    },
  });

  const exchanges = query.data?.items ?? [];
  if (order.status !== "COMPLETED" && exchanges.length === 0) return null;

  const claimedByExchange: Record<string, number> = {};
  for (const ex of exchanges) {
    if (ex.status === "REQUESTED" || ex.status === "APPROVED" || ex.status === "COMPLETED") {
      claimedByExchange[ex.orderItemId] = (claimedByExchange[ex.orderItemId] ?? 0) + ex.quantity;
    }
  }
  const selectableLines = order.items.filter(line => (claimedByExchange[line.id] ?? 0) < line.quantity);
  const selectedItems = order.items.filter(line => selectedIds.includes(line.id));

  const toggleLine = (id: string) => {
    setSelectedIds(prev => (prev.includes(id) ? prev.filter(x => x !== id) : [...prev, id]));
    setDrafts(prev => {
      if (prev[id]) {
        const next = { ...prev };
        delete next[id];
        return next;
      }
      return { ...prev, [id]: newDraft() };
    });
  };

  const selectAllLines = (ids: string[]) => {
    setSelectedIds(ids);
    setDrafts(prev => {
      const next: Record<string, LineDraft> = {};
      for (const id of ids) next[id] = prev[id] ?? newDraft();
      return next;
    });
  };

  const removeLine = (id: string) => {
    setSelectedIds(prev => prev.filter(x => x !== id));
    setDrafts(prev => {
      const next = { ...prev };
      delete next[id];
      return next;
    });
  };

  const updateDraft = (id: string, patch: Partial<LineDraft>) => {
    setDrafts(prev => ({
      ...prev,
      [id]: { ...(prev[id] ?? newDraft()), ...patch, requestKey: crypto.randomUUID() },
    }));
  };

  const refreshAllKeys = () => {
    setDrafts(prev =>
      Object.fromEntries(
        Object.entries(prev).map(([id, draft]) => [id, { ...draft, requestKey: crypto.randomUUID() }]),
      ),
    );
  };

  const approvedExchanges = exchanges.filter(e => e.status === "APPROVED");
  const pendingShipmentExchanges = approvedExchanges.filter(e => !e.returnTrackingCode);
  const selectedShipmentTargets = pendingShipmentExchanges.filter(e => !excludedShipmentIds.includes(e.id));
  const shippedReference = exchanges.find(e => Boolean(e.returnCarrier && e.returnTrackingCode));

  const useBatchShipmentBox = pendingShipmentExchanges.length >= 2;
  const useSinglePendingBox = pendingShipmentExchanges.length === 1;
  const useSharedWarehouseHeader = pendingShipmentExchanges.length === 0 && approvedExchanges.length >= 2;
  const singlePendingId = useSinglePendingBox ? pendingShipmentExchanges[0].id : null;

  return <section className="order-detail-section grid gap-3" aria-label="Đổi hàng">
    {notice && <ActionNotice key={notice.id} message={notice.message} type={notice.type} onClose={closeNotice} />}
    <ConfirmActionDialog
      open={!!cancelTarget}
      onOpenChange={open => {
        if (!open) setCancelTarget(null);
      }}
      busy={cancel.isPending}
      eyebrow="HỦY YÊU CẦU ĐỔI HÀNG"
      title="Bạn muốn hủy yêu cầu đổi hàng này?"
      description="Yêu cầu đổi size/màu sẽ được đóng và số lượng sản phẩm được trả về hạn mức có thể yêu cầu lại."
      details={
        cancelTarget
          ? [
              { label: "Sản phẩm", value: `${cancelTarget.productName} × ${cancelTarget.quantity}` },
              { label: "Đổi sang", value: `${cancelTarget.replacementColor} · Size ${cancelTarget.replacementSize}` },
            ]
          : undefined
      }
      variant="danger"
      confirmLabel="Xác nhận hủy yêu cầu"
      onConfirm={() => {
        if (cancelTarget) cancel.mutate(cancelTarget);
      }}
    />

    <h3 className="font-bold text-xl">Yêu cầu đổi hàng</h3>

    {order.status === "COMPLETED" && (
      <>
        <p>
          {order.items.length > 1
            ? "Đổi size hoặc màu của cùng sản phẩm đã mua (trong vòng 14 ngày). Chọn một hoặc nhiều dòng hàng cần đổi:"
            : "Đổi size hoặc màu của cùng sản phẩm đã mua (trong vòng 14 ngày). Chọn dòng hàng cần đổi:"}
        </p>
        <div className="flex flex-wrap gap-2">
          {order.items.map(line => {
            const isSelected = selectedIds.includes(line.id);
            const exhausted = (claimedByExchange[line.id] ?? 0) >= line.quantity;
            return (
              <Button
                key={line.id}
                variant={isSelected ? "cobalt" : "outline"}
                aria-pressed={isSelected}
                onClick={() => toggleLine(line.id)}
              >
                {isSelected && <Check size={15} aria-hidden="true" />}
                {line.productName} · {line.colorName} · Size {line.sizeLabel}
                {exhausted ? " (Đã gửi yêu cầu)" : ""}
              </Button>
            );
          })}
          {order.items.length > 1 &&
            selectableLines.length >= 2 &&
            !selectableLines.every(l => selectedIds.includes(l.id)) && (
              <Button variant="secondary" onClick={() => selectAllLines(selectableLines.map(l => l.id))}>
                Chọn tất cả ({selectableLines.length} sản phẩm)
              </Button>
            )}
          {order.items.length > 1 && selectedIds.length > 1 && (
            <Button
              variant="ghost"
              onClick={() => {
                setSelectedIds([]);
                setDrafts({});
              }}
            >
              Bỏ chọn tất cả
            </Button>
          )}
        </div>
      </>
    )}

    {selectedItems.length > 0 && (
      <BatchExchangeForm
        items={selectedItems}
        drafts={drafts}
        onUpdateDraft={updateDraft}
        onRefreshAllKeys={refreshAllKeys}
        onRemoveItem={removeLine}
        onPartialSuccess={succeededIds => {
          setSelectedIds(prev => prev.filter(id => !succeededIds.includes(id)));
          setDrafts(prev => {
            const next = { ...prev };
            for (const id of succeededIds) delete next[id];
            return next;
          });
          void refresh();
        }}
        onDone={() => {
          setSelectedIds([]);
          setDrafts({});
          void refresh();
        }}
        onClose={() => {
          setSelectedIds([]);
          setDrafts({});
        }}
        notify={notify}
      />
    )}

    {useBatchShipmentBox && (
      <ReturnShipmentBox
        busy={shipment.isPending}
        error={shipmentError}
        submitLabel={
          selectedShipmentTargets.length > 1
            ? `Xác nhận đã gửi hàng (${selectedShipmentTargets.length} yêu cầu)`
            : "Xác nhận đã gửi hàng"
        }
        submitDisabled={selectedShipmentTargets.length === 0}
        onSubmitShipment={(carrier, trackingCode) =>
          shipment.mutate({ targets: selectedShipmentTargets, carrier, trackingCode })
        }
      >
        <div className="grid gap-1.5 rounded-md border border-[var(--order-border)] bg-[var(--order-panel)] p-2.5">
          <span className="text-xs font-semibold text-[var(--order-text)]">
            Áp dụng cùng mã vận đơn cho các sản phẩm đóng chung kiện gửi về kho:
          </span>
          {pendingShipmentExchanges.map(ex => {
            const checked = !excludedShipmentIds.includes(ex.id);
            return (
              <label key={ex.id} className="flex items-start gap-2.5 text-xs cursor-pointer">
                <input
                  type="checkbox"
                  className="mt-0.5 size-4 shrink-0 accent-[var(--cobalt)] cursor-pointer"
                  checked={checked}
                  disabled={shipment.isPending}
                  onChange={e =>
                    setExcludedShipmentIds(prev =>
                      e.target.checked ? prev.filter(id => id !== ex.id) : [...prev, ex.id],
                    )
                  }
                />
                <span>
                  <strong>#{ex.id}</strong> · {ex.productName} × {ex.quantity}: {ex.originalColor}/{ex.originalSize} →{" "}
                  {ex.replacementColor}/{ex.replacementSize}
                </span>
              </label>
            );
          })}
        </div>
      </ReturnShipmentBox>
    )}

    {useSharedWarehouseHeader && (
      <div className="grid gap-3 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3">
        <ReturnWarehouseHeader />
      </div>
    )}

    {query.isPending && <p role="status">Đang tải lịch sử đổi hàng…</p>}
    {(query.error || cancel.error) && <p role="alert">{(query.error || cancel.error)?.message}</p>}
    {query.isError && (
      <Button variant="outline" onClick={() => void query.refetch()}>
        Tải lại yêu cầu
      </Button>
    )}
    {query.data?.items.length === 0 && <p>Chưa có yêu cầu đổi hàng.</p>}

    {exchanges.map(exchange => {
      const isSinglePendingTarget = useSinglePendingBox && exchange.id === singlePendingId;
      const isSingleApprovedCard = approvedExchanges.length === 1 && exchange.status === "APPROVED";
      return (
        <article key={exchange.id} className="grid gap-2 rounded-xl border border-[var(--rule)] p-4">
          <div className="ops-card-heading">
            <strong>Yêu cầu đổi hàng #{exchange.id}</strong>
            <OrderStatusBadge status={exchange.status} label={exchangeStatuses[exchange.status]} />
          </div>
          <p>
            {exchange.productName} × {exchange.quantity}: {exchange.originalColor} / {exchange.originalSize} →{" "}
            {exchange.replacementColor} / {exchange.replacementSize}
          </p>
          {exchange.status === "APPROVED" && exchange.reserveExpiresAt && (
            <p className="order-guidance">
              Shop đang giữ size {exchange.replacementSize} cho bạn đến{" "}
              <strong>{dateTime(exchange.reserveExpiresAt)}</strong>. Vui lòng gửi hàng về trước hạn này.
            </p>
          )}
          {exchange.status === "APPROVED" &&
            (isSinglePendingTarget ? (
              <ReturnShipmentBox
                returnCarrier={exchange.returnCarrier}
                returnTrackingCode={exchange.returnTrackingCode}
                returnShippedAt={exchange.returnShippedAt}
                busy={shipment.isPending}
                error={shipmentError}
                onSubmitShipment={(carrier, trackingCode) =>
                  shipment.mutate({ targets: [exchange], carrier, trackingCode })
                }
              >
                {shippedReference && (
                  <div className="flex flex-wrap items-center gap-2">
                    <Button
                      type="button"
                      size="sm"
                      variant="secondary"
                      disabled={shipment.isPending}
                      onClick={() =>
                        shipment.mutate({
                          targets: [exchange],
                          carrier: shippedReference.returnCarrier!,
                          trackingCode: shippedReference.returnTrackingCode!,
                        })
                      }
                    >
                      Dùng cùng vận đơn đã gửi ở đơn này ({shippedReference.returnCarrier} ·{" "}
                      {shippedReference.returnTrackingCode})
                    </Button>
                  </div>
                )}
              </ReturnShipmentBox>
            ) : isSingleApprovedCard ? (
              <ReturnShipmentBox
                returnCarrier={exchange.returnCarrier}
                returnTrackingCode={exchange.returnTrackingCode}
                returnShippedAt={exchange.returnShippedAt}
                busy={shipment.isPending}
                error={shipmentError}
                onSubmitShipment={(carrier, trackingCode) =>
                  shipment.mutate({ targets: [exchange], carrier, trackingCode })
                }
              />
            ) : exchange.returnTrackingCode ? (
              <p className="text-xs font-medium text-[var(--order-success)]">
                Đã báo gửi hàng qua <strong>{exchange.returnCarrier}</strong> · Mã vận đơn:{" "}
                <strong>{exchange.returnTrackingCode}</strong>
                {exchange.returnShippedAt ? ` (${dateTime(exchange.returnShippedAt)})` : ""}
              </p>
            ) : (
              <p className="text-xs text-[var(--order-text)]">
                Đóng chung kiện và nhập mã vận đơn một lần tại khung{" "}
                <strong>Địa chỉ kho nhận hàng hoàn / đổi</strong> phía trên.
              </p>
            ))}
          {exchange.status === "COMPLETED" && (exchange.outboundCarrier || exchange.outboundTrackingCode) && (
            <p className="order-guidance">
              Đơn gửi size mới: <strong>{exchange.outboundCarrier || "Đơn vị vận chuyển"}</strong>
              {exchange.outboundTrackingCode ? (
                <>
                  {" "}
                  · Mã vận đơn: <strong>{exchange.outboundTrackingCode}</strong>
                </>
              ) : null}
            </p>
          )}
          <p>Lý do: {exchange.reason}</p>
          {exchange.staffNote && <p>Cửa hàng: {exchange.staffNote}</p>}
          <details className="order-disclosure">
            <summary>Lịch sử xử lý · {exchange.history.length} cập nhật</summary>
            <ProcessingTimeline
              events={exchange.history.map(event => ({
                status: event.status,
                label: exchangeStatuses[event.status],
                time: event.occurredAt,
                note: event.note,
              }))}
            />
          </details>
          {exchange.status === "REQUESTED" && (
            <Button variant="outline" disabled={cancel.isPending} onClick={() => setCancelTarget(exchange)}>
              Hủy yêu cầu
            </Button>
          )}
        </article>
      );
    })}

    {!!query.data && query.data.totalPages > 1 && (
      <nav className="store-pagination" aria-label="Phân trang yêu cầu đổi hàng">
        <Button disabled={page === 0} onClick={() => setPage(page - 1)}>
          Trước
        </Button>
        <span>Trang {page + 1}</span>
        <Button disabled={page + 1 >= query.data.totalPages} onClick={() => setPage(page + 1)}>
          Sau
        </Button>
      </nav>
    )}
  </section>;
}
