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
    private final iuh.fit.soleva.core.service.PromotionService promotions;

    public ProductResponse toResponse(Product product) {
        return response(product, false);
    }

    public ProductResponse toStorefront(Product product) {
        return response(product, true);
    }

    private ProductResponse response(Product product, boolean storefront) {
        var price = storefront ? promotions.price(product.getId(), product.getPrice()) : product.getPrice();
        var compareAtPrice = product.getCompareAtPrice();
        if (price != null && product.getPrice() != null && price.compareTo(product.getPrice()) < 0)
            compareAtPrice = product.getPrice();
        var badges = new ArrayList<String>();
        if (product.getPublishedAt() != null
                && product.getPublishedAt().isAfter(Instant.now().minus(Duration.ofDays(30)))) {
            badges.add("NEW");
        }
        if (price != null && compareAtPrice != null && compareAtPrice.compareTo(price) > 0) {
            badges.add("SALE");
        }
        return new ProductResponse(
                product.getId(), product.getVersion(), categoryMapper.toResponse(product.getCategory()),
                product.getCode(), product.getName(), product.getSlug(), product.getDescription(),
                product.getMaterial(), product.getGender(), price, compareAtPrice,
                product.getLifecycleStatus(), badges, product.getPublishedAt()
        );
    }
}
