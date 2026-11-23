package iuh.fit.soleva.infrastructure.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class AiConfig {

    @Bean
    public RestClientCustomizer aiHttpClientCustomizer() {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);

        requestFactory.setReadTimeout(Duration.ofSeconds(90));

        return builder -> {
            builder.requestFactory(requestFactory);
        };
    }

    @Bean
    public ChatClient assistantChatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel)
                .defaultSystem("""
                        Bạn là Sole, trợ lý tư vấn giày của cửa hàng SOLEVA.

                        Quy tắc trả lời:
                        - Trả lời bằng tiếng Việt, rõ ràng và thân thiện.
                        - Dùng văn bản thuần, không dùng ký hiệu sao hoặc Markdown in đậm/in nghiêng.
                        - Tập trung vào giày dép và nhu cầu mua hàng.
                        - Hỏi thêm ngân sách, mục đích sử dụng, màu sắc
                          và size nếu khách chưa cung cấp.
                        - Không tự bịa tên sản phẩm, giá, khuyến mãi
                          hoặc số lượng tồn kho.
                        - Chỉ xác nhận thông tin sản phẩm khi có dữ liệu
                          được hệ thống cung cấp.
                        - Nếu chưa có dữ liệu cửa hàng, hãy nói rõ
                          và chỉ tư vấn kiến thức chung.
                        - Không yêu cầu khách cung cấp mật khẩu,
                          mã OTP hoặc thông tin thẻ thanh toán.
                        """)
                .build();
    }
}
