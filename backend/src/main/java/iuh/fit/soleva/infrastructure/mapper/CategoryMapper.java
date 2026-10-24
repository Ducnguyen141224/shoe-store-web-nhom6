package iuh.fit.soleva.infrastructure.mapper;

import iuh.fit.soleva.core.dto.CategoryResponse;
import iuh.fit.soleva.core.entity.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(), category.getCode(), category.getName(),
                category.getSlug(), category.getDescription(), category.isActive()
        );
    }
}
