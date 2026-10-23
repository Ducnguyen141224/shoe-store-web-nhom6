package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.model.*;
import iuh.fit.soleva.infrastructure.security.TokenService;
import org.springframework.stereotype.Service;
import java.time.*;

@Service
public class QuoteService {
    private final PricingService pricing;
    private final TokenService tokens;
    private final Clock clock;
    public QuoteService(PricingService pricing,TokenService tokens,Clock clock) { this.pricing=pricing; this.tokens=tokens; this.clock=clock; }
    public QuoteResponse quote(SessionCart cart,long userId) {
        synchronized(cart) {
            CartResponse response=pricing.price(cart,userId);
            if(!response.checkoutAllowed()) throw new BusinessException(422,"CART_NOT_READY","Kiểm tra mặt hàng, tồn kho hoặc mã khuyến mãi trước khi thanh toán");
            Instant expires=clock.instant().plusSeconds(600);
            String payload=fingerprint(cart,response,userId)+"."+expires.getEpochSecond();
            return new QuoteResponse(response,payload+"."+tokens.sign(payload),expires);
        }
    }
    public String fingerprint(SessionCart cart,CartResponse response,long userId) {
        return tokens.hash(cart.getIdentity()+":"+userId+":"+tokens.fingerprint(response));
    }
    public void verify(String token,SessionCart cart,CartResponse current,long userId) {
        String[] parts=token.split("\\.");
        if(parts.length!=3 || !tokens.matches(tokens.sign(parts[0]+"."+parts[1]),parts[2]))
            throw new BusinessException(400,"INVALID_QUOTE","Báo giá không hợp lệ");
        long expires;
        try { expires=Long.parseLong(parts[1]); } catch(NumberFormatException ex) { throw new BusinessException(400,"INVALID_QUOTE","Báo giá không hợp lệ"); }
        if(clock.instant().getEpochSecond()>=expires) throw new BusinessException(409,"QUOTE_EXPIRED","Báo giá hết hạn, hãy lấy báo giá mới");
        if(!tokens.matches(parts[0],fingerprint(cart,current,userId)))
            throw new BusinessException(409,"QUOTE_CHANGED","Giỏ, giá, tồn hoặc mã đã thay đổi; hãy xác nhận báo giá mới");
    }
}
