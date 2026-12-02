package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Read-only order lookup for the Sole assistant, strictly scoped to the authenticated customer's userId.
 * Formats verified SQL facts directly on the server so prices, codes, and statuses can never be hallucinated.
 */
@Service
public class AssistantOrderLookupService {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int MAX_RECENT_ORDERS = 5;
    private static final int MAX_ITEMS_SHOWN = 5;

    private static final Pattern ORDER_CODE_PATTERN =
            Pattern.compile("(?i)(?<![A-Z0-9])(SLV-?[A-Z0-9]{6,16})(?![A-Z0-9])");

    private static final Pattern ORDER_LOOKUP_PATTERN = Pattern.compile(
            "(?s).*\\b(?:"
                    + "(?:tra cuu|kiem tra|check|theo doi|xem(?: lai)?|hien(?: thi)?|liet ke).{0,25}\\b(?:don hang|cac don|don vua dat|don gan nhat|don moi nhat|don cua (?:toi|minh)|trang thai don|tinh trang don|tien do don|ma van don)\\b"
                    + "|(?:danh sach|lich su|tat ca|cac) don(?: hang)?(?: cua (?:toi|minh)| da dat)?"
                    + "|(?:don hang|cac don) cua (?:toi|minh)\\b"
                    + "|(?:trang thai|tinh trang|tien do) don(?: hang)?\\b"
                    + "|(?:don|don hang) (?:gan nhat|moi nhat|vua dat|toi vua dat|minh vua dat)\\b"
                    + "|(?:don|don hang)(?: cua (?:toi|minh))?.{0,35}\\b(?:toi dau|den dau|o dau roi|da giao chua|giao chua|duoc giao chua|da duyet chua|duyet chua|da xac nhan chua|xac nhan chua|da thanh toan chua|thanh toan chua|da hoan tien chua|hoan tien chua|sao roi)\\b"
                    + "|(?:yeu cau )?(?:doi hang|doi size|doi mau|tra hang|huy don|hoan tien)(?: cua (?:toi|minh))?.{0,30}\\b(?:da duyet chua|duyet chua|xong chua|toi dau|den dau|trang thai|tinh trang|da hoan chua|hoan chua)\\b"
                    + "|(?:da|duoc) hoan tien chua\\b"
                    + "|ma van don(?: don)? cua (?:toi|minh)\\b"
                    + ")\\b.*"
    );

    private static final Pattern LIST_ORDERS_PATTERN = Pattern.compile(
            "(?s).*\\b(?:danh sach|lich su|tat ca|cac don|nhung don|xem don hang cua (?:toi|minh)|don hang cua (?:toi|minh)$)\\b.*"
    );

    private static final Pattern AFTER_SALES_STATUS_FOCUS = Pattern.compile(
            "(?s).*\\b(?:hoan tien|tra hang|doi hang|doi size|doi mau|huy don|yeu cau)\\b.*"
    );

    private final CheckoutDataRepository data;

    @Value("${soleva.after-sales.window-days:14}")
    private long afterSalesWindowDays = 14;

    public AssistantOrderLookupService(CheckoutDataRepository data) {
        this.data = data;
    }

    public static boolean isOrderLookupRequest(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        if (extractOrderCode(message) != null) {
            return true;
        }
        String normalized = clean(message);
        return ORDER_LOOKUP_PATTERN.matcher(normalized).matches();
    }

    public static String extractOrderCode(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        Matcher matcher = ORDER_CODE_PATTERN.matcher(message);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1).toUpperCase(Locale.ROOT).replace("-", "");
    }

    @Transactional(readOnly = true)
    public String lookupReply(long userId, String question) {
        try {
            String requestedCode = extractOrderCode(question);
            if (requestedCode != null) {
                Map<String, Object> order = findOrderByCode(userId, requestedCode);
                if (order == null) {
                    return "Sole không tìm thấy đơn hàng " + requestedCode + " trong tài khoản đang đăng nhập của bạn. "
                            + "Bạn vui lòng kiểm tra lại mã đơn hoặc vào Tài khoản -> Đơn hàng (/tai-khoan/don-hang) để xem toàn bộ đơn hàng nhé.";
                }
                return formatOrderDetail(order, List.of());
            }

            List<Map<String, Object>> recentOrders = findRecentOrders(userId, MAX_RECENT_ORDERS);
            if (recentOrders.isEmpty()) {
                return "Tài khoản của bạn hiện chưa có đơn hàng nào tại SOLEVA. "
                        + "Bạn có thể chọn mẫu giày mình thích để đặt hàng hoặc nhờ Sole tư vấn chọn đôi phù hợp nhé.";
            }

            String normalized = clean(question);
            boolean wantsList = LIST_ORDERS_PATTERN.matcher(normalized).matches()
                    && !normalized.matches("(?s).*\\b(?:gan nhat|moi nhat|vua dat|toi dau|den dau|giao chua|duyet chua|hoan tien chua)\\b.*");
            if (wantsList) {
                return formatOrderList(recentOrders);
            }

            Map<String, Object> targetOrder = recentOrders.getFirst();
            if (AFTER_SALES_STATUS_FOCUS.matcher(normalized).matches()) {
                Map<String, Object> focused = findLatestAfterSalesOrder(userId);
                if (focused != null) {
                    targetOrder = focused;
                }
            }
            long targetId = number(targetOrder, "id");
            List<String> otherCodes = recentOrders.stream()
                    .filter(row -> number(row, "id") != targetId)
                    .limit(3)
                    .map(row -> str(row, "order_code"))
                    .toList();
            return formatOrderDetail(targetOrder, otherCodes);
        } catch (DataAccessException exception) {
            return "Hiện Sole chưa tra cứu được dữ liệu đơn hàng. Bạn vui lòng xem trực tiếp tại Tài khoản -> Đơn hàng (/tai-khoan/don-hang) hoặc thử lại sau ít phút nhé.";
        }
    }

    private Map<String, Object> findOrderByCode(long userId, String normalizedCode) {
        return data.one("""
                SELECT o.id, o.order_code, o.status, o.payment_method, o.total_amount,
                       o.shipping_carrier, o.tracking_code, o.ordered_at, o.updated_at,
                       p.id payment_id, p.status payment_status, p.method payment_record_method,
                       p.amount payment_amount, p.claim_status
                FROM orders o
                LEFT JOIN payments p ON p.order_id = o.id
                WHERE o.user_id = ? AND UPPER(REPLACE(o.order_code, '-', '')) = ?
                LIMIT 1
                """, userId, normalizedCode);
    }

    private List<Map<String, Object>> findRecentOrders(long userId, int limit) {
        return data.query("""
                SELECT o.id, o.order_code, o.status, o.payment_method, o.total_amount,
                       o.shipping_carrier, o.tracking_code, o.ordered_at, o.updated_at,
                       p.id payment_id, p.status payment_status, p.method payment_record_method,
                       p.amount payment_amount, p.claim_status,
                       (SELECT COALESCE(SUM(oi.quantity), 0) FROM order_items oi WHERE oi.order_id = o.id) item_count,
                       (SELECT COUNT(*) FROM exchange_requests e WHERE e.order_id = o.id AND e.status IN ('REQUESTED','APPROVED','SHIPPING','DELIVERY_FAILED')) active_exchanges,
                       (SELECT COUNT(*) FROM after_sales_requests a WHERE a.order_id = o.id AND a.status IN ('REQUESTED','APPROVED')) active_after_sales,
                       (SELECT COUNT(*) FROM refunds r WHERE r.payment_id = p.id AND r.status = 'PENDING') pending_refunds
                FROM orders o
                LEFT JOIN payments p ON p.order_id = o.id
                WHERE o.user_id = ?
                ORDER BY o.ordered_at DESC, o.id DESC
                LIMIT ?
                """, userId, limit);
    }

    private Map<String, Object> findLatestAfterSalesOrder(long userId) {
        return data.one("""
                SELECT o.id, o.order_code, o.status, o.payment_method, o.total_amount,
                       o.shipping_carrier, o.tracking_code, o.ordered_at, o.updated_at,
                       p.id payment_id, p.status payment_status, p.method payment_record_method,
                       p.amount payment_amount, p.claim_status
                FROM orders o
                LEFT JOIN payments p ON p.order_id = o.id
                WHERE o.user_id = ?
                  AND (
                      EXISTS (SELECT 1 FROM after_sales_requests a WHERE a.order_id = o.id)
                      OR EXISTS (SELECT 1 FROM exchange_requests e WHERE e.order_id = o.id)
                      OR EXISTS (SELECT 1 FROM refunds r WHERE r.payment_id = p.id)
                      OR p.status IN ('REFUND_PENDING', 'PARTIALLY_REFUNDED', 'REFUNDED')
                  )
                ORDER BY o.updated_at DESC, o.id DESC
                LIMIT 1
                """, userId);
    }

    private String formatOrderList(List<Map<String, Object>> orders) {
        List<String> lines = new ArrayList<>();
        lines.add("Danh sách " + orders.size() + " đơn hàng gần nhất trong tài khoản của bạn:");
        for (Map<String, Object> order : orders) {
            String code = str(order, "order_code");
            String date = formatDate(order.get("ordered_at"));
            String status = orderStatusLabel(str(order, "status"));
            String payment = paymentStatusLabel(str(order, "payment_status"));
            String total = formatVnd(order.get("total_amount"));
            long count = order.get("item_count") == null ? 0L : number(order, "item_count");
            StringBuilder row = new StringBuilder();
            row.append("- ").append(code);
            if (!date.isEmpty()) {
                row.append(" (").append(date).append(")");
            }
            row.append(": ").append(status)
                    .append(" | Thanh toán: ").append(payment)
                    .append(" | Tổng: ").append(total);
            if (count > 0) {
                row.append(" (").append(count).append(" sản phẩm)");
            }
            List<String> tags = new ArrayList<>();
            if (countOf(order, "active_exchanges") > 0) {
                tags.add("đang có yêu cầu đổi hàng");
            }
            if (countOf(order, "active_after_sales") > 0) {
                tags.add("đang có yêu cầu hủy/trả");
            }
            if (countOf(order, "pending_refunds") > 0) {
                tags.add("đang chờ hoàn tiền");
            }
            if (!tags.isEmpty()) {
                row.append(" - ").append(String.join(", ", tags));
            }
            lines.add(row.toString());
        }
        lines.add("");
        lines.add("Bạn có thể nhắn \"Kiểm tra đơn " + str(orders.getFirst(), "order_code")
                + "\" để xem chi tiết từng đơn hoặc mở Tài khoản -> Đơn hàng (/tai-khoan/don-hang).");
        return String.join("\n", lines);
    }

    private String formatOrderDetail(Map<String, Object> order, List<String> otherCodes) {
        long orderId = number(order, "id");
        String code = str(order, "order_code");
        String status = str(order, "status");
        String paymentMethod = str(order, "payment_method");
        String paymentStatus = str(order, "payment_status");
        String claimStatus = str(order, "claim_status");
        Long paymentId = order.get("payment_id") == null ? null : number(order, "payment_id");

        List<Map<String, Object>> items = data.query("""
                SELECT product_name_snapshot, color_name_snapshot, size_label_snapshot, quantity
                FROM order_items
                WHERE order_id = ?
                ORDER BY id
                """, orderId);

        List<Map<String, Object>> exchanges = data.query("""
                SELECT e.id, e.quantity, e.status, e.reserve_expires_at, e.outbound_carrier, e.outbound_tracking_code,
                       i.product_name_snapshot product_name,
                       oc.name original_color, os.label original_size,
                       rc.name replacement_color, rs.label replacement_size
                FROM exchange_requests e
                JOIN order_items i ON i.id = e.order_item_id
                LEFT JOIN product_variants ov ON ov.id = COALESCE(e.source_variant_id, i.variant_id)
                LEFT JOIN colors oc ON oc.id = ov.color_id
                LEFT JOIN sizes os ON os.id = ov.size_id
                LEFT JOIN product_variants rv ON rv.id = e.replacement_variant_id
                LEFT JOIN colors rc ON rc.id = rv.color_id
                LEFT JOIN sizes rs ON rs.id = rv.size_id
                WHERE e.order_id = ?
                ORDER BY e.id DESC
                LIMIT 5
                """, orderId);

        List<Map<String, Object>> afterSales = data.query("""
                SELECT a.id, a.request_type, a.quantity, a.status, a.refund_amount,
                       i.product_name_snapshot product_name
                FROM after_sales_requests a
                LEFT JOIN order_items i ON i.id = a.order_item_id
                WHERE a.order_id = ?
                ORDER BY a.id DESC
                LIMIT 5
                """, orderId);

        List<Map<String, Object>> refunds = paymentId == null ? List.of() : data.query("""
                SELECT id, amount, status, reference,
                       CASE WHEN bank_name IS NOT NULL AND bank_name <> ''
                             AND account_number IS NOT NULL AND account_number <> ''
                             AND account_holder IS NOT NULL AND account_holder <> ''
                            THEN 1 ELSE 0 END has_bank
                FROM refunds
                WHERE payment_id = ?
                ORDER BY id DESC
                LIMIT 5
                """, paymentId);

        List<String> lines = new ArrayList<>();
        lines.add("Thông tin đơn hàng " + code + ":");
        lines.add("- Ngày đặt: " + formatDateTime(order.get("ordered_at")));
        lines.add("- Trạng thái đơn: " + orderStatusLabel(status));
        String paymentLine = "- Thanh toán: " + paymentMethodLabel(paymentMethod)
                + " - " + paymentStatusLabel(paymentStatus);
        if ("REPORTED".equals(claimStatus) && "UNPAID".equals(paymentStatus)) {
            paymentLine += " (đã gửi báo chuyển khoản, chờ cửa hàng kiểm tra sao kê)";
        }
        lines.add(paymentLine);
        lines.add("- Tổng tiền: " + formatVnd(order.get("total_amount")));

        String carrier = str(order, "shipping_carrier");
        String tracking = str(order, "tracking_code");
        if (!carrier.isEmpty() || !tracking.isEmpty()) {
            String shipInfo = !carrier.isEmpty() && !tracking.isEmpty()
                    ? carrier + " - Mã vận đơn: " + tracking
                    : !carrier.isEmpty() ? carrier : "Mã vận đơn: " + tracking;
            lines.add("- Vận chuyển: " + shipInfo);
        }

        if (!items.isEmpty()) {
            lines.add("- Sản phẩm:");
            int shown = Math.min(items.size(), MAX_ITEMS_SHOWN);
            for (int i = 0; i < shown; i++) {
                Map<String, Object> item = items.get(i);
                lines.add("  + " + str(item, "product_name_snapshot")
                        + " (" + str(item, "color_name_snapshot")
                        + " / Size " + str(item, "size_label_snapshot")
                        + ") x" + number(item, "quantity"));
            }
            if (items.size() > shown) {
                lines.add("  + và " + (items.size() - shown) + " sản phẩm khác");
            }
        }

        if (!exchanges.isEmpty()) {
            lines.add("- Yêu cầu đổi hàng:");
            for (Map<String, Object> ex : exchanges) {
                StringBuilder exLine = new StringBuilder();
                exLine.append("  + #").append(number(ex, "id"))
                        .append(" (").append(str(ex, "product_name"))
                        .append(" x").append(number(ex, "quantity")).append("): ");
                if (!str(ex, "original_size").isEmpty() && !str(ex, "replacement_size").isEmpty()) {
                    exLine.append(str(ex, "original_color")).append("/Size ").append(str(ex, "original_size"))
                            .append(" -> ")
                            .append(str(ex, "replacement_color")).append("/Size ").append(str(ex, "replacement_size"))
                            .append(" - ");
                }
                exLine.append(exchangeStatusLabel(str(ex, "status")));
                if ("APPROVED".equals(str(ex, "status")) && ex.get("reserve_expires_at") != null) {
                    exLine.append(" (giữ size đến ").append(formatDateTime(ex.get("reserve_expires_at"))).append(")");
                }
                if ("SHIPPING".equals(str(ex, "status")) && !str(ex, "outbound_tracking_code").isEmpty()) {
                    exLine.append(" (").append(str(ex, "outbound_carrier")).append(" - MVĐ: ")
                            .append(str(ex, "outbound_tracking_code")).append(")");
                }
                lines.add(exLine.toString());
            }
        }

        if (!afterSales.isEmpty()) {
            lines.add("- Yêu cầu hủy / trả hàng:");
            for (Map<String, Object> req : afterSales) {
                String reqType = str(req, "request_type");
                StringBuilder reqLine = new StringBuilder();
                reqLine.append("  + #").append(number(req, "id"))
                        .append(" (").append("CANCEL".equals(reqType) ? "Hủy đơn" : "Trả hàng").append(")");
                if ("RETURN".equals(reqType) && !str(req, "product_name").isEmpty()) {
                    reqLine.append(" ").append(str(req, "product_name")).append(" x").append(number(req, "quantity"));
                }
                reqLine.append(": ").append(afterSalesStatusLabel(reqType, str(req, "status")));
                if ("RETURN".equals(reqType) && req.get("refund_amount") instanceof BigDecimal amount && amount.signum() > 0) {
                    reqLine.append(" - Hoàn dự kiến: ").append(formatVnd(amount));
                }
                lines.add(reqLine.toString());
            }
        }

        if (!refunds.isEmpty()) {
            lines.add("- Hoàn tiền:");
            for (Map<String, Object> r : refunds) {
                String rStatus = str(r, "status");
                StringBuilder rLine = new StringBuilder();
                rLine.append("  + Khoản #").append(number(r, "id"))
                        .append(": ").append(formatVnd(r.get("amount")))
                        .append(" - ").append(refundStatusLabel(rStatus));
                if ("COMPLETED".equals(rStatus) && !str(r, "reference").isEmpty()) {
                    rLine.append(" (chứng từ: ").append(str(r, "reference")).append(")");
                } else if ("PENDING".equals(rStatus) && countOf(r, "has_bank") == 0) {
                    rLine.append(" (chưa có tài khoản nhận hoàn - vui lòng bổ sung trong chi tiết đơn)");
                }
                lines.add(rLine.toString());
            }
        }

        String nextStep = nextStepNote(orderId, status, paymentMethod, paymentStatus, order.get("updated_at"));
        if (!nextStep.isEmpty()) {
            lines.add("");
            lines.add("Gợi ý tiếp theo: " + nextStep);
        }

        if (!otherCodes.isEmpty()) {
            lines.add("Các đơn gần đây khác: " + String.join(", ", otherCodes)
                    + ". Nhắn \"Kiểm tra đơn <mã đơn>\" nếu bạn muốn xem đơn khác.");
        }
        lines.add("Xem và thao tác trực tiếp tại Tài khoản -> Đơn hàng (/tai-khoan/don-hang).");
        return String.join("\n", lines);
    }

    private String nextStepNote(
            long orderId,
            String status,
            String paymentMethod,
            String paymentStatus,
            Object updatedAt) {
        long window = afterSalesWindowDays > 0 ? afterSalesWindowDays : 14;
        return switch (status) {
            case "PENDING_CONFIRMATION" -> {
                if ("BANK_QR".equals(paymentMethod) && "UNPAID".equals(paymentStatus)) {
                    yield "Đơn đang chờ thanh toán chuyển khoản QR (hoặc bạn có thể đổi sang COD / hủy đơn trong chi tiết đơn).";
                }
                yield "Đơn đang chờ cửa hàng xác nhận; bạn vẫn có thể tự hủy ngay tại chi tiết đơn nếu cần.";
            }
            case "CONFIRMED" -> "Cửa hàng đang chuẩn bị hàng. Nếu cần hủy trước khi giao, bạn có thể gửi yêu cầu hủy chờ duyệt tại chi tiết đơn.";
            case "SHIPPING" -> "Đơn đang trên đường giao đến bạn và không thể tự hủy trực tiếp trên web. Nếu cần hỗ trợ, vui lòng nhắn Chủ cửa hàng SOLEVA hoặc Hotline 0949 276 795.";
            case "COMPLETED" -> {
                LocalDateTime completedAt = resolveCompletedAt(orderId, updatedAt);
                if (completedAt == null) {
                    yield "Đơn đã hoàn thành. Bạn có thể gửi yêu cầu đổi size/màu hoặc trả hàng hoàn tiền trong " + window + " ngày tại chi tiết đơn.";
                }
                LocalDateTime deadline = completedAt.plusDays(window);
                if (!deadline.isBefore(LocalDateTime.now(ZoneOffset.UTC))) {
                    yield "Đơn còn trong thời hạn " + window + " ngày (đến " + formatDate(deadline)
                            + ") để yêu cầu đổi size/màu hoặc trả hàng hoàn tiền tại chi tiết đơn.";
                }
                yield "Đơn đã quá thời hạn đổi/trả " + window + " ngày kể từ lúc hoàn thành (trừ sản phẩm đã nhận từ lần đổi mới hơn còn trong hạn " + window + " ngày).";
            }
            case "CANCELLED" -> {
                if ("REFUND_PENDING".equals(paymentStatus)) {
                    yield "Đơn đã hủy và đang chờ cửa hàng hoàn tiền; bạn có thể kiểm tra hoặc cập nhật tài khoản nhận hoàn trong mục Thanh toán và hoàn tiền của đơn.";
                }
                if ("REFUNDED".equals(paymentStatus)) {
                    yield "Đơn đã hủy và đã hoàn tiền đầy đủ.";
                }
                yield "Đơn hàng đã hủy.";
            }
            default -> "";
        };
    }

    private LocalDateTime resolveCompletedAt(long orderId, Object updatedAt) {
        Map<String, Object> row = data.one(
                "SELECT MAX(occurred_at) completed_at FROM order_status_history WHERE order_id = ? AND to_status = 'COMPLETED'",
                orderId);
        if (row != null && row.get("completed_at") instanceof LocalDateTime dt) {
            return dt;
        }
        return updatedAt instanceof LocalDateTime dt ? dt : null;
    }

    private static String orderStatusLabel(String status) {
        return switch (status) {
            case "PENDING_CONFIRMATION" -> "Chờ xác nhận";
            case "CONFIRMED" -> "Đã xác nhận";
            case "SHIPPING" -> "Đang giao hàng";
            case "COMPLETED" -> "Hoàn thành";
            case "CANCELLED" -> "Đã hủy";
            default -> status.isEmpty() ? "Chưa rõ" : status;
        };
    }

    private static String paymentMethodLabel(String method) {
        return switch (method) {
            case "COD" -> "COD (thanh toán khi nhận hàng)";
            case "BANK_QR" -> "Chuyển khoản VietQR";
            default -> method.isEmpty() ? "Chưa rõ" : method;
        };
    }

    private static String paymentStatusLabel(String status) {
        return switch (status) {
            case "UNPAID" -> "Chưa thanh toán";
            case "PAID" -> "Đã thanh toán";
            case "REFUND_PENDING" -> "Chờ hoàn tiền";
            case "PARTIALLY_REFUNDED" -> "Đã hoàn tiền một phần";
            case "REFUNDED" -> "Đã hoàn tiền";
            case "CANCELLED" -> "Đã hủy";
            default -> status.isEmpty() ? "Chưa ghi nhận" : status;
        };
    }

    private static String exchangeStatusLabel(String status) {
        return switch (status) {
            case "REQUESTED" -> "Chờ duyệt";
            case "APPROVED" -> "Đã duyệt, chờ gửi hàng cũ về kho";
            case "SHIPPING" -> "Đang giao hàng thay thế";
            case "DELIVERY_FAILED" -> "Giao hàng đổi thất bại, chờ giao lại";
            case "COMPLETED" -> "Đã hoàn tất";
            case "REJECTED" -> "Từ chối";
            case "CANCELLED" -> "Đã hủy";
            default -> status;
        };
    }

    private static String afterSalesStatusLabel(String type, String status) {
        return switch (status) {
            case "REQUESTED" -> "Chờ duyệt";
            case "APPROVED" -> "RETURN".equals(type) ? "Đã duyệt, chờ gửi hàng về kho" : "Đã duyệt";
            case "COMPLETED" -> "Đã hoàn tất";
            case "REJECTED" -> "Từ chối";
            case "CANCELLED" -> "Đã rút / Đã hủy";
            default -> status;
        };
    }

    private static String refundStatusLabel(String status) {
        return switch (status) {
            case "PENDING" -> "Chờ hoàn tiền";
            case "COMPLETED" -> "Đã hoàn tiền";
            case "FAILED" -> "Thất bại";
            default -> status;
        };
    }

    private static String formatVnd(Object value) {
        if (value == null) {
            return "0 đ";
        }
        BigDecimal amount = value instanceof BigDecimal bd ? bd : new BigDecimal(value.toString());
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.of("vi", "VN"));
        symbols.setGroupingSeparator('.');
        DecimalFormat formatter = new DecimalFormat("#,##0", symbols);
        return formatter.format(amount) + " đ";
    }

    private static String formatDateTime(Object value) {
        if (!(value instanceof LocalDateTime dt)) {
            return "Chưa rõ";
        }
        return dt.atOffset(ZoneOffset.UTC).atZoneSameInstant(VIETNAM_ZONE).format(DATE_TIME_FMT);
    }

    private static String formatDate(Object value) {
        if (!(value instanceof LocalDateTime dt)) {
            return "";
        }
        return dt.atOffset(ZoneOffset.UTC).atZoneSameInstant(VIETNAM_ZONE).format(DATE_FMT);
    }

    private static long number(Map<String, Object> row, String key) {
        Object val = row.get(key);
        return val == null ? 0L : ((Number) val).longValue();
    }

    private static long countOf(Map<String, Object> row, String key) {
        return number(row, key);
    }

    private static String str(Map<String, Object> row, String key) {
        Object val = row.get(key);
        return val == null ? "" : val.toString().trim();
    }

    private static String clean(String message) {
        return AssistantSearchConstraints.normalize(message)
                .replaceAll("[!?.…,;:()\\[\\]\"']+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
