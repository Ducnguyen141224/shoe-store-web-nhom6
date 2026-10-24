package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ContentPageDtos.*;
import iuh.fit.soleva.core.entity.ContentPage;
import iuh.fit.soleva.core.repository.ContentPageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service @RequiredArgsConstructor @Transactional
public class ContentPageService {
    private final ContentPageRepository pages;
    @Transactional(readOnly = true)
    public List<PageView> list() { return pages.findAll(Sort.by("slug")).stream().map(this::view).toList(); }
    @Transactional(readOnly = true)
    public PageView get(String slug, boolean admin) {
        return pages.findBySlug(slug).filter(p -> admin || p.isPublished()).map(this::view)
                .orElseThrow(() -> new CatalogException(404, "PAGE_NOT_FOUND", "Không tìm thấy nội dung đã công bố."));
    }
    public PageView save(String slug, PageInput input) {
        if (!slug.matches("[a-z0-9]+(?:-[a-z0-9]+)*") || slug.length() > 80) throw new CatalogException(400, "INVALID_SLUG", "Slug trang không hợp lệ.");
        ContentPage page = pages.findBySlug(slug).orElseGet(ContentPage::new);
        if (page.getId() != null) {
            if (input.version() == null) throw new CatalogException(400, "VERSION_REQUIRED", "Cần version hiện tại của trang.");
            if (input.version() != page.getVersion()) throw new CatalogException(409, "STALE_VERSION", "Trang đã thay đổi; tải lại version.");
        }
        page.setSlug(slug);
        page.setTitle(input.title().trim());
        page.setBody(input.body().trim());
        page.setPublished(input.published());
        return view(pages.saveAndFlush(page));
    }
    private PageView view(ContentPage p) { return new PageView(p.getId(), p.getVersion(), p.getSlug(), p.getTitle(), p.getBody(), p.isPublished()); }
}
