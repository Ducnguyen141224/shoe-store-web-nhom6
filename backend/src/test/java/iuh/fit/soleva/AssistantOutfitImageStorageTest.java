package iuh.fit.soleva;

import iuh.fit.soleva.core.service.CatalogException;
import iuh.fit.soleva.infrastructure.storage.AssistantOutfitImageStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.*;

class AssistantOutfitImageStorageTest {
    @TempDir Path root;
    @Test void photosAreOwnerBoundAndVisionReceivesResizedPngPixels() throws Exception {
        var source = new BufferedImage(2000, 1000, BufferedImage.TYPE_INT_RGB);
        var out = new ByteArrayOutputStream(); ImageIO.write(source, "png", out);
        var storage = new AssistantOutfitImageStorage(root.toString());
        var image = storage.store(7, new MockMultipartFile("file", "outfit.png", "image/png", out.toByteArray()));
        assertThat(storage.read(7, image.key()).bytes()).isEqualTo(out.toByteArray());
        assertThatThrownBy(() -> storage.read(8, image.key())).isInstanceOf(CatalogException.class);
        assertThatThrownBy(() -> storage.read(7, "../../secret.png")).isInstanceOf(CatalogException.class);
        var normalized = ImageIO.read(new ByteArrayInputStream(storage.visionPng(7, image.key())));
        assertThat(normalized.getWidth()).isEqualTo(1280); assertThat(normalized.getHeight()).isEqualTo(640);
    }
    @Test void disguisedNonImagesAreRejected() {
        var storage = new AssistantOutfitImageStorage(root.toString());
        assertThatThrownBy(() -> storage.store(7, new MockMultipartFile("file", "outfit.png", "image/png", "not image".getBytes())))
                .isInstanceOf(CatalogException.class);
    }
}
