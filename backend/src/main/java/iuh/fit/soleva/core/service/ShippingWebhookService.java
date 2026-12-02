package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ShippingWebhookDtos.Result;
import iuh.fit.soleva.core.dto.ShippingWebhookDtos.Signal;
import iuh.fit.soleva.core.entity.Order;
import iuh.fit.soleva.core.entity.OrderStatus;
import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ShippingWebhookService {
    private final OrderWorkflowService orders;
    private final CheckoutDataRepository data;
    private final ExchangeService exchanges;

    public Result process(Signal signal) {
        String cleanTracking = signal.trackingCode().trim().toUpperCase(Locale.ROOT);
        var match = data.one(
                "SELECT id FROM orders WHERE tracking_code IS NOT NULL AND UPPER(TRIM(tracking_code))=?",
                cleanTracking);
        if (match != null && match.get("id") != null) {
            return processOrderWebhook(((Number) match.get("id")).longValue(), cleanTracking, signal);
        }

        var outboundMatch = data.one(
                "SELECT order_id FROM exchange_requests WHERE outbound_tracking_code IS NOT NULL AND UPPER(TRIM(outbound_tracking_code))=? LIMIT 1",
                cleanTracking);
        if (outboundMatch != null && outboundMatch.get("order_id") != null) {
            return exchanges.processOutboundWebhook(((Number) outboundMatch.get("order_id")).longValue(), cleanTracking, signal);
        }

        var exReturnMatch = data.one(
                "SELECT order_id FROM exchange_requests WHERE return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=? LIMIT 1",
                cleanTracking);
        var asReturnMatch = exReturnMatch != null && exReturnMatch.get("order_id") != null
                ? exReturnMatch
                : data.one(
                        "SELECT order_id FROM after_sales_requests WHERE request_type='RETURN' AND return_tracking_code IS NOT NULL AND UPPER(TRIM(return_tracking_code))=? LIMIT 1",
                        cleanTracking);
        if (asReturnMatch != null && asReturnMatch.get("order_id") != null) {
            throw error(400, "RETURN_WEBHOOK_DISABLED",
                    "Webhook shipper chỉ áp dụng cho vận đơn chiều đi (Shop → Khách). Chiều khách gửi hàng về kho do Quản trị viên bấm xác nhận nhận hàng trực tiếp trên trang quản trị.");
        }

        throw error(404, "TRACKING_NOT_FOUND",
                "Không tìm thấy mã vận đơn chiều đi. Cửa hàng cần tạo vận đơn giao hàng trước khi ĐVVC cập nhật trạng thái.");
    }

    private Result processOrderWebhook(long orderId, String cleanTracking, Signal signal) {
        return orders.runOrderTransaction(orderId, null, s -> {
            Order order = orders.lockedOrder(orderId);
            Map<String, Object> payment = orders.lockedPayment(order);
            String currentTracking = blankToNull(order.getTrackingCode());
            if (currentTracking == null || !currentTracking.equalsIgnoreCase(cleanTracking)) {
                throw error(409, "STALE_TRACKING_CODE", "Mã vận đơn của đơn hàng đã thay đổi. Vui lòng kiểm tra lại.");
            }
            String carrierInput = blankToNull(signal.carrier());
            String assignedCarrier = blankToNull(order.getShippingCarrier());
            if (carrierInput != null && assignedCarrier != null && !carrierInput.equalsIgnoreCase(assignedCarrier)) {
                throw error(409, "CARRIER_MISMATCH",
                        "Đơn vị vận chuyển không khớp vận đơn đã tạo (" + assignedCarrier + ").");
            }
            String effectiveCarrier = assignedCarrier != null ? assignedCarrier : (carrierInput != null ? carrierInput : "Shipper");
            String actorLabel = "ĐVVC (" + effectiveCarrier + ")";
            String event = signal.event().trim().toUpperCase(Locale.ROOT);
            String paymentStatus = String.valueOf(payment.get("status"));

            return switch (event) {
                case "PICKED_UP" -> handlePickedUp(order, payment, paymentStatus, currentTracking, assignedCarrier, carrierInput, actorLabel, signal.note());
                case "DELIVERED" -> handleDelivered(order, payment, paymentStatus, currentTracking, effectiveCarrier, actorLabel, signal);
                case "RETURNED_TO_SHOP" -> handleReturnedToShop(order, payment, paymentStatus, currentTracking, actorLabel, signal.note());
                default -> throw error(400, "UNSUPPORTED_EVENT",
                        "Sự kiện không hợp lệ. Chỉ hỗ trợ: PICKED_UP, DELIVERED, RETURNED_TO_SHOP.");
            };
        });
    }

    private Result handlePickedUp(Order order, Map<String, Object> payment, String paymentStatus,
                                  String trackingCode, String assignedCarrier, String carrierInput,
                                  String actorLabel, String rawNote) {
        if (order.getStatus() == OrderStatus.SHIPPING) {
            return new Result(true, true, "PICKED_UP", order.getOrderCode(), trackingCode,
                    OrderStatus.SHIPPING.name(), paymentStatus, "Đơn hàng đã ở trạng thái Đang giao hàng.");
        }
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw error(409, "INVALID_ORDER_STATE", "Chỉ xác nhận lấy hàng khi đơn đang ở trạng thái Đã xác nhận.");
        }
        var pendingCancel = data.one(
                "SELECT id FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL' AND status='REQUESTED' FOR UPDATE",
                order.getId());
        if (pendingCancel != null && pendingCancel.get("id") != null) {
            throw error(409, "CANCELLATION_PENDING", "Đơn có yêu cầu hủy chờ duyệt, chưa thể bàn giao vận chuyển.");
        }
        if (order.getPaymentMethod() == PaymentMethod.BANK_QR && !"PAID".equals(paymentStatus)) {
            throw error(409, "PAYMENT_REQUIRED", "Đơn QR cần xác nhận thanh toán trước khi bàn giao vận chuyển.");
        }
        if (assignedCarrier == null && carrierInput != null) {
            order.setShippingCarrier(carrierInput);
        }
        OrderStatus before = order.getStatus();
        order.setStatus(OrderStatus.SHIPPING);
        orders.touchOrder(order);
        String reason = "Shipper đã lấy hàng đi giao · MVĐ: " + trackingCode + noteSuffix(rawNote);
        orders.history(order, before, OrderStatus.SHIPPING, null, actorLabel, reason);
        orders.outbox(order, "ORDER_UPDATED", "ship-pick-" + order.getId() + "-" + order.getVersion(), reason, paymentStatus);
        return new Result(true, false, "PICKED_UP", order.getOrderCode(), trackingCode,
                OrderStatus.SHIPPING.name(), paymentStatus, "Đã xác nhận lấy hàng, đơn chuyển sang Đang giao hàng.");
    }

    private Result handleDelivered(Order order, Map<String, Object> payment, String paymentStatus,
                                   String trackingCode, String effectiveCarrier, String actorLabel, Signal signal) {
        if (order.getStatus() == OrderStatus.COMPLETED && "PAID".equals(paymentStatus)) {
            return new Result(true, true, "DELIVERED", order.getOrderCode(), trackingCode,
                    OrderStatus.COMPLETED.name(), paymentStatus, "Đơn hàng đã giao thành công trước đó.");
        }
        if (order.getStatus() == OrderStatus.CONFIRMED) {
            throw error(409, "INVALID_ORDER_STATE",
                    "Đơn hàng chưa qua bước lấy hàng (PICKED_UP). Hãy gửi sự kiện PICKED_UP trước.");
        }
        if (order.getStatus() != OrderStatus.SHIPPING) {
            throw error(409, "INVALID_ORDER_STATE", "Chỉ xác nhận giao thành công khi đơn đang ở trạng thái Đang giao hàng.");
        }
        BigDecimal expectedAmount = (BigDecimal) payment.get("amount");
        String nextPaymentStatus = paymentStatus;

        if (order.getPaymentMethod() == PaymentMethod.COD) {
            if ("UNPAID".equals(paymentStatus)) {
                if (signal.codCollectedAmount() == null) {
                    throw error(400, "COD_AMOUNT_REQUIRED",
                            "Đơn COD cần truyền codCollectedAmount bằng đúng số tiền thu hộ (" + expectedAmount.toPlainString() + " VND).");
                }
                if (signal.codCollectedAmount().compareTo(expectedAmount) != 0) {
                    throw error(409, "COD_AMOUNT_MISMATCH",
                            "Số tiền thu hộ COD không khớp cần thu (" + expectedAmount.toPlainString() + " VND).");
                }
                long paymentId = ((Number) payment.get("id")).longValue();
                String eventKey = buildPaymentEventKey(signal, order.getId(), trackingCode);
                var existingEvent = data.one(
                        "SELECT payment_id, event_type, amount FROM payment_events WHERE source='SHIPPING_WEBHOOK' AND external_event_key=?",
                        eventKey);
                if (existingEvent != null) {
                    if (((Number) existingEvent.get("payment_id")).longValue() != paymentId
                            || !"PAYMENT_RECEIVED".equals(existingEvent.get("event_type"))
                            || ((BigDecimal) existingEvent.get("amount")).compareTo(expectedAmount) != 0) {
                        throw error(409, "DUPLICATE_EVENT_KEY", "Khóa sự kiện đã dùng cho giao dịch khác.");
                    }
                } else {
                    data.update("""
                            INSERT INTO payment_events(payment_id,source,external_event_key,event_type,amount,reference,payload,processing_status,processed_at)
                            VALUES(?,'SHIPPING_WEBHOOK',?,'PAYMENT_RECEIVED',?,?,JSON_OBJECT('trackingCode',?,'carrier',?),'PROCESSED',UTC_TIMESTAMP(6))
                            """, paymentId, eventKey, expectedAmount, payment.get("reference"), trackingCode, effectiveCarrier);
                }
                data.update("UPDATE payments SET status='PAID', confirmed_at=UTC_TIMESTAMP(6), confirmed_by=NULL, version=version+1 WHERE id=?",
                        paymentId);
                nextPaymentStatus = "PAID";
            } else if ("PAID".equals(paymentStatus)) {
                if (signal.codCollectedAmount() != null && signal.codCollectedAmount().compareTo(expectedAmount) != 0) {
                    throw error(409, "COD_AMOUNT_MISMATCH",
                            "Số tiền thu hộ COD không khớp cần thu (" + expectedAmount.toPlainString() + " VND).");
                }
            } else {
                throw error(409, "INVALID_PAYMENT_STATE", "Trạng thái thanh toán không hợp lệ để chốt giao hàng.");
            }
        } else {
            if (!"PAID".equals(paymentStatus)) {
                throw error(409, "PAYMENT_REQUIRED", "Đơn QR chưa được xác nhận thanh toán.");
            }
            if (signal.codCollectedAmount() != null && signal.codCollectedAmount().signum() > 0) {
                throw error(400, "UNEXPECTED_COD_AMOUNT", "Đơn chuyển khoản QR đã thanh toán trước, không thu tiền COD.");
            }
        }

        order.setStatus(OrderStatus.COMPLETED);
        orders.touchOrder(order);
        String reason = "Shipper đã giao hàng thành công"
                + (order.getPaymentMethod() == PaymentMethod.COD ? " & thu hộ COD " + expectedAmount.toPlainString() + " VND" : "")
                + " · MVĐ: " + trackingCode + noteSuffix(signal.note());
        orders.history(order, OrderStatus.SHIPPING, OrderStatus.COMPLETED, null, actorLabel, reason);
        orders.outbox(order, "ORDER_UPDATED", "ship-deliver-" + order.getId() + "-" + order.getVersion(), reason, nextPaymentStatus);
        return new Result(true, false, "DELIVERED", order.getOrderCode(), trackingCode,
                OrderStatus.COMPLETED.name(), nextPaymentStatus,
                "Đã xác nhận giao hàng thành công" + (order.getPaymentMethod() == PaymentMethod.COD ? " và chốt thu COD." : "."));
    }

    private Result handleReturnedToShop(Order order, Map<String, Object> payment, String paymentStatus,
                                        String trackingCode, String actorLabel, String rawNote) {
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return new Result(true, true, "RETURNED_TO_SHOP", order.getOrderCode(), trackingCode,
                    OrderStatus.CANCELLED.name(), paymentStatus, "Đơn hàng đã được ghi nhận hoàn kho trước đó.");
        }
        if (order.getStatus() != OrderStatus.SHIPPING) {
            throw error(409, "INVALID_ORDER_STATE", "Chỉ ghi nhận hoàn hàng về kho khi đơn đang ở trạng thái Đang giao hàng.");
        }
        String note = blankToNull(rawNote);
        if (note == null) {
            throw error(400, "REASON_REQUIRED", "Cần truyền lý do giao thất bại (note) khi hoàn hàng về kho.");
        }
        if (order.getPaymentMethod() == PaymentMethod.COD && "PAID".equals(paymentStatus)) {
            throw error(409, "ALREADY_PAID_COD", "Đơn COD đã thu tiền không thể tự động chuyển hoàn bằng webhook.");
        }
        String fullReason = "Giao thất bại & hoàn kho (" + trackingCode + "): " + note;
        var cancelledView = orders.cancelFromWebhook(order, payment, actorLabel, fullReason);
        String nextPayStatus = cancelledView.payment() != null
                ? String.valueOf(cancelledView.payment().get("status"))
                : paymentStatus;
        return new Result(true, false, "RETURNED_TO_SHOP", order.getOrderCode(), trackingCode,
                OrderStatus.CANCELLED.name(), nextPayStatus,
                "Đã ghi nhận giao thất bại, hủy đơn và hoàn tồn kho"
                        + ("REFUND_PENDING".equals(nextPayStatus) ? ", đồng thời tạo khoản chờ hoàn tiền." : "."));
    }

    private static String buildPaymentEventKey(Signal signal, long orderId, String trackingCode) {
        String customKey = blankToNull(signal.eventKey());
        return customKey != null ? customKey : "ship-cod-" + orderId + "-" + trackingCode;
    }

    private static String noteSuffix(String rawNote) {
        String clean = blankToNull(rawNote);
        return clean != null ? " (" + clean + ")" : "";
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static CatalogException error(int status, String code, String message) {
        return new CatalogException(status, code, message);
    }
}
