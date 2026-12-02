package iuh.fit.soleva.infrastructure.mail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class EmailWorker {
    private final EmailDeliveryStore store;
    private final JavaMailSender mail;
    private final ObjectMapper mapper;
    private final TokenPayloadCipher cipher;
    private final String sender;
    @Value("${app.mail.outbox-enabled:true}")
    private boolean outboxEnabled = true;

    public EmailWorker(EmailDeliveryStore store, JavaMailSender mail, ObjectMapper mapper,
                       TokenPayloadCipher cipher, @Value("${app.mail.from:}") String sender) {
        if (sender.isBlank()) throw new IllegalArgumentException("SMTP_FROM is required when mail is enabled");
        this.store = store;
        this.mail = mail;
        this.mapper = mapper;
        this.cipher = cipher;
        this.sender = sender;
    }

    @Scheduled(fixedDelayString = "${app.mail.poll-ms:10000}")
    public void deliver() {
        if (!outboxEnabled) return;
        for (EmailDeliveryStore.Delivery delivery : store.claimDue()) {
            try {
                // ENGAGEMENT was produced exclusively by the removed newsletter feature.
                if ("ENGAGEMENT".equals(delivery.templateCode())) {
                    store.retireNewsletter(delivery.id());
                    continue;
                }
                JsonNode payload = mapper.readTree(delivery.payload());
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(sender);
                message.setTo(delivery.recipientEmail());
                message.setSubject(subject(delivery.templateCode(), payload));
                message.setText(body(delivery.templateCode(), payload));
                mail.send(message);
                store.sent(delivery.id());
            } catch (Exception error) {
                store.failed(delivery.id(), error);
            }
        }
    }

    private String subject(String template, JsonNode data) {
        return switch (template) {
            case "REGISTRATION" -> "Chào mừng bạn đến với SOLEVA";
            case "ORDER_CONFIRMATION", "ORDER_CREATED" -> "SOLEVA xác nhận đơn hàng";
            case "ORDER_UPDATED" -> "SOLEVA cập nhật đơn hàng";
            case "ORDER_CANCELLED" -> "SOLEVA xác nhận hủy đơn hàng";
            case "EXCHANGE_UPDATED" -> "SOLEVA cập nhật yêu cầu đổi hàng";
            case "AFTER_SALES_UPDATED" -> "SOLEVA cập nhật yêu cầu hủy / trả hàng";
            case "RESET_PASSWORD" -> "Tạo hoặc đặt lại mật khẩu SOLEVA";
            case "CHANGE_EMAIL" -> "Xác nhận email mới cho SOLEVA";
            default -> throw new IllegalArgumentException("Unknown email template");
        };
    }

    private String body(String template, JsonNode data) {
        String name = data.path("fullName").asText();
        return switch (template) {
            case "REGISTRATION" -> "Xin chào " + name + ",\n\nTài khoản SOLEVA của bạn đã được tạo thành công.\n";
            case "ORDER_UPDATED" -> {
                String status = data.path("status").asText();
                String message = data.path("message").asText("");
                String statusLabel = switch (status) {
                    case "CONFIRMED" -> "Đã xác nhận";
                    case "SHIPPING" -> "Đang giao hàng";
                    case "COMPLETED" -> "Hoàn thành";
                    case "PAID" -> "Đã xác nhận thanh toán";
                    case "REFUNDED" -> "Đã hoàn tiền";
                    default -> status;
                };
                yield "Xin chào " + name + ",\n\nĐơn hàng " + data.path("orderCode").asText()
                        + " đã cập nhật trạng thái: " + statusLabel + "."
                        + (message.isBlank() ? "" : "\nChi tiết: " + message) + "\n";
            }
            case "ORDER_CANCELLED" -> {
                String reason = data.path("reason").asText("");
                String paymentStatus = data.path("paymentStatus").asText("");
                yield "Xin chào " + name + ",\n\nĐơn hàng " + data.path("orderCode").asText()
                        + " đã được hủy."
                        + (reason.isBlank() ? "" : "\nLý do: " + reason)
                        + ("REFUND_PENDING".equals(paymentStatus)
                            ? "\nKhoản tiền bạn đã thanh toán đang được cửa hàng xử lý hoàn lại."
                            : "")
                        + "\n";
            }
            case "EXCHANGE_UPDATED" -> {
                String status = data.path("status").asText();
                String note = data.path("note").asText("");
                String statusLabel = switch (status) {
                    case "APPROVED" -> "Đã duyệt đổi hàng (đang giữ size thay thế trong 7 ngày)";
                    case "SHIPPING" -> "Đang giao hàng thay thế, chờ bạn xác nhận đã nhận";
                    case "DELIVERY_FAILED" -> "Giao hàng đổi chưa thành công, cửa hàng đang hỗ trợ";
                    case "COMPLETED" -> "Đã xác nhận nhận hàng đổi, yêu cầu đã hoàn tất";
                    case "REJECTED" -> "Đã từ chối yêu cầu đổi hàng";
                    case "CANCELLED" -> "Đã hủy yêu cầu đổi hàng";
                    default -> status;
                };
                yield "Xin chào " + name + ",\n\nYêu cầu đổi hàng #" + data.path("requestId").asText()
                        + " của đơn " + data.path("orderCode").asText()
                        + ": " + statusLabel + "."
                        + (note.isBlank() ? "" : "\nGhi chú: " + note) + "\n";
            }
            case "AFTER_SALES_UPDATED" -> {
                String typeLabel = "CANCEL".equals(data.path("type").asText()) ? "hủy đơn" : "trả hàng";
                String status = data.path("status").asText();
                String note = data.path("note").asText("");
                String refundAmount = data.path("refundAmount").asText("");
                String statusLabel = switch (status) {
                    case "APPROVED" -> "Đã duyệt yêu cầu " + typeLabel;
                    case "COMPLETED" -> "Đã hoàn tất xử lý " + typeLabel;
                    case "REJECTED" -> "Đã từ chối yêu cầu " + typeLabel;
                    default -> status;
                };
                yield "Xin chào " + name + ",\n\nYêu cầu " + typeLabel + " #" + data.path("requestId").asText()
                        + " của đơn " + data.path("orderCode").asText()
                        + ": " + statusLabel + "."
                        + ("COMPLETED".equals(status) && !refundAmount.isBlank() && !"0".equals(refundAmount)
                            ? "\nSố tiền chờ hoàn: " + refundAmount + " VND."
                            : "")
                        + (note.isBlank() ? "" : "\nGhi chú: " + note) + "\n";
            }
            case "ORDER_CONFIRMATION", "ORDER_CREATED" -> "Xin chào " + name + ",\n\nĐơn " +
                    data.path("orderCode").asText() + " đã được ghi nhận. Tổng: " +
                    data.path("totalAmount").asText() + " VND.\n";
            case "RESET_PASSWORD", "CHANGE_EMAIL" ->
                    "Xin chào " + name + ",\n\nMở liên kết sau để hoàn tất yêu cầu của bạn:\n" +
                            cipher.decrypt(data.path("encryptedLink").asText()) +
                            "\n\nNếu bạn không yêu cầu thao tác này, hãy bỏ qua email.\n";
            default -> throw new IllegalArgumentException("Unknown email template");
        };
    }
}
