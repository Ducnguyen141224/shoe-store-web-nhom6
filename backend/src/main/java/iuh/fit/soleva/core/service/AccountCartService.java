package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.model.CheckoutCart;
import iuh.fit.soleva.core.repository.AccountCartRepository;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.function.Function;

@Service @RequiredArgsConstructor
public class AccountCartService {
    private static final String CART = "soleva.checkout.cart";
    private static final String OWNER = "soleva.checkout.cart.owner";
    private final AccountCartRepository repository;
    private final ObjectMapper json;

    // Only selections are durable. Prices, inventory and checkout quotes are always revalidated.
    public record Snapshot(String identity, long version, List<CheckoutCart.Line> lines, String couponCode) {}

    @Transactional
    public <T> T access(HttpSession session, Long userId, Function<CheckoutCart, T> operation) {
        return execute(session, userId, true, false, operation);
    }

    @Transactional
    public void login(HttpSession session, long userId, Long previousUserId) {
        execute(session, userId, previousUserId == null, true, cart -> null);
        session.removeAttribute("soleva.reorder");
    }

    private <T> T execute(HttpSession session, Long userId, boolean acceptGuest, boolean login,
                          Function<CheckoutCart, T> operation) {
        synchronized (session) {
            var previous = (CheckoutCart) session.getAttribute(CART);
            Object previousOwner = session.getAttribute(OWNER);
            String stored = null;
            CheckoutCart current;
            if (userId == null) {
                current = previousOwner == null && previous != null ? copy(previous) : new CheckoutCart();
            } else {
                // The user row also serializes checkout submissions, including requests from other sessions.
                repository.lockUser(userId);
                stored = repository.find(userId);
                current = stored == null ? new CheckoutCart() : decode(stored);
                if (acceptGuest && previousOwner == null && previous != null && !previous.lines.isEmpty()) {
                    if (current.lines.isEmpty()) {
                        long savedVersion = current.version;
                        current = copy(previous);
                        if (stored != null) current.version = Math.max(savedVersion + 1, current.version);
                    } else {
                        var quantities = new LinkedHashMap<Long,Integer>();
                        for (var line : current.lines) quantities.merge(line.variantId(),line.quantity(),Math::addExact);
                        for (var line : previous.lines) quantities.merge(line.variantId(),line.quantity(),Math::addExact);
                        current.lines = quantities.entrySet().stream().map(entry -> new CheckoutCart.Line(entry.getKey(),entry.getValue())).toList();
                        if (current.couponCode == null || current.couponCode.isBlank()) current.couponCode = previous.couponCode;
                        current.version = Math.max(current.version,previous.version) + 1;
                    }
                    current.quote = null;
                } else if (!login && Objects.equals(previousOwner, userId) && previous != null
                        && previous.identity.equals(current.identity) && previous.version == current.version) {
                    current.quote = previous.quote;
                }
            }
            T result = operation.apply(current);
            if (userId != null) {
                String updated = encode(current);
                if (!updated.equals(stored)) repository.save(userId, updated, stored != null);
            }
            session.setAttribute(CART, current);
            if (userId == null) session.removeAttribute(OWNER); else session.setAttribute(OWNER, userId);
            rollbackSession(session, current, previous, previousOwner);
            return result;
        }
    }

    private CheckoutCart copy(CheckoutCart cart) {
        var copy = new CheckoutCart(cart.identity);
        copy.version = cart.version;
        copy.lines = List.copyOf(cart.lines);
        copy.couponCode = cart.couponCode;
        copy.quote = cart.quote;
        return copy;
    }

    private String encode(CheckoutCart cart) {
        try { return json.writeValueAsString(new Snapshot(cart.identity, cart.version, cart.lines, cart.couponCode)); }
        catch (JsonProcessingException ex) { throw new IllegalStateException("Không lưu được giỏ hàng.", ex); }
    }

    private CheckoutCart decode(String state) {
        try {
            Snapshot saved = json.readValue(state, Snapshot.class);
            var cart = new CheckoutCart(saved.identity());
            cart.version = saved.version(); cart.lines = List.copyOf(saved.lines()); cart.couponCode = saved.couponCode();
            return cart;
        } catch (JsonProcessingException ex) { throw new IllegalStateException("Không đọc được giỏ hàng đã lưu.", ex); }
    }

    private void rollbackSession(HttpSession session, CheckoutCart current, CheckoutCart previous, Object previousOwner) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) return;
                try {
                    synchronized (session) {
                        if (session.getAttribute(CART) != current) return;
                        if (previous == null) session.removeAttribute(CART); else session.setAttribute(CART, previous);
                        if (previousOwner == null) session.removeAttribute(OWNER); else session.setAttribute(OWNER, previousOwner);
                    }
                } catch (IllegalStateException ignored) { /* Session may have been logged out. */ }
            }
        });
    }
}
