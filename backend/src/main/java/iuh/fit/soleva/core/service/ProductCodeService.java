package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ProductCodeResponse;
import iuh.fit.soleva.core.repository.ProductCodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProductCodeService {
    private final ProductCodeRepository codes;

    @Transactional
    public ProductCodeResponse reserve() {
        // Keep this lock until commit: separate admins must receive separate codes.
        long reserved = codes.lockLastValue();
        long next = Math.addExact(Math.max(reserved, codes.highestProductNumber()), 1);
        codes.saveLastValue(next);
        return new ProductCodeResponse(String.format(Locale.ROOT, "SVL-%06d", next));
    }
}
