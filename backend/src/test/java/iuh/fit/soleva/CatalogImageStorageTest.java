package iuh.fit.soleva;

import iuh.fit.soleva.core.service.CatalogException;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32;
import static org.assertj.core.api.Assertions.*;

class CatalogImageStorageTest {
    @TempDir Path root;
    CatalogImageStorage storage;
    @BeforeEach void setup() { storage = new CatalogImageStorage(root.toString()); }
    MockMultipartFile file(String name, byte[] bytes) { return new MockMultipartFile("file", name, "text/plain", bytes); }

    @Test void acceptsPngAndJpegFromActualPixelsRegardlessOfDeclaredMime() {
        for (String ext : List.of("png", "jpg")) {
            var saved = storage.store(file("shoe." + ext, CatalogImageTestSupport.pixels(ext)));
            assertThat(saved.width()).isEqualTo(3);
            assertThat(saved.height()).isEqualTo(2);
            var result = storage.read(saved.key());
            assertThat(result.contentType()).isEqualTo(ext.equals("jpg") ? "image/jpeg" : "image/png");
            assertThat(result.bytes()).hasSize((int) saved.byteSize());
        }
    }

    @Test void decodesRealWebpAndNormalizesJpegExtension() throws Exception {
        var webp = getClass().getResourceAsStream("/seed/shoe-sample.webp").readAllBytes();
        assertThat(storage.store(file("shoe.webp", webp)).contentType()).isEqualTo("image/webp");
        assertThat(storage.store(file("shoe.JPEG", CatalogImageTestSupport.pixels("jpg"))).key()).endsWith(".jpg");
    }

    @Test void readsCategorizedImageUsingExistingPublicKeyAfterOriginalWasRemoved() throws Exception {
        String key = "00000000-0000-0000-0000-000000000001.jpg";
        String relative = "theo-danh-muc/giay-the-thao/HBW000400_nau.jpg";
        Path image = root.resolve(relative);
        Files.createDirectories(image.getParent());
        byte[] pixels = CatalogImageTestSupport.pixels("jpg");
        Files.write(image, pixels);
        Files.writeString(root.resolve(".catalog-200-images.properties"), key + "=" + relative + "\n");
        assertThat(Files.exists(root.resolve(key))).isFalse();
        assertThat(storage.read(key).bytes()).isEqualTo(pixels);
        assertThat(storage.read(key).contentType()).isEqualTo("image/jpeg");
    }

    @Test void rejectsUnsafeAliasTargetsAndMismatchedExtensions() throws Exception {
        String key = "00000000-0000-0000-0000-000000000001.jpg";
        for (String target : List.of("../secret.jpg", "theo-danh-muc/giay/../../secret.jpg",
                "C:/secret.jpg", "theo-danh-muc/giay/SHOE_den.png")) {
            Files.writeString(root.resolve(".catalog-200-images.properties"), key + "=" + target + "\n");
            assertThatThrownBy(() -> storage.read(key)).isInstanceOf(CatalogException.class);
        }
    }

    @Test void readsProductNameWithoutAccentsThroughExistingPublicKey() throws Exception {
        String key = "00000000-0000-0000-0000-000000000002.jpg";
        String relative = "theo-danh-muc/giay-the-thao/giay-the-thao-nu-bitis-hunter-aura-2-0_nau.jpg";
        Path image = root.resolve(relative);
        Files.createDirectories(image.getParent());
        byte[] pixels = CatalogImageTestSupport.pixels("jpg");
        Files.write(image, pixels);
        Files.writeString(root.resolve(".catalog-200-images.properties"), key + "=" + relative + "\n");
        assertThat(storage.read(key).bytes()).isEqualTo(pixels);
    }

    @Test void uploadsLiveInCategorizedFolderAndRollbackOnlyRemovesTheNewUpload() throws Exception {
        var saved = storage.store(file("shoe.jpg", CatalogImageTestSupport.pixels("jpg")));
        Path uploaded = root.resolve("theo-danh-muc/tai-len/" + saved.key());
        assertThat(uploaded).isRegularFile();
        assertThat(root.resolve(saved.key())).doesNotExist();
        storage.discardNewUpload(saved.key());
        assertThat(uploaded).doesNotExist();
        Path legacy = root.resolve(saved.key());
        Files.write(legacy, CatalogImageTestSupport.pixels("jpg"));
        assertThat(storage.read(saved.key()).bytes()).isEqualTo(Files.readAllBytes(legacy));
        storage.discardNewUpload(saved.key());
        assertThat(legacy).isRegularFile();
    }

    @Test void refusesSymlinkedCategoryDirectories() throws Exception {
        Path outside = Files.createTempDirectory("catalog-outside-");
        try {
            Files.createDirectories(root.resolve("theo-danh-muc"));
            try { Files.createSymbolicLink(root.resolve("theo-danh-muc/giay"), outside); }
            catch (java.io.IOException | UnsupportedOperationException ex) {
                Assumptions.assumeTrue(false, "Symlinks are unavailable on this machine");
            }
            String key = "00000000-0000-0000-0000-000000000001.jpg";
            Files.writeString(root.resolve(".catalog-200-images.properties"), key + "=theo-danh-muc/giay/SHOE_den.jpg\n");
            assertThatThrownBy(() -> storage.read(key)).isInstanceOf(CatalogException.class);
        } finally { Files.deleteIfExists(outside); }
    }

    @Test void rejectsSpoofedContentAndWrongExtension() {
        assertThatThrownBy(() -> storage.store(file("shoe.png", "not an image".getBytes()))).isInstanceOf(CatalogException.class);
        assertThatThrownBy(() -> storage.store(file("shoe.jpg", CatalogImageTestSupport.pixels("png")))).hasMessageContaining("khớp");
        assertThatThrownBy(() -> storage.store(file("shoe.svg", CatalogImageTestSupport.pixels("png")))).isInstanceOf(CatalogException.class);
    }

    @Test void rejectsPathsAndControlCharactersAndNeverReadsArbitraryFiles() throws Exception {
        for (String name : List.of("../shoe.png", "a\\shoe.png", "C:shoe.png", "shoe\n.png")) {
            assertThatThrownBy(() -> storage.store(file(name, CatalogImageTestSupport.pixels("png")))).isInstanceOf(CatalogException.class);
        }
        Files.writeString(root.resolve("secret.txt"), "private");
        for (String key : List.of("../secret.txt", "secret.txt", "C:secret.png", "00000000-0000-0000-0000-000000000000.png")) {
            assertThatThrownBy(() -> storage.read(key)).isInstanceOf(CatalogException.class);
        }
    }

    @Test void rejectsFilesLargerThan8MbAndEmptyFiles() {
        assertThatThrownBy(() -> storage.store(file("large.png", new byte[CatalogImageStorage.MAX_BYTES + 1])))
                .isInstanceOfSatisfying(CatalogException.class, e -> assertThat(e.getStatus()).isEqualTo(413));
        assertThatThrownBy(() -> storage.store(file("empty.png", new byte[0]))).isInstanceOf(CatalogException.class);
    }

    @Test void rejectsTruncatedPngJpegAndWebp() throws Exception {
        for (String ext : List.of("png", "jpg", "webp")) {
            byte[] bytes = ext.equals("webp") ? getClass().getResourceAsStream("/seed/shoe-sample.webp").readAllBytes() : CatalogImageTestSupport.pixels(ext);
            assertThatThrownBy(() -> storage.store(file("shoe." + ext, Arrays.copyOf(bytes, bytes.length - 10))))
                    .isInstanceOf(CatalogException.class);
        }
    }

    @Test void rejectsPixelBombBeforeDecoding() {
        byte[] bytes = CatalogImageTestSupport.pixels("png");
        java.nio.ByteBuffer.wrap(bytes).putInt(16, 100_000).putInt(20, 1000);
        var crc = new CRC32(); crc.update(bytes, 12, 17);
        java.nio.ByteBuffer.wrap(bytes).putInt(29, (int) crc.getValue());
        assertThatThrownBy(() -> storage.store(file("bomb.png", bytes))).hasMessageContaining("25 triệu");
    }
}
