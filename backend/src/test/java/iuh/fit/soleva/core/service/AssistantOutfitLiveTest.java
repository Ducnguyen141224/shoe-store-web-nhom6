package iuh.fit.soleva.core.service;

import iuh.fit.soleva.infrastructure.config.AiConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.infrastructure.storage.AssistantOutfitImageStorage;
import org.springframework.mock.web.MockMultipartFile;
import java.math.BigDecimal;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.client.RestClient;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@EnabledIfSystemProperty(named = "soleva.ai.outfit.live", matches = "true")
@Timeout(value = 180, unit = TimeUnit.SECONDS)
class AssistantOutfitLiveTest {
    @TempDir Path temp;
    static ChatClient client() throws Exception {
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("src/main/resources/application-local.properties"), StandardCharsets.UTF_8)) { properties.load(reader); }
        var env = new StandardEnvironment();
        var config = new AiConfig();
        var http = RestClient.builder(); config.aiHttpClientCustomizer().customize(http);
        var api = OpenAiApi.builder().baseUrl(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.base-url")))
                .apiKey(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.api-key")))
                .completionsPath(properties.getProperty("spring.ai.openai.chat.completions-path", "/v1/chat/completions"))
                .restClientBuilder(http).build();
        var model = OpenAiChatModel.builder().openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(env.resolvePlaceholders(properties.getProperty("spring.ai.openai.chat.options.model"))).build()).build();
        return config.assistantChatClient(model);
    }

    static byte[] outfitImage() throws Exception {
        var picture = new BufferedImage(300, 420, BufferedImage.TYPE_INT_RGB);
        var g = picture.createGraphics();
        g.setColor(new Color(235, 235, 235)); g.fillRect(0, 0, 300, 420);
        g.setColor(new Color(220, 30, 35));
        g.fill(new Polygon(new int[]{105, 65, 30, 70, 95, 95, 205, 205, 230, 270, 235, 195},
                new int[]{30, 50, 115, 140, 110, 210, 210, 110, 140, 115, 50, 30}, 12));
        g.setColor(new Color(235, 235, 235)); g.fillOval(125, 15, 50, 35);
        g.setColor(new Color(25, 75, 180));
        g.fill(new Polygon(new int[]{95, 205, 215, 165, 150, 135, 85}, new int[]{230, 230, 390, 390, 280, 390, 390}, 7));
        g.dispose();
        var out = new ByteArrayOutputStream(); ImageIO.write(picture, "png", out); return out.toByteArray();
    }

    @Test void configuredModelActuallyReadsTheUploadedImage() throws Exception {
        var message = UserMessage.builder().text("Mô tả ngắn màu áo và màu quần trong ảnh. Nếu không nhận được ảnh, nói rõ không nhận được ảnh.")
                .media(new Media(MimeTypeUtils.IMAGE_PNG, new ByteArrayResource(outfitImage()))).build();
        String reply = client().prompt().system("Bạn nhận diện trang phục trong ảnh, trả lời tiếng Việt dựa trên ảnh thực tế.")
                .messages(List.of(message)).call().content();
        Files.writeString(Path.of("target/outfit-vision-probe.txt"), reply, StandardCharsets.UTF_8);
        assertThat(reply).containsIgnoringCase("đỏ").containsIgnoringCase("xanh");
    }

    @Test void realModelStylesTextAndPhotoOutfitsAndRespectsANewBudget() throws Exception {
        var retrieval = mock(AssistantRetrievalService.class);
        var catalog = mock(AssistantCatalogReader.class);
        var images = new AssistantOutfitImageStorage(temp.toString());
        var products = List.of(shoe(1, "Canvas White", "790000", "Trắng"), shoe(2, "Court Black", "990000", "Đen"), shoe(3, "Sport Red", "1590000", "Đỏ"));
        when(retrieval.retrieveOutfit(anyString(), any())).thenReturn(new AssistantRetrievalService.Retrieval("MATCHED", products.stream().map(AssistantComparison.Product::card).toList()));
        when(catalog.comparisonProducts(anyList())).thenReturn(products);
        var service = new AssistantOutfitService(client(), new ObjectMapper(), retrieval, catalog, images);
        var text = service.advise("Phối đồ áo thun trắng quần jean xanh, đi học, ngân sách dưới 1 triệu, size 39, phong cách nào cũng được", null, 7, List.of(), null);
        assertThat(text.questions()).isEmpty();
        assertThat(text.needs().color()).isNull();
        assertThat(text.suggestions()).isNotEmpty().allSatisfy(s -> assertThat(s.product().price()).isLessThanOrEqualTo(new BigDecimal("1000000")));
        var uploaded = images.store(7, new MockMultipartFile("file", "outfit.png", "image/png", outfitImage()));
        String message = "Gợi ý phối giày theo ảnh này, mình đi học, ngân sách tối đa 1 triệu, size 39";
        var photo = service.advise(message, uploaded.key(), 7, List.of(), null);
        assertThat(photo.profile().description()).containsIgnoringCase("đỏ").containsIgnoringCase("xanh");
        assertThat(photo.suggestions()).isEmpty();
        assertThat(photo.questions()).anyMatch(q -> q.contains("thanh lịch hay"));
        var elegant = service.advise("Mình thích thanh lịch", null, 7, List.of(message), photo);
        assertThat(elegant.profile()).isSameAs(photo.profile());
        assertThat(elegant.stylingPreference()).isEqualTo(AssistantOutfit.StylingPreference.ELEGANT);
        assertThat(elegant.suggestions()).isNotEmpty().allSatisfy(s -> {
            assertThat(s.product().id()).isIn(1L, 2L);
            assertThat(s.reason()).contains("thanh lịch", s.product().name());
            assertThat(s.evidence()).anySatisfy(fact -> assertThat(s.product().description()).contains(fact));
        });
        var flexible = service.advise("phong cách nào cũng được", null, 7, List.of(message, "thanh lịch"), elegant);
        var raised = service.advise("mình đổi ngân sách từ 1 triệu 5 trở lên", null, 7, List.of(message), flexible);
        assertThat(raised.profile()).isSameAs(photo.profile());
        assertThat(raised.needs().minPrice()).isEqualByComparingTo("1500000");
        assertThat(raised.needs().maxPrice()).isNull();
        assertThat(raised.suggestions()).isNotEmpty().allSatisfy(s -> assertThat(s.product().id()).isEqualTo(3L));
        var sporty = service.advise("Mình chọn thể thao", null, 7, List.of(message, "từ 1tr5 trở lên"), raised);
        assertThat(sporty.profile()).isSameAs(photo.profile());
        assertThat(sporty.stylingPreference()).isEqualTo(AssistantOutfit.StylingPreference.SPORTY);
        assertThat(sporty.suggestions()).isNotEmpty().allSatisfy(s -> assertThat(s.reason()).contains("thể thao", "kiểu dáng thể thao"));
        var range = service.advise("Mình đổi ngân sách từ 800k đến 1 triệu", null, 7, List.of(message, "từ 1tr5 trở lên"), raised);
        assertThat(range.suggestions()).isNotEmpty().allSatisfy(s -> assertThat(s.product().id()).isEqualTo(2L));
        var reduced = service.advise("Ngân sách tối đa 100 nghìn", null, 7, List.of(message), photo);
        assertThat(reduced.suggestions()).isEmpty();
        assertThat(reduced.needs().maxPrice()).isEqualByComparingTo("100000");
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(Path.of("target/outfit-live-results.json").toFile(), List.of(text, photo, elegant, flexible, raised, sporty, range, reduced));
    }

    private AssistantComparison.Product shoe(long id, String name, String price, String color) {
        String description = switch ((int) id) {
            case 1 -> "Sneaker vải canvas cổ thấp, phom tối giản dễ phối quần jean.";
            case 2 -> "Giày court cổ điển với đường nét gọn gàng cho trang phục hằng ngày.";
            default -> "Sneaker kiểu dáng thể thao với mảng màu đỏ tạo điểm nhấn.";
        };
        return new AssistantComparison.Product(id, name, "test-" + id, "Sneaker đô thị", "Canvas và cao su",
                description, "Unisex", new BigDecimal(price),
                List.of(new AssistantProduct.AvailableVariant(color, "39", 5)), List.of());
    }
}
