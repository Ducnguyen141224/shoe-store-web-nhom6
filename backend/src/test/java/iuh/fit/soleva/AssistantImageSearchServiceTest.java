package iuh.fit.soleva;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.model.AssistantConversation;
import iuh.fit.soleva.core.repository.AssistantMemoryRepository;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.ai.AssistantImageAnalyzer;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AssistantImageSearchServiceTest {
    @TempDir Path directory;
    final AssistantImageAnalyzer analyzer = mock(AssistantImageAnalyzer.class);
    final AssistantRetrievalService retrieval = mock(AssistantRetrievalService.class);
    final AssistantMemoryRepository memory = mock(AssistantMemoryRepository.class);
    AssistantImageSearchService service;

    @BeforeEach void setup() {
        service = new AssistantImageSearchService(new CatalogImageStorage(directory.toString()), analyzer, retrieval, memory);
        when(memory.load(7L, false)).thenReturn(new AssistantMemoryRepository.Snapshot(3, AssistantConversation.empty()));
        when(analyzer.describe(any())).thenReturn(new AssistantImageAnalyzer.Description(true, "Sneaker trắng đế thấp"));
        when(retrieval.retrieve(anyString(), any())).thenReturn(new AssistantRetrievalService.Retrieval("MATCHED", products()));
    }

    List<AssistantProduct> products() {
        return List.of(new AssistantProduct(5L, "Sneaker thật", "sneaker-that", new BigDecimal("500000"),
                List.of(new AssistantProduct.AvailableVariant("Trắng", "42", 3))));
    }
    MockMultipartFile image() {
        // Actual decoded bytes decide the media type, not this deliberately incorrect MIME header.
        return new MockMultipartFile("image", "shoe.png", "text/plain", CatalogImageTestSupport.pixels("png"));
    }

    @Test void imageOnlySearchKeepsRealProductsInTrustedHistoryWithoutSavingImageFiles() throws Exception {
        var result = service.search(new AssistantImageSearchRequest(image(), null, 3L), 7L);
        assertThat(result.products()).isEqualTo(products());
        assertThat(result.retrievalStatus()).isEqualTo("MATCHED");
        assertThat(result.reply()).contains("tương tự", "chưa phải xác nhận đúng mẫu");
        assertThat(result.revision()).isEqualTo(4);
        verify(analyzer).describe(argThat(image -> image.contentType().equals("image/png")));
        verify(memory).save(eq(7L), eq(3L), argThat(state -> state.latestProducts().equals(products())
                && state.messages().getFirst().content().contains("Đặc điểm trong ảnh: Sneaker trắng đế thấp")
                && state.messages().getLast().products().equals(products())));
        try (var files = Files.list(directory)) { assertThat(files).isEmpty(); }
    }

    @Test void onlyCaptionImposesHardConstraintsRatherThanModelGuesses() {
        when(analyzer.describe(any())).thenReturn(new AssistantImageAnalyzer.Description(true, "Giày nữ màu đỏ size 35 dưới 10 nghìn"));
        service.search(new AssistantImageSearchRequest(image(), "size 42 dưới 1 triệu màu trắng", 3L), 7L);
        verify(retrieval).retrieve(contains("size 42 dưới 1 triệu màu trắng"), argThat(constraints ->
                constraints.size().equals("42") && constraints.maxPrice().compareTo(new BigDecimal("1000000")) == 0
                        && constraints.color().equals("trang") && constraints.gender() == null));
    }

    @Test void nonFootwearImageClearsOldResultsAndOrderDraftAndDoesNotSearch() {
        var proposal = new AssistantCartProposal(5L, 8L, "Giày cũ", "Trắng", "42", 1, BigDecimal.TEN);
        var old = new AssistantConversation(List.of(), products(), new AssistantOrderSelection("old", proposal), "draft");
        when(memory.load(7L, false)).thenReturn(new AssistantMemoryRepository.Snapshot(3, old));
        when(analyzer.describe(any())).thenReturn(new AssistantImageAnalyzer.Description(false, ""));
        var answer = service.search(new AssistantImageSearchRequest(image(), "", 3L), 7L);
        assertThat(answer.products()).isEmpty();
        assertThat(answer.reply()).contains("chưa nhận diện");
        assertThat(answer.activeOrderSelectionId()).isNull();
        verifyNoInteractions(retrieval);
        verify(memory).save(eq(7L), eq(3L), argThat(state -> state.latestProducts().isEmpty()
                && state.orderSelection() == null && state.pendingDraftId() == null));
    }

    @Test void unavailableDisabledAndNoMatchHaveDifferentHonestReplies() {
        for (String status : List.of("UNAVAILABLE", "DISABLED", "NO_MATCH")) {
            when(retrieval.retrieve(anyString(), any())).thenReturn(new AssistantRetrievalService.Retrieval(status, List.of()));
            var answer = service.search(new AssistantImageSearchRequest(image(), "", 3L), 7L);
            assertThat(answer.retrievalStatus()).isEqualTo(status);
            assertThat(answer.products()).isEmpty();
            assertThat(answer.reply()).contains(switch (status) {
                case "UNAVAILABLE" -> "chưa kết nối";
                case "DISABLED" -> "chưa được bật";
                default -> "Chưa tìm được";
            });
        }
    }

    @Test void spoofedEmptyAndOversizedImagesNeverReachAiOrUpdateMemory() {
        for (var file : List.of(
                new MockMultipartFile("image", "fake.png", "image/png", "not pixels".getBytes()),
                new MockMultipartFile("image", "empty.png", "image/png", new byte[0]),
                new MockMultipartFile("image", "large.png", "image/png", new byte[CatalogImageStorage.MAX_BYTES + 1]))) {
            assertThatThrownBy(() -> service.search(new AssistantImageSearchRequest(file, "", 3L), 7L))
                    .isInstanceOf(CatalogException.class);
        }
        verifyNoInteractions(analyzer, retrieval);
        verify(memory, never()).save(anyLong(), anyLong(), any());
    }

    @Test void staleRevisionDoesNotSpendAnAiCallOrSaveAResult() {
        assertThatThrownBy(() -> service.search(new AssistantImageSearchRequest(image(), "", 2L), 7L))
                .isInstanceOf(OrderConflictException.class);
        verifyNoInteractions(analyzer, retrieval);
        verify(memory, never()).save(anyLong(), anyLong(), any());
    }

    @Test void analysisFailureLeavesConversationUnchangedForRetry() {
        when(analyzer.describe(any())).thenThrow(new CatalogException(503, "IMAGE_ANALYSIS_UNAVAILABLE", "offline"));
        assertThatThrownBy(() -> service.search(new AssistantImageSearchRequest(image(), "", 3L), 7L))
                .isInstanceOf(CatalogException.class);
        verifyNoInteractions(retrieval);
        verify(memory, never()).save(anyLong(), anyLong(), any());
    }

    @Test void realWorldSmartphoneJpegAndMismatchedWebExtensionsAreAccepted() throws Exception {
        byte[] jpeg = CatalogImageTestSupport.pixels("jpg");
        byte[] paddedJpeg = new byte[jpeg.length + 12];
        System.arraycopy(jpeg, 0, paddedJpeg, 0, jpeg.length);
        paddedJpeg[jpeg.length] = 0x4D;
        paddedJpeg[jpeg.length + 1] = 0x50;
        service.search(new AssistantImageSearchRequest(
                new MockMultipartFile("image", "photo.jfif", "image/jpeg", paddedJpeg), "", 3L), 7L);
        verify(analyzer).describe(argThat(img -> img.contentType().equals("image/jpeg")));

        byte[] webp = getClass().getResourceAsStream("/seed/shoe-sample.webp").readAllBytes();
        service.search(new AssistantImageSearchRequest(
                new MockMultipartFile("image", "downloaded-shoe.jpg", "image/jpeg", webp), "", 3L), 7L);
        verify(analyzer).describe(argThat(img -> img.contentType().equals("image/webp")));
    }

    @Test void truncatedJpegIsRejectedAndEmptyCaptionDoesNotPolluteVectorQuery() {
        byte[] jpeg = CatalogImageTestSupport.pixels("jpg");
        byte[] truncated = java.util.Arrays.copyOf(jpeg, jpeg.length - 4);
        assertThatThrownBy(() -> service.search(new AssistantImageSearchRequest(
                new MockMultipartFile("image", "broken.jpg", "image/jpeg", truncated), "", 3L), 7L))
                .isInstanceOf(CatalogException.class);
        verifyNoInteractions(analyzer);

        service.search(new AssistantImageSearchRequest(image(), "   ", 3L), 7L);
        verify(retrieval).retrieve(argThat(q -> q.contains("Sneaker trắng đế thấp") && !q.contains("Yêu cầu của khách:")), any());
    }

    @Test void shopProductImageMatches100PercentWithoutCallingExternalVisionAi() {
        var matcher = mock(iuh.fit.soleva.infrastructure.ai.CatalogImageMatcher.class);
        var catalog = mock(AssistantCatalogReader.class);
        var fullService = new AssistantImageSearchService(
                new CatalogImageStorage(directory.toString()), analyzer, retrieval, memory, matcher, catalog);

        var matchedProduct = new AssistantProduct(88L, "Biti's Hunter Aura 2.0", "bitis-hunter-aura", new BigDecimal("825000"),
                List.of(new AssistantProduct.AvailableVariant("Nâu", "38", 5),
                        new AssistantProduct.AvailableVariant("Đen", "38", 4)));
        when(matcher.findExactShopMatch(any())).thenReturn(java.util.Optional.of(
                new iuh.fit.soleva.infrastructure.ai.CatalogImageMatcher.ShopImageMatch(
                        List.of(88L), "Biti's Hunter Aura 2.0", "Nâu", 1.0, true)));
        when(catalog.currentProductsPrioritizingColor(eq(List.of(88L)), any(), eq("Nâu"), eq(4)))
                .thenReturn(List.of(matchedProduct));

        var answer = fullService.search(new AssistantImageSearchRequest(image(), "", 3L), 7L);
        assertThat(answer.retrievalStatus()).isEqualTo("MATCHED");
        assertThat(answer.products()).containsExactly(matchedProduct);
        assertThat(answer.reply()).contains("khớp 100%", "Biti's Hunter Aura 2.0", "phối màu Nâu");
        verifyNoInteractions(analyzer, retrieval);
    }

    @Test void visuallySimilarImageDoesNotClaimHundredPercentIdentity() {
        var matcher = mock(iuh.fit.soleva.infrastructure.ai.CatalogImageMatcher.class);
        var catalog = mock(AssistantCatalogReader.class);
        var fullService = new AssistantImageSearchService(
                new CatalogImageStorage(directory.toString()), analyzer, retrieval, memory, matcher, catalog);
        var product = new AssistantProduct(88L, "Hunter Aura", "hunter-aura", new BigDecimal("825000"),
                List.of(new AssistantProduct.AvailableVariant("Nâu", "38", 5)));
        when(matcher.findExactShopMatch(any())).thenReturn(java.util.Optional.of(
                new iuh.fit.soleva.infrastructure.ai.CatalogImageMatcher.ShopImageMatch(List.of(88L), "Hunter Aura", "Nâu", 0.93, false)));
        when(catalog.currentProductsPrioritizingColor(eq(List.of(88L)), any(), eq("Nâu"), eq(4))).thenReturn(List.of(product));
        var answer = fullService.search(new AssistantImageSearchRequest(image(), "", 3L), 7L);
        assertThat(answer.products()).containsExactly(product);
        assertThat(answer.reply()).contains("tương đồng cao").doesNotContain("100%");
        verifyNoInteractions(analyzer, retrieval);
    }

    @Test void shopProductImageWithoutRequestedSizeExplainsAndFallsBackToClosestSimilar() {
        var matcher = mock(iuh.fit.soleva.infrastructure.ai.CatalogImageMatcher.class);
        var catalog = mock(AssistantCatalogReader.class);
        var fullService = new AssistantImageSearchService(
                new CatalogImageStorage(directory.toString()), analyzer, retrieval, memory, matcher, catalog);

        when(matcher.findExactShopMatch(any())).thenReturn(java.util.Optional.of(
                new iuh.fit.soleva.infrastructure.ai.CatalogImageMatcher.ShopImageMatch(
                        List.of(88L), "Biti's Hunter Aura 2.0", "Nâu", 0.96, false)));
        when(catalog.currentProductsPrioritizingColor(eq(List.of(88L)), any(), eq("Nâu"), eq(4)))
                .thenReturn(List.of());
        when(matcher.visualSimilarityByProduct(any())).thenReturn(java.util.Map.of());
        when(retrieval.retrieveClosestForImage(anyString(), any(), any(), any()))
                .thenReturn(new AssistantRetrievalService.Retrieval("MATCHED", products()));

        var answer = fullService.search(new AssistantImageSearchRequest(image(), "size 44", 3L), 7L);
        assertThat(answer.retrievalStatus()).isEqualTo("MATCHED");
        assertThat(answer.products()).isEqualTo(products());
        assertThat(answer.reply()).contains("Biti's Hunter Aura 2.0", "size 44", "gần giống nhất");
    }
}
