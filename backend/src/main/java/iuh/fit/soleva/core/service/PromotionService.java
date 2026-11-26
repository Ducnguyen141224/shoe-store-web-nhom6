package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.PromotionDtos.*;
import iuh.fit.soleva.core.entity.Promotion;
import iuh.fit.soleva.core.repository.PromotionRepository;
import iuh.fit.soleva.core.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional(readOnly = true)
public class PromotionService {
    private final PromotionRepository promotions;
    private final ProductRepository products;
    private final Clock clock;

    public List<Response> list() {
        return promotions.findAll(Sort.by(Sort.Direction.DESC, "id")).stream().map(this::response).toList();
    }

    @Transactional
    public Response save(Long id, Request request) {
        if (!request.endsAt().isAfter(request.startsAt()))
            throw invalid("Thời gian kết thúc phải sau thời gian bắt đầu.");
        if ("PERCENT".equals(request.discountType()) && request.discountValue().compareTo(BigDecimal.valueOf(100)) >= 0)
            throw invalid("Mức giảm phần trăm phải từ 1 đến 99.");
        var selected = products.findAllById(request.productIds());
        if (selected.size() != request.productIds().size()) throw invalid("Có sản phẩm không còn tồn tại. Hãy chọn lại.");
        if ("FIXED".equals(request.discountType()) && selected.stream().anyMatch(p -> p.getPrice() == null || p.getPrice().compareTo(request.discountValue()) <= 0))
            throw invalid("Số tiền giảm phải nhỏ hơn giá bán của từng sản phẩm được chọn.");
        Promotion promotion = id == null ? new Promotion() : find(id);
        checkVersion(promotion, request.expectedVersion());
        promotion.name = request.name().trim();
        promotion.discountType = request.discountType();
        promotion.discountValue = request.discountValue();
        promotion.startsAt = request.startsAt();
        promotion.endsAt = request.endsAt();
        promotion.active = request.active();
        promotion.productIds.clear();
        promotion.productIds.addAll(request.productIds());
        return response(promotions.saveAndFlush(promotion));
    }

    @Transactional
    public void delete(long id, long version) {
        Promotion promotion = find(id);
        checkVersion(promotion, version);
        promotions.delete(promotion);
        promotions.flush();
    }

    /** Promotions never stack. Re-evaluate at checkout; existing orders keep their snapshots. */
    public BigDecimal price(long productId, BigDecimal basePrice) {
        if (basePrice == null || basePrice.signum() <= 0) return basePrice;
        BigDecimal best = basePrice;
        for (Promotion promotion : promotions.applicable(productId, clock.instant())) {
            BigDecimal discount = "PERCENT".equals(promotion.discountType)
                    ? basePrice.multiply(promotion.discountValue).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                    : promotion.discountValue;
            BigDecimal candidate = basePrice.subtract(discount).max(BigDecimal.ONE);
            best = best.min(candidate);
        }
        return best;
    }

    public Map<Long, BigDecimal> prices(Collection<iuh.fit.soleva.core.entity.Product> items) {
        if (items.isEmpty()) return Map.of();
        List<Promotion> running = promotions.findRunning(clock.instant());
        var result = new HashMap<Long, BigDecimal>(items.size() * 2);
        for (var item : items) {
            BigDecimal basePrice = item.getPrice();
            if (basePrice == null || basePrice.signum() <= 0 || running.isEmpty()) {
                result.put(item.getId(), basePrice);
                continue;
            }
            BigDecimal best = basePrice;
            for (Promotion promotion : running) {
                if (promotion.productIds == null || !promotion.productIds.contains(item.getId())) continue;
                BigDecimal discount = "PERCENT".equals(promotion.discountType)
                        ? basePrice.multiply(promotion.discountValue).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                        : promotion.discountValue;
                best = best.min(basePrice.subtract(discount).max(BigDecimal.ONE));
            }
            result.put(item.getId(), best);
        }
        return result;
    }

    private Promotion find(long id) {
        return promotions.findForUpdate(id).orElseThrow(() -> new CatalogException(404, "PROMOTION_NOT_FOUND", "Không tìm thấy đợt khuyến mãi."));
    }
    private void checkVersion(Promotion p, long version) {
        if (p.version != version) throw new CatalogException(409, "STALE_PROMOTION", "Đợt khuyến mãi đã thay đổi. Hãy tải lại trước khi thao tác.");
    }
    private Response response(Promotion p) {
        var now = clock.instant();
        String status = !p.active ? "DISABLED" : now.isBefore(p.startsAt) ? "SCHEDULED" : !now.isBefore(p.endsAt) ? "EXPIRED" : "RUNNING";
        return new Response(p.id, p.name, p.discountType, p.discountValue, p.startsAt, p.endsAt, p.active, p.version, Set.copyOf(p.productIds), status);
    }
    private CatalogException invalid(String message) { return new CatalogException(400, "INVALID_PROMOTION", message); }
}
