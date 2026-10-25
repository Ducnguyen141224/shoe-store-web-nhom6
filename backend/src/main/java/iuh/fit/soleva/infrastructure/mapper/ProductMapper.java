package iuh.fit.soleva.infrastructure.mapper;

import iuh.fit.soleva.core.dto.ProductResponse;
import iuh.fit.soleva.core.entity.Product;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;

@Component
@RequiredArgsConstructor
public class ProductMapper {

    private final CategoryMapper categoryMapper;

    public ProductResponse toResponse(Product product) {
        var badges = new ArrayList<String>();
        if (product.getPublishedAt() != null
                && product.getPublishedAt().isAfter(Instant.now().minus(Duration.ofDays(30)))) {
            badges.add("NEW");
        }
        if (product.getPrice() != null && product.getCompareAtPrice() != null
                && product.getCompareAtPrice().compareTo(product.getPrice()) > 0) {
            badges.add("SALE");
        }
        return new ProductResponse(
                product.getId(), product.getVersion(), categoryMapper.toResponse(product.getCategory()),
                product.getCode(), product.getName(), product.getSlug(), product.getDescription(),
                product.getMaterial(), product.getGender(), product.getPrice(), product.getCompareAtPrice(),
                product.getLifecycleStatus(), badges, product.getPublishedAt()
        );
    }
}
