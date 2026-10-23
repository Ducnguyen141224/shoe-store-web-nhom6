package iuh.fit.soleva.infrastructure.mail;

import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class RegistrationOtpMailer {
    private final ObjectProvider<JavaMailSender> senders;
    private final boolean enabled;
    private final String host;
    private final String from;

    public RegistrationOtpMailer(ObjectProvider<JavaMailSender> senders,
                                 @Value("${app.mail.enabled:false}") boolean enabled,
                                 @Value("${spring.mail.host:}") String host,
                                 @Value("${app.mail.from:}") String from) {
        this.senders = senders;
        this.enabled = enabled;
        this.host = host;
        this.from = from;
    }

    public void requireReady() {
        if (!enabled || host.isBlank() || from.isBlank() || senders.getIfAvailable() == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_NOT_CONFIGURED",
                    "Chưa cấu hình email để gửi mã xác thực đăng ký.");
        }
    }

    public void send(String email, String name, String code) {
        requireReady();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("Mã xác thực đăng ký SOLEVA");
        message.setText("Xin chào " + name + ",\n\nMã xác thực đăng ký SOLEVA của bạn là: " + code +
                "\n\nMã có hiệu lực trong 10 phút. Nếu bạn không yêu cầu đăng ký, hãy bỏ qua email này.");
        try {
            senders.getObject().send(message);
        } catch (MailException error) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_DELIVERY_FAILED",
                    "Không gửi được mã xác thực. Vui lòng thử lại sau.");
        }
    }
}
