package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.StoreDtos.ProductResponse;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping({"/api/v1/wishlist","/api/v1/me/wishlist"})
public class WishlistController {
    private final WishlistService wishlist;
    private final CartSessionService sessions;
    private final CatalogService catalog;
    public WishlistController(WishlistService wishlist,CartSessionService sessions,CatalogService catalog) { this.wishlist=wishlist; this.sessions=sessions; this.catalog=catalog; }
    @GetMapping public List<ProductResponse> get(HttpSession session,@AuthenticationPrincipal AccountPrincipal user) {
        return wishlist.get(user==null?null:user.id(),sessions.guestWishlist(session));
    }
    @PutMapping("/{productId}") public List<ProductResponse> add(HttpSession session,@AuthenticationPrincipal AccountPrincipal user,@PathVariable long productId) { return change(session,user,productId,true); }
    @DeleteMapping("/{productId}") public List<ProductResponse> remove(HttpSession session,@AuthenticationPrincipal AccountPrincipal user,@PathVariable long productId) { return change(session,user,productId,false); }
    private List<ProductResponse> change(HttpSession session,AccountPrincipal user,long productId,boolean add) {
        if(user==null) {
            if(add) {
                catalog.requireVisibleProduct(productId);
                if(sessions.guestWishlist(session).size()>=100 && !sessions.guestWishlist(session).contains(productId)) throw new BusinessException(422,"WISHLIST_LIMIT","Danh sách tối đa 100 sản phẩm");
            }
            sessions.guestWish(session,productId,add);
        } else wishlist.change(user.id(),productId,add);
        return get(session,user);
    }
}
