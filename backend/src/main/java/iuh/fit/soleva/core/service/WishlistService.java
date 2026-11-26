package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.ProductResponse;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.core.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service @Transactional(readOnly=true)
public class WishlistService {
    private final WishlistRepository wishes;
    private final UserRepository users;
    private final ProductRepository products;
    private final CatalogService catalog;
    public WishlistService(WishlistRepository wishes,UserRepository users,ProductRepository products,CatalogService catalog) {
        this.wishes=wishes; this.users=users; this.products=products; this.catalog=catalog;
    }
    public List<ProductResponse> get(Long userId,Set<Long> guestIds) {
        Collection<Long> ids=userId==null ? guestIds : wishes.findByUserIdOrderById(userId).stream().map(i -> i.product.getId()).toList();
        return ids.stream().sorted().filter(products::existsById).map(catalog::get).toList();
    }
    @Transactional
    public void change(long userId,long productId,boolean add) {
        UserAccount user=users.lockById(userId).orElseThrow();
        if(add) {
            Product product=catalog.requireVisibleProduct(productId);
            if(wishes.existsByUserIdAndProductId(userId,productId)) return;
            if(wishes.findByUserIdOrderById(userId).size()>=100) throw new BusinessException(422,"WISHLIST_LIMIT","Danh sách tối đa 100 sản phẩm");
            WishlistItem wish=new WishlistItem(); wish.user=user; wish.product=product; wishes.save(wish);
        } else wishes.deleteByUserIdAndProductId(userId,productId);
    }
    @Transactional
    public void merge(long userId,Set<Long> guestIds) {
        UserAccount user=users.lockById(userId).orElseThrow();
        Set<Long> current=new HashSet<>(wishes.findByUserIdOrderById(userId).stream().map(i -> i.product.getId()).toList());
        for(long productId:guestIds.stream().sorted().toList()) {
            if(current.contains(productId) || current.size()>=100) continue;
            products.findById(productId)
                .filter(p -> p.getLifecycleStatus() == Product.LifecycleStatus.ACTIVE && p.getCategory().isActive())
                .ifPresent(p -> {
                    WishlistItem wish=new WishlistItem(); wish.user=user; wish.product=p; wishes.save(wish); current.add(productId);
                });
        }
    }
}
