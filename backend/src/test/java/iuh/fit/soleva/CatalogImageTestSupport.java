package iuh.fit.soleva;

import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.ProductImageRepository;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.springframework.mock.web.MockMultipartFile;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;

final class CatalogImageTestSupport {
    private CatalogImageTestSupport() {}
    static byte[] pixels(String format) {
        try {
            var output = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB), format, output);
            return output.toByteArray();
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
    }
    // Fixture N02–N04 giữ productVersion cũ. Test N05–N08 upload qua API/service thật.
    static void primary(Product product, ProductImageRepository images, CatalogImageStorage storage) {
        var stored = storage.store(new MockMultipartFile("file", "shoe.png", "image/png", pixels("png")));
        var image = new ProductImage();
        image.setProduct(product); image.setStorageKey(stored.key()); image.setContentType(stored.contentType());
        image.setByteSize(stored.byteSize()); image.setWidth(stored.width()); image.setHeight(stored.height());
        image.setPrimaryImage(true);
        images.saveAndFlush(image);
    }
}
