package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.model.SessionCart;
import iuh.fit.soleva.core.model.BusinessException;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;
import java.util.LinkedHashSet;
import java.util.Set;

@Service
public class CartSessionService {
    public static final String CART="SOLEVA_CART";
    private static final String WISHLIST="SOLEVA_GUEST_WISHLIST";
    public SessionCart cart(HttpSession session) {
        synchronized(WebUtils.getSessionMutex(session)) {
            SessionCart cart=(SessionCart)session.getAttribute(CART);
            if(cart==null) { cart=new SessionCart(); session.setAttribute(CART,cart); }
            return cart;
        }
    }
    @SuppressWarnings("unchecked")
    public Set<Long> guestWishlist(HttpSession session) {
        synchronized(WebUtils.getSessionMutex(session)) {
            Set<Long> ids=(Set<Long>)session.getAttribute(WISHLIST);
            return ids==null ? Set.of() : Set.copyOf(ids);
        }
    }
    public void guestWish(HttpSession session,long productId,boolean add) {
        synchronized(WebUtils.getSessionMutex(session)) {
            Set<Long> ids=new LinkedHashSet<>(guestWishlist(session));
            if(add && !ids.contains(productId) && ids.size()>=100)
                throw new BusinessException(422,"WISHLIST_LIMIT","Danh sách tối đa 100 sản phẩm");
            if(add) ids.add(productId); else ids.remove(productId);
            session.setAttribute(WISHLIST,ids);
        }
    }
    public void clearGuestWishlist(HttpSession session) { session.removeAttribute(WISHLIST); }
}
