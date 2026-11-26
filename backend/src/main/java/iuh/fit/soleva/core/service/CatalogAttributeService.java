package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.CatalogAttributeDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.VariantMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Transactional
public class CatalogAttributeService {
    private final ColorRepository colors;
    private final SizeRepository sizes;
    private final VariantRepository variants;
    private final ProductImageRepository images;
    private final VariantMapper mapper;
    private final ObjectProvider<AssistantCatalogSyncService> catalogSync;

    @Transactional(readOnly = true)
    public Attributes attributes(boolean admin) {
        return new Attributes(colors.findAll(Sort.by("id")).stream().filter(c -> admin || c.isActive()).map(mapper::color).toList(),
                sizes.findAll(Sort.by("sortOrder", "id")).stream().filter(s -> admin || s.isActive()).map(mapper::size).toList(),
                List.of(Product.Gender.values()), List.of("id-asc", "id-desc", "newest", "name", "price-asc", "price-desc"));
    }

    public Color color(Long id) {
        return colors.findById(id).orElseThrow(() -> VariantException.missing("màu"));
    }

    public ShoeSize size(Long id) {
        return sizes.findById(id).orElseThrow(() -> VariantException.missing("size"));
    }

    public ColorView saveColor(Long id, ColorInput input) {
        Color color = id == null ? new Color() : color(id);
        if (id != null) requireVersion(color.getVersion(), input.version());
        String code = normalizeCode(input.code());
        colors.findByCodeIgnoreCase(code).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), id)) throw VariantException.conflict("DUPLICATE_COLOR_CODE", "Mã màu đã tồn tại.");
        });
        if (!input.active() && id != null && variants.countByColorIdAndActiveTrueAndProductLifecycleStatus(id, Product.LifecycleStatus.ACTIVE) > 0) {
            throw VariantException.conflict("ATTRIBUTE_IN_ACTIVE_PRODUCT", "Màu đang dùng cho sản phẩm ACTIVE; hãy ngừng bán sản phẩm trước khi ẩn màu.");
        }
        color.setCode(code);
        color.setName(input.name().trim());
        color.setHexValue(input.hexValue().toUpperCase(Locale.ROOT));
        color.setActive(input.active());
        Color saved = colors.saveAndFlush(color);
        if (id != null) {
            catalogSync.ifAvailable(sync -> variants.findProductIdsByColorId(id).forEach(sync::changed));
        }
        return mapper.color(saved);
    }

    public SizeView saveSize(Long id, SizeInput input) {
        ShoeSize size = id == null ? new ShoeSize() : size(id);
        if (id != null) requireVersion(size.getVersion(), input.version());
        String code = normalizeCode(input.code());
        sizes.findByCodeIgnoreCase(code).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), id)) throw VariantException.conflict("DUPLICATE_SIZE_CODE", "Mã size đã tồn tại.");
        });
        if (!input.active() && id != null && variants.countBySizeIdAndActiveTrueAndProductLifecycleStatus(id, Product.LifecycleStatus.ACTIVE) > 0) {
            throw VariantException.conflict("ATTRIBUTE_IN_ACTIVE_PRODUCT", "Size đang dùng cho sản phẩm ACTIVE; hãy ngừng bán sản phẩm trước khi ẩn size.");
        }
        size.setCode(code);
        size.setLabel(input.label().trim());
        size.setSystem(normalizeCode(input.system()));
        size.setSortOrder(input.sortOrder());
        size.setActive(input.active());
        return mapper.size(sizes.saveAndFlush(size));
    }

    public void deleteColor(Long id, long version) {
        Color color = color(id);
        requireVersion(color.getVersion(), version);
        if (variants.existsByColorId(id) || images.existsByColorId(id)) throw VariantException.conflict("COLOR_IN_USE", "Màu còn biến thể hoặc ảnh tham chiếu, kể cả dữ liệu ẩn.");
        try {
            colors.delete(color);
            colors.flush();
        } catch (DataIntegrityViolationException exception) {
            throw VariantException.conflict("COLOR_IN_USE", "Màu còn dữ liệu tham chiếu.");
        }
    }

    public void deleteSize(Long id, long version) {
        ShoeSize size = size(id);
        requireVersion(size.getVersion(), version);
        if (variants.existsBySizeId(id)) throw VariantException.conflict("SIZE_IN_USE", "Size còn biến thể tham chiếu, kể cả biến thể ẩn.");
        try {
            sizes.delete(size);
            sizes.flush();
        } catch (DataIntegrityViolationException exception) {
            throw VariantException.conflict("SIZE_IN_USE", "Size còn dữ liệu tham chiếu.");
        }
    }

    private String normalizeCode(String code) { return code.trim().toUpperCase(Locale.ROOT); }

    private void requireVersion(long current, Long received) {
        if (received == null) throw new VariantException(400, "VERSION_REQUIRED", "Cần gửi version hiện tại.");
        if (received != current) throw VariantException.conflict("STALE_VERSION", "Thuộc tính đã thay đổi; vui lòng tải lại.");
    }
}
