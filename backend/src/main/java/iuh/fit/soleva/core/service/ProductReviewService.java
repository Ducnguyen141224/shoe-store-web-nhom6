package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.dto.ReviewDtos.*;
import iuh.fit.soleva.core.entity.ProductReview;
import iuh.fit.soleva.core.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Service @RequiredArgsConstructor @Transactional
public class ProductReviewService {
    private final ProductReviewRepository reviews;
    private final ProductRepository products;
    private final ProductService catalog;
    private final OrderReviewRepository purchases;

    public ReviewView create(Long productId, Long customerId, ReviewInput input) {
        // Cùng khóa gốc với thao tác xóa sản phẩm và các review đồng thời.
        var product = products.findByIdForUpdate(productId).orElseThrow(() -> new CatalogException(404, "PRODUCT_NOT_FOUND", "Không tìm thấy sản phẩm."));
        purchases.requireCompletedPurchase(input.orderItemId(), customerId, productId);
        if (reviews.existsByOrderItemId(input.orderItemId())) throw new CatalogException(409, "DUPLICATE_REVIEW", "Dòng hàng này đã được đánh giá.");
        var review = new ProductReview();
        review.setProduct(product);
        review.setOrderItemId(input.orderItemId());
        review.setCustomerId(customerId);
        review.setRating(input.rating());
        review.setContent(input.content().trim());
        review.setCreatedAt(Instant.now());
        return view(reviews.saveAndFlush(review));
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewView> list(Long productId, int page, int size) {
        catalog.getById(productId, false);
        if (page < 0 || size < 1 || size > 100) throw new CatalogException(400, "INVALID_PAGE", "page >= 0; size từ 1 đến 100.");
        var result = reviews.findByProductId(productId, PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        return new PageResponse<>(result.map(this::view).getContent(), page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ReviewSummary summary(Long productId) {
        var result = reviews.summarize(productId);
        return new ReviewSummary(result.getTotal(), Math.round(result.getAverage() * 100.0) / 100.0);
    }
    private ReviewView view(ProductReview r) { return new ReviewView(r.getId(), r.getRating(), r.getContent(), r.getCreatedAt(), true); }
    @Transactional(readOnly=true)
    public PageResponse<AdminReviewView> adminList(String status,int page,int size) {
        if(status!=null && !java.util.List.of("APPROVED","PENDING","REJECTED").contains(status))
            throw new CatalogException(400,"INVALID_STATUS","Trạng thái đánh giá không hợp lệ.");
        if(page<0 || size<1 || size>100) throw new CatalogException(400,"INVALID_PAGE","Phân trang không hợp lệ.");
        var result=reviews.searchAdmin(status,PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"id")));
        return new PageResponse<>(result.stream().map(this::adminView).toList(),page,size,result.getTotalElements(),result.getTotalPages());
    }
    public AdminReviewView moderate(Long id,ReviewStatusInput input) {
        var review=reviews.findLocked(id).orElseThrow(()->new CatalogException(404,"REVIEW_NOT_FOUND","Không tìm thấy đánh giá."));
        if(!review.getStatus().equals(input.expectedStatus())) throw new CatalogException(409,"STALE_REVIEW","Đánh giá đã thay đổi. Hãy tải lại.");
        review.setStatus(input.status()); return adminView(review);
    }
    private AdminReviewView adminView(ProductReview r) {
        return new AdminReviewView(r.getId(),r.getProduct().getId(),r.getProduct().getName(),r.getCustomerId(),r.getRating(),r.getContent(),r.getStatus(),r.getCreatedAt());
    }
}
