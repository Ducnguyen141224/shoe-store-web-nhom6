import { useCallback, useRef, useState } from "react";
import { useMutation, useQueries, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check } from "lucide-react";
import { ActionNotice } from "@/components/ui/action-notice";
import { Button } from "@/components/ui/button";
import { ConfirmActionDialog } from "@/components/ui/confirm-dialog";
import { EvidenceImageGallery, EvidenceImageUploader } from "@/components/store/evidence-images";
import { exchangesApi, exchangeStatuses, type Exchange } from "@/services/exchanges";
import { dateTime, type OrderDetail } from "@/services/order-api";
import {
  OrderStatusBadge,
  ProcessingTimeline,
  ReturnShipmentInfoBanner,
  ReturnShipmentBox,
  ReturnWarehouseHeader,
  TrackingDirectionBadge,
} from "@/components/store/order-presentation";

import { exchangeLines, type ExchangeLine } from "@/lib/exchange-lines";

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
  items: ExchangeLine[];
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
  const [evidenceImages, setEvidenceImages] = useState<string[]>([]);

  const optionQueries = useQueries({
    queries: items.map(item => ({
      queryKey: ["exchange-options", item.id, item.sourceExchangeId ?? "original"],
      queryFn: () => exchangesApi.options(item.id, item.sourceExchangeId),
      staleTime: 0,
    })),
  });

  const policyMessage = optionQueries.find(q => q.data?.eligible)?.data?.message;
  const hasAnyEligible = optionQueries.some(q => q.data?.eligible);
  const useSeparateReasons = items.length > 1 && separateReasons;

  const lineStates = items.map((item, idx) => {
    const query = optionQueries[idx];
    const opt = query?.data;
    const draft = drafts[item.selectionId] ?? newDraft();
    const usedElsewhere = (variantId: string) =>
      items.reduce(
        (sum, other) =>
          other.selectionId !== item.selectionId && drafts[other.selectionId]?.variantId === variantId
            ? sum + (drafts[other.selectionId]?.quantity ?? 0)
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
  const allReady = items.length > 0 && allLoaded && evidenceImages.length >= 1 && evidenceImages.length <= 5 && lineStates.every(line => line.valid);

  const save = useMutation({
    mutationFn: async () => {
      const succeededIds: string[] = [];
      for (const line of lineStates) {
        try {
          await exchangesApi.create({
            requestKey: line.draft.requestKey,
            orderItemId: line.item.id,
            sourceExchangeId: line.item.sourceExchangeId,
            replacementVariantId: line.draft.variantId,
            quantity: line.draft.quantity,
            reason: line.effectiveReason,
            evidenceImages,
          });
          succeededIds.push(line.item.selectionId);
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
        <div key={item.selectionId} className="grid gap-3 rounded-lg border border-[var(--order-border)] bg-[var(--order-soft)] p-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <strong className="text-sm">
              {items.length > 1 ? `${idx + 1}. ` : ""}
              {item.productName} · {item.colorName} · Size {item.sizeLabel}
            </strong>
            {items.length > 1 && (
              <Button type="button" size="sm" variant="ghost" disabled={save.isPending} onClick={() => onRemoveItem(item.selectionId)}>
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
              <Button type="button" size="sm" variant="outline" disabled={save.isPending} onClick={() => onRemoveItem(item.selectionId)}>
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
                    onChange={e => onUpdateDraft(item.selectionId, { variantId: e.target.value, quantity: 1 })}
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
                    onChange={e => onUpdateDraft(item.selectionId, { quantity: Number(e.target.value) })}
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
                    onChange={e => onUpdateDraft(item.selectionId, { reason: e.target.value })}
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

        <EvidenceImageUploader
          value={evidenceImages}
          onChange={keys => {
            setEvidenceImages(keys);
            onRefreshAllKeys();
          }}
          disabled={save.isPending}
          label="Ảnh chụp tình trạng sản phẩm cần đổi (bắt buộc 1–5 ảnh)"
        />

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

  const holdings = useQuery({
    queryKey: ["exchange-holdings", order.id],
    queryFn: () => exchangesApi.holdings(order.id),
    refetchInterval: 5000,
    refetchIntervalInBackground: true,
  });
  const query = useQuery({
    queryKey: ["exchanges", "mine", order.id, page],
    queryFn: () => exchangesApi.list(false, order.id, "", page),
    refetchInterval: 5000,
    refetchIntervalInBackground: true,
  });

  const refresh = async () => {
    await Promise.all(
      ["exchanges", "exchange-options", "exchange-holdings", "after-sales", "catalog", "orders", "cart"].map(queryKey =>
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

  const [receiptTarget, setReceiptTarget] = useState<Exchange | null>(null);
  const receipt = useMutation({
    mutationFn: exchangesApi.received,
    onSuccess: () => { setReceiptTarget(null); notify("Đã xác nhận nhận hàng đổi. Bạn có thể đổi tiếp trong 14 ngày từ hôm nay.", "success"); void refresh(); },
    onError: error => { setReceiptTarget(null); notify(error.message, "error"); void refresh(); },
  });
  const exchanges = query.data?.items ?? [];
  if (order.status !== "COMPLETED" && exchanges.length === 0) return null;

  const selectableLines = exchangeLines(order.items, holdings.data ?? []);
  const selectedItems = selectableLines.filter(line => selectedIds.includes(line.selectionId));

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
  const pendingShipmentExchanges = approvedExchanges.filter(e => !e.returnTrackingCode && e.returnDeliveryStatus !== "DELIVERED_TO_SHOP");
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

    <ConfirmActionDialog open={!!receiptTarget} onOpenChange={open => { if (!open) setReceiptTarget(null); }}
      busy={receipt.isPending} eyebrow="NHẬN HÀNG ĐỔI" title="Bạn đã nhận đủ hàng thay thế?"
      description={receiptTarget?.sourceExchangeId
        ? "Chỉ xác nhận khi bạn đã thực sự nhận và kiểm tra sản phẩm. Đây là lần đổi thứ 2 (đạt tối đa 2 lần đổi)."
        : "Chỉ xác nhận khi bạn đã thực sự nhận và kiểm tra sản phẩm. Sau khi hoàn tất, bạn còn 1 lượt đổi tiếp trong 14 ngày."}
      details={receiptTarget ? [{ label: "Sản phẩm", value: `${receiptTarget.productName} · ${receiptTarget.replacementColor} · Size ${receiptTarget.replacementSize} × ${receiptTarget.quantity}` }] : undefined}
      confirmLabel="Tôi đã nhận đủ hàng" onConfirm={() => { if (receiptTarget) receipt.mutate(receiptTarget); }} />
    <h3 className="font-bold text-xl">Đổi hàng và theo dõi giao hàng đổi</h3>

    {order.status === "COMPLETED" && (
      <>
        <p>
          Chọn sản phẩm đang giữ để đổi size hoặc màu (tối đa 2 lần đổi cho mỗi sản phẩm). Hàng đổi lần 1 sau khi nhận được đổi tiếp thêm tối đa 1 lần trong vòng 14 ngày.
        </p>
        {holdings.isPending && <p role="status">Đang kiểm tra sản phẩm còn được đổi…</p>}
        {holdings.error && <p role="alert">{holdings.error.message} <Button variant="outline" onClick={() => void holdings.refetch()}>Thử lại</Button></p>}
        {!holdings.isPending && !holdings.error && selectableLines.length === 0 && <p className="order-guidance">Chưa có sản phẩm đủ điều kiện đổi tiếp (đang chờ xử lý, quá hạn 14 ngày hoặc đã dùng hết tối đa 2 lần đổi).</p>}
        <div className="flex flex-wrap gap-2">
          {selectableLines.map(line => {
            const isSelected = selectedIds.includes(line.selectionId);
            return (
              <Button
                key={line.selectionId}
                variant={isSelected ? "cobalt" : "outline"}
                aria-pressed={isSelected}
                onClick={() => toggleLine(line.selectionId)}
              >
                {isSelected && <Check size={15} aria-hidden="true" />}
                {line.productName} · {line.colorName} · Size {line.sizeLabel}
                {line.sourceExchangeId ? ` · Nhận từ lần đổi #${line.sourceExchangeId}` : " · Đơn gốc"} · Còn {line.quantity}
              </Button>
            );
          })}
          {selectableLines.length > 1 &&
            selectableLines.length >= 2 &&
            !selectableLines.every(l => selectedIds.includes(l.selectionId)) && (
              <Button variant="secondary" onClick={() => selectAllLines(selectableLines.map(l => l.selectionId))}>
                Chọn tất cả ({selectableLines.length} sản phẩm)
              </Button>
            )}
          {selectableLines.length > 1 && selectedIds.length > 1 && (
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
      const awaitingOutboundPickup = exchange.status === "SHIPPING" && exchange.outboundDeliveryStatus === "AWAITING_PICKUP";
      return (
        <article key={exchange.id} className="grid gap-2 rounded-xl border border-[var(--rule)] p-4">
          <div className="ops-card-heading">
            <strong>Yêu cầu đổi hàng #{exchange.id}</strong>
            {awaitingOutboundPickup
              ? <OrderStatusBadge status="AWAITING_PICKUP" label="Đã tạo đơn · Chờ shipper lấy" />
              : <OrderStatusBadge status={exchange.status} label={exchangeStatuses[exchange.status]} />}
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
          {(exchange.returnTrackingCode || exchange.returnDeliveryStatus === "DELIVERED_TO_SHOP") && (
            <ReturnShipmentInfoBanner
              carrier={exchange.returnCarrier}
              trackingCode={exchange.returnTrackingCode}
              deliveryStatus={exchange.returnDeliveryStatus}
              shippedAt={exchange.returnShippedAt}
              deliveredAt={exchange.returnDeliveredAt}
            />
          )}
          {exchange.status === "APPROVED" && exchange.returnDeliveryStatus !== "DELIVERED_TO_SHOP" &&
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
            ) : !exchange.returnTrackingCode && isSingleApprovedCard ? (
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
            ) : !exchange.returnTrackingCode ? (
              <p className="text-xs text-[var(--order-text)]">
                Đóng chung kiện và nhập mã vận đơn một lần tại khung{" "}
                <strong>Địa chỉ kho nhận hàng hoàn / đổi</strong> phía trên trước khi gửi về shop.
              </p>
            ) : null)}
          {["SHIPPING", "DELIVERY_FAILED", "COMPLETED"].includes(exchange.status) && (exchange.outboundCarrier || exchange.outboundTrackingCode) && (
            <div className="order-guidance flex-wrap items-center">
              <span>
                Đơn gửi size mới: <strong>{exchange.outboundCarrier || "Đơn vị vận chuyển"}</strong>
                {exchange.outboundTrackingCode ? (
                  <>
                    {" "}
                    · Mã vận đơn: <strong>{exchange.outboundTrackingCode}</strong>
                  </>
                ) : null}
                {exchange.outboundDeliveryStatus === "AWAITING_PICKUP"
                  ? " · Chờ shipper lấy hàng đổi"
                  : exchange.outboundDeliveryStatus === "IN_TRANSIT"
                    ? " · Shipper đang giao đến bạn"
                    : exchange.outboundDeliveryStatus === "DELIVERED"
                      ? " · Shipper đã giao thành công"
                      : exchange.outboundDeliveryStatus === "RETURNED_TO_SHOP"
                        ? " · Giao chưa thành công"
                        : ""}
              </span>
              {exchange.outboundTrackingCode && <TrackingDirectionBadge direction="OUTBOUND" />}
            </div>
          )}
          {exchange.outboundShippedAt && <p className="text-sm">Shop gửi hàng đổi: {dateTime(exchange.outboundShippedAt)}</p>}
          {awaitingOutboundPickup && <p className="order-guidance">Cửa hàng đã đóng gói đôi mới và tạo vận đơn chiều đi, đang chờ đơn vị vận chuyển tới lấy hàng.</p>}
          {exchange.status === "SHIPPING" && !awaitingOutboundPickup && <div className="order-guidance grid gap-2"><strong>Hàng thay thế đang được giao đến bạn.</strong><p>Đối chiếu mã vận đơn ở trên. Khi nhận đủ hàng, xác nhận để hoàn tất và mở thời hạn đổi tiếp. Nếu bạn chưa xác nhận, hệ thống sẽ tự xác nhận sau 14 ngày kể từ lần cửa hàng gửi hàng đổi gần nhất.</p><div><Button disabled={receipt.isPending} onClick={() => setReceiptTarget(exchange)}>Tôi đã nhận hàng đổi</Button></div></div>}
          {exchange.status === "DELIVERY_FAILED" && <p className="order-guidance">Giao hàng đổi chưa thành công. Cửa hàng đang xử lý để giao lại; bạn chưa cần xác nhận nhận hàng.</p>}
          {exchange.receivedAt && (() => {
            const completedEvent = [...exchange.history].reverse().find(event => event.status === "COMPLETED");
            const receiptLead = exchange.receiptAutomatic
              ? "Hệ thống tự xác nhận nhận hàng đổi sau 14 ngày gửi hàng, mốc xác nhận"
              : completedEvent?.actorName === exchange.customerName
                ? "Bạn đã xác nhận nhận hàng ngày"
                : "Đã xác nhận giao hàng đổi thành công ngày";
            return <p className="order-guidance">{receiptLead} {dateTime(exchange.receivedAt)}. {exchange.sourceExchangeId ? "Sản phẩm đã hoàn tất lần đổi 2/2 (đã hết lượt đổi tiếp)." : "Bạn còn tối đa 1 lượt đổi tiếp trong 14 ngày từ mốc này."}</p>;
          })()}
          {exchange.sourceExchangeId && <p className="text-sm">Lần đổi 2/2 · Đổi tiếp sản phẩm nhận từ yêu cầu #{exchange.sourceExchangeId}.</p>}
          <p>Lý do: {exchange.reason}</p>
          <EvidenceImageGallery keys={exchange.evidenceImages} heading="Ảnh minh chứng đã gửi" />
          {exchange.staffNote && <p>Cửa hàng: {exchange.staffNote}</p>}
          <details className="order-disclosure">
            <summary>Lịch sử xử lý · {exchange.history.length} cập nhật</summary>
            <ProcessingTimeline
              events={exchange.history.map(event => ({
                status: event.status,
                label: exchangeStatuses[event.status],
                time: event.occurredAt,
                note: event.note,
                actor: event.actorName,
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
