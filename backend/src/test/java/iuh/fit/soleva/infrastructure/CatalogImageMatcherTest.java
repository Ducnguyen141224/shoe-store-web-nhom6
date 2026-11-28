package iuh.fit.soleva.infrastructure;

import iuh.fit.soleva.core.entity.Category;
import iuh.fit.soleva.core.entity.Color;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.entity.ProductImage;
import iuh.fit.soleva.core.repository.ProductImageRepository;
import iuh.fit.soleva.infrastructure.ai.CatalogImageMatcher;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.GeneralPath;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CatalogImageMatcherTest {
    @TempDir Path dir;
    CatalogImageStorage storage;
    ProductImageRepository imageRepo;
    CatalogImageMatcher matcher;

    @BeforeEach
    void setup() {
        storage = new CatalogImageStorage(dir.toString());
        imageRepo = mock(ProductImageRepository.class);
        matcher = new CatalogImageMatcher(imageRepo, storage);
    }

    @Test
    void matchesExactBytesAndResizedPaddedScreenshotToExactColorway() throws Exception {
        byte[] brownSneakerPng = renderSneaker(240, 180, new java.awt.Color(135, 78, 42), new java.awt.Color(235, 232, 225), 0, "png");
        byte[] blackSneakerPng = renderSneaker(240, 180, new java.awt.Color(25, 25, 28), new java.awt.Color(240, 240, 240), 0, "png");
        byte[] pinkSandalPng = renderSandal(240, 180, new java.awt.Color(225, 120, 155), "png");

        ProductImage brownImg = storeProductImage(101L, "Biti's Hunter Aura 2.0", "Nâu", brownSneakerPng, "png");
        ProductImage blackImg = storeProductImage(101L, "Biti's Hunter Aura 2.0", "Đen", blackSneakerPng, "png");
        ProductImage sandalImg = storeProductImage(202L, "Sandal Nữ Biti's", "Hồng", pinkSandalPng, "png");
        when(imageRepo.findAllForVisibleProducts()).thenReturn(List.of(brownImg, blackImg, sandalImg));

        // 1. Exact bytes -> 100% deterministic match
        var exactValidated = storage.validateSearchImage(new MockMultipartFile("image", "copy.png", "image/png", brownSneakerPng));
        var exactResult = matcher.findExactShopMatch(exactValidated);
        assertThat(exactResult).isPresent();
        assertThat(exactResult.get().exactBytes()).isTrue();
        assertThat(exactResult.get().productIds()).containsExactly(101L);
        assertThat(exactResult.get().colorName()).isEqualTo("Nâu");

        // 2. Screenshot simulation: extra white margin + resized + re-encoded as JPEG -> still matches Nâu (NOT Đen!)
        byte[] paddedResizedJpg = renderSneaker(180, 140, new java.awt.Color(135, 78, 42), new java.awt.Color(235, 232, 225), 32, "jpg");
        var screenshotValidated = storage.validateSearchImage(new MockMultipartFile("image", "screenshot.jpg", "image/jpeg", paddedResizedJpg));
        var screenshotResult = matcher.findExactShopMatch(screenshotValidated);
        assertThat(screenshotResult).isPresent();
        assertThat(screenshotResult.get().productIds()).containsExactly(101L);
        assertThat(screenshotResult.get().colorName()).isEqualTo("Nâu");
    }

    @Test
    void doesNotFalselyClaimExactShopMatchForDifferentExternalShoe() throws Exception {
        byte[] brownSneakerPng = renderSneaker(240, 180, new java.awt.Color(135, 78, 42), new java.awt.Color(235, 232, 225), 0, "png");
        ProductImage brownImg = storeProductImage(101L, "Biti's Hunter Aura 2.0", "Nâu", brownSneakerPng, "png");
        when(imageRepo.findAllForVisibleProducts()).thenReturn(List.of(brownImg));

        byte[] externalBlueBoot = renderHighBoot(240, 220, new java.awt.Color(30, 85, 190), "jpg");
        var externalValidated = storage.validateSearchImage(new MockMultipartFile("image", "external.jpg", "image/jpeg", externalBlueBoot));
        assertThat(matcher.findExactShopMatch(externalValidated)).isEmpty();
        assertThat(matcher.visualSimilarityByProduct(externalValidated)).containsKey(101L);
    }

    @Test
    void matchesWhiteSneakerScreenshottedFromHomePageCardWithTintedBgAndSwatches() throws Exception {
        byte[] hunterCoreWhite = renderSneaker(280, 240, new java.awt.Color(238, 240, 244), new java.awt.Color(225, 228, 233), 20, "jpg");
        byte[] otherWhiteTennis = renderFlatCourtSneaker(280, 240, new java.awt.Color(240, 240, 242), "jpg");

        ProductImage coreImg = storeProductImage(210L, "Giày Thể Thao Biti's Hunter Core Nam HSM010100", "Trắng", hunterCoreWhite, "jpg");
        ProductImage tennisImg = storeProductImage(215L, "Giày Pickleball - Tennis Nữ Biti's Hunter Vector HSW015700", "Trắng", otherWhiteTennis, "jpg");
        when(imageRepo.findAllForVisibleProducts()).thenReturn(List.of(coreImg, tennisImg));

        // Simulate exact HomePage sv-product-card screenshot: white outer card, #F2F1EC inner box with mix-blend-multiply,
        // "GIAY THE THAO" text at top-left, and white bottom footer with black/white swatch dots + "Nam"
        BufferedImage orig = ImageIO.read(new java.io.ByteArrayInputStream(hunterCoreWhite));
        int cardW = 240, cardH = 265, boxX = 8, boxY = 8, boxW = 224, boxH = 210;
        BufferedImage card = new BufferedImage(cardW, cardH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = card.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, cardW, cardH);

        BufferedImage scaled = new BufferedImage(boxW, boxH, BufferedImage.TYPE_INT_RGB);
        Graphics2D gs = scaled.createGraphics();
        gs.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        gs.drawImage(orig, 0, 0, boxW, boxH, null);
        gs.dispose();
        for (int y = 0; y < boxH; y++) {
            for (int x = 0; x < boxW; x++) {
                int p = scaled.getRGB(x, y);
                int r = (((p >> 16) & 255) * 242) / 255;
                int gr = (((p >> 8) & 255) * 241) / 255;
                int b = ((p & 255) * 236) / 255;
                card.setRGB(boxX + x, boxY + y, (r << 16) | (gr << 8) | b);
            }
        }
        g.setColor(new java.awt.Color(90, 90, 90));
        g.fillRect(boxX + 12, boxY + 12, 58, 6); // "GIAY THE THAO" header text simulation
        g.setColor(java.awt.Color.BLACK);
        g.fillOval(26, boxY + boxH + 14, 12, 12); // black color swatch dot in footer
        g.setColor(new java.awt.Color(120, 120, 120));
        g.fillRect(46, boxY + boxH + 17, 24, 6); // "Nam" label
        g.dispose();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(card, "png", out);
        var cardValidated = storage.validateSearchImage(new MockMultipartFile("image", "snip.png", "image/png", out.toByteArray()));
        var match = matcher.findExactShopMatch(cardValidated);
        assertThat(match).isPresent();
        assertThat(match.get().productIds()).containsExactly(210L);
        assertThat(match.get().colorName()).isEqualTo("Trắng");
    }

    private static byte[] renderFlatCourtSneaker(int w, int h, java.awt.Color color, String format) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setColor(color);
        g.fillRoundRect((int) (w * 0.14), (int) (h * 0.54), (int) (w * 0.72), (int) (h * 0.22), 20, 20);
        g.setColor(new java.awt.Color(200, 202, 206));
        g.fillRect((int) (w * 0.12), (int) (h * 0.72), (int) (w * 0.76), (int) (h * 0.09));
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private ProductImage storeProductImage(long productId, String productName, String colorName, byte[] bytes, String ext) {
        var stored = storage.store(new MockMultipartFile("file", "img." + ext, "image/" + ext, bytes));
        Category cat = new Category();
        cat.setActive(true);
        Product product = new Product();
        product.setId(productId);
        product.setName(productName);
        product.setCategory(cat);
        product.setLifecycleStatus(Product.LifecycleStatus.ACTIVE);
        Color color = new Color();
        color.setName(colorName);
        color.setActive(true);

        ProductImage img = new ProductImage();
        img.setProduct(product);
        img.setColor(color);
        img.setMediaKind("FILE");
        img.setStorageKey(stored.key());
        img.setByteSize(stored.byteSize());
        img.setContentType(stored.contentType());
        img.setWidth(stored.width());
        img.setHeight(stored.height());
        return img;
    }

    static byte[] renderSneaker(int innerW, int innerH, java.awt.Color upper, java.awt.Color sole, int margin, String format) throws IOException {
        int w = innerW + margin * 2;
        int h = innerH + margin * 2;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, w, h);

        g.translate(margin, margin);
        GeneralPath body = new GeneralPath();
        body.moveTo(innerW * 0.12, innerH * 0.68);
        body.curveTo(innerW * 0.14, innerH * 0.42, innerW * 0.34, innerH * 0.32, innerW * 0.48, innerH * 0.28);
        body.lineTo(innerW * 0.62, innerH * 0.46);
        body.curveTo(innerW * 0.78, innerH * 0.50, innerW * 0.88, innerH * 0.56, innerW * 0.90, innerH * 0.68);
        body.closePath();
        g.setColor(upper);
        g.fill(body);

        g.setColor(sole);
        g.fillRoundRect((int) (innerW * 0.10), (int) (innerH * 0.66), (int) (innerW * 0.82), (int) (innerH * 0.14), 14, 14);
        g.setColor(upper.darker());
        g.setStroke(new BasicStroke(Math.max(2f, innerW * 0.02f)));
        g.drawLine((int) (innerW * 0.28), (int) (innerH * 0.56), (int) (innerW * 0.64), (int) (innerH * 0.62));
        g.dispose();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private static byte[] renderSandal(int w, int h, java.awt.Color strap, String format) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setColor(new java.awt.Color(60, 50, 45));
        g.fillRoundRect((int) (w * 0.12), (int) (h * 0.72), (int) (w * 0.76), (int) (h * 0.10), 10, 10);
        g.setColor(strap);
        g.fillRect((int) (w * 0.22), (int) (h * 0.50), (int) (w * 0.12), (int) (h * 0.24));
        g.fillRect((int) (w * 0.58), (int) (h * 0.54), (int) (w * 0.14), (int) (h * 0.20));
        g.fillRect((int) (w * 0.20), (int) (h * 0.48), (int) (w * 0.48), (int) (h * 0.08));
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private static byte[] renderHighBoot(int w, int h, java.awt.Color bootColor, String format) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setColor(bootColor);
        g.fillRect((int) (w * 0.22), (int) (h * 0.14), (int) (w * 0.30), (int) (h * 0.62));
        g.fillRoundRect((int) (w * 0.22), (int) (h * 0.56), (int) (w * 0.62), (int) (h * 0.22), 18, 18);
        g.setColor(java.awt.Color.BLACK);
        g.fillRect((int) (w * 0.20), (int) (h * 0.76), (int) (w * 0.66), (int) (h * 0.10));
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }
}
