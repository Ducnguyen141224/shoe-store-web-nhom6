package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.InteractionRequest;
import iuh.fit.soleva.core.repository.InteractionRepository;
import iuh.fit.soleva.core.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

@Service
public class InteractionService {
    private final InteractionRepository events;
    private final ProductRepository products;
    public InteractionService(InteractionRepository events, ProductRepository products) {
        this.events = events;
        this.products = products;
    }
    public void record(long userId, InteractionRequest request) {
        if (!products.existsById(request.productId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sản phẩm không tồn tại.");
        events.insert(userId, request);
    }
    public Map<String, Object> summary(int days) {
        if (days < 1 || days > 90) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số ngày phải từ 1 đến 90.");
        var since = LocalDateTime.now(ZoneOffset.UTC).minusDays(days);
        return Map.of("days", days, "counts", events.counts(since), "topProducts", events.topProducts(since));
    }
}
