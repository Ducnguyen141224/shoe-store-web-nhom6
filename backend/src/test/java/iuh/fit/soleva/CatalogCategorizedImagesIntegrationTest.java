package iuh.fit.soleva;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

/** Checks the installed files against the published catalog before removing duplicates. */
@EnabledIfSystemProperty(named = "catalog.verify-root", matches = ".+")
class CatalogCategorizedImagesIntegrationTest {
    @Test void servesEveryCatalogImageThroughItsExistingPublicKeyFromCategorizedFiles() throws Exception {
        Path root = Path.of(System.getProperty("catalog.verify-root"));
        var storage = new CatalogImageStorage(root.toString());
        var manifest = new ObjectMapper().readTree(Path.of("../output/catalog-200/catalog.json").toFile());
        int count = 0;
        for (var product : manifest.path("products")) {
            for (var color : product.path("colorways")) {
                var image = color.path("image");
                String key = image.path("key").asText();
                assertThat(root.resolve(key)).doesNotExist();
                var result = storage.read(key);
                assertThat(result.contentType()).isEqualTo(image.path("contentType").asText());
                assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(result.bytes())))
                        .as("%s - %s", product.path("model").asText(), color.path("color").asText())
                        .isEqualTo(image.path("sha256").asText());
                count++;
            }
        }
        assertThat(count).isEqualTo(393);
        try (var files = Files.list(root)) {
            assertThat(files.filter(path -> path.toString().matches(".*\\.(jpg|png|webp)$")).count()).isZero();
        }
    }
}
