package iuh.fit.soleva.infrastructure.config;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.dto.ProductVariantDtos.*;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.nio.file.Files;
import java.math.BigDecimal;
import java.util.List;

/** Chỉ bật rõ ràng trong dev. Dữ liệu mẫu cũng đi qua service thật, đặc biệt khởi tạo tồn kho. */
@Component @Profile("dev") @RequiredArgsConstructor
@ConditionalOnProperty(name = "app.catalog-demo.enabled", havingValue = "true")
public class CatalogDemoSeed implements ApplicationRunner {
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final ColorRepository colors;
    private final SizeRepository sizes;
    private final CategoryService categoryService;
    private final ProductService productService;
    private final ProductVariantService variants;
    private final ProductImageService images;

    @Override @Transactional
    public void run(ApplicationArguments args) throws IOException {
        Long categoryId = categories.findByCodeIgnoreCase("DEMO-N08").map(c -> c.getId())
                .orElseGet(() -> categoryService.create(new CategoryRequest("DEMO-N08", "Giày mẫu demo", "demo-n08", "Dữ liệu để kiểm thử catalog", true)).id());
        var color = colors.findByCodeIgnoreCase("WHITE").orElseThrow();
        var size40 = sizes.findByCodeIgnoreCase("EU-40").orElseThrow();
        var size41 = sizes.findByCodeIgnoreCase("EU-41").orElseThrow();
        byte[] bytes;
        try (var stream = new ClassPathResource("seed/shoe-sample.webp").getInputStream()) { bytes = stream.readAllBytes(); }
        for (int index = 1; index <= 2; index++) {
            String code = "DEMO-SHOE-00" + index;
            if (products.findByCodeIgnoreCase(code).isPresent()) continue;
            var product = productService.create(new ProductRequest(categoryId, code, "Giày thể thao mẫu " + index,
                    "demo-shoe-00" + index, "Sản phẩm mẫu dùng demo bài tập lớn.", "Vải và cao su", Product.Gender.UNISEX,
                    new BigDecimal(index == 1 ? "590000" : "690000"), null, null));
            var batch = variants.createBatch(product.id(), new VariantBatch(product.version(), List.of(
                    new VariantInput(color.getId(), size40.getId(), code + "-WHITE-40", 12, true),
                    new VariantInput(color.getId(), size41.getId(), code + "-WHITE-41", 5, true))));
            var gallery = images.upload(product.id(), batch.productVersion(), color.getId(), product.name(), new SeedImage(bytes));
            productService.publish(product.id(), gallery.productVersion());
        }
    }

    private record SeedImage(byte[] bytes) implements MultipartFile {
        @Override public String getName() { return "file"; }
        @Override public String getOriginalFilename() { return "shoe-sample.webp"; }
        @Override public String getContentType() { return "image/webp"; }
        @Override public boolean isEmpty() { return bytes.length == 0; }
        @Override public long getSize() { return bytes.length; }
        @Override public byte[] getBytes() { return bytes.clone(); }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(bytes); }
        @Override public void transferTo(File dest) throws IOException { Files.write(dest.toPath(), bytes); }
    }
}
