package iuh.fit.soleva.infrastructure.mapper;

import iuh.fit.soleva.core.dto.CatalogAttributeDtos.*;
import iuh.fit.soleva.core.dto.ProductVariantDtos.VariantView;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.service.InventoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class VariantMapper {
    private final InventoryService inventory;
    private final iuh.fit.soleva.core.service.PromotionService promotions;
    private final iuh.fit.soleva.core.repository.CheckoutDataRepository checkoutData;

    public ColorView color(Color color) {
        return new ColorView(color.getId(), color.getVersion(), color.getCode(), color.getName(), color.getHexValue(), color.isActive());
    }

    public SizeView size(ShoeSize size) {
        return new SizeView(size.getId(), size.getVersion(), size.getCode(), size.getLabel(), size.getSystem(), size.getSortOrder(), size.isActive());
    }

    public boolean usable(ProductVariant variant) {
        return variant.isActive() && variant.getColor().isActive() && variant.getSize().isActive() && variant.isStockInitialized();
    }

    public VariantView variant(ProductVariant variant, boolean admin) {
        Product product = variant.getProduct();
        boolean sellable = usable(variant) && product.getLifecycleStatus() == Product.LifecycleStatus.ACTIVE && product.getCategory().isActive();
        int quantity = admin || sellable ? inventory.availableQuantity(variant) : 0;
        if (!admin && quantity > 0)
            quantity = Math.max(0, quantity - checkoutData.exchangeReservedStock(variant.getId(), false));
        return new VariantView(variant.getId(), variant.getVersion(), variant.getSku(), color(variant.getColor()),
                size(variant.getSize()), admin ? product.getPrice() : promotions.price(product.getId(), product.getPrice()), variant.isActive(), quantity, sellable && quantity > 0);
    }
}
