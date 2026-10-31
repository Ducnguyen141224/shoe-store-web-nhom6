package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.PaymentMethod;
import iuh.fit.soleva.core.model.*;
import iuh.fit.soleva.core.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static iuh.fit.soleva.core.service.CheckoutPricingService.conflict;

@Service
public class AssistantOrderService {
    private final AssistantMemoryRepository memory;
    private final AssistantDraftRepository drafts;
    private final CheckoutPricingService pricing;
    private final OrderWorkflowService orders;
    private final TransactionTemplate tx;

    public AssistantOrderService(AssistantMemoryRepository memory, AssistantDraftRepository drafts,
                                 CheckoutPricingService pricing, OrderWorkflowService orders, TransactionTemplate tx) {
        this.memory=memory; this.drafts=drafts; this.pricing=pricing; this.orders=orders; this.tx=tx;
    }

    public record DraftView(String id, String selectionId, AssistantCartProposal product, String status,
                            Instant expiresAt, BigDecimal subtotal, BigDecimal discountAmount,
                            BigDecimal shippingFee, BigDecimal totalAmount, AssistantOrderRequest delivery,
                            String orderId, String orderCode, long revision) { }

    public DraftView current(long userId) {
        var snapshot=memory.load(userId,false);
        String id=snapshot.state().pendingDraftId();
        return id==null ? null : view(drafts.load(id,userId,false),userId,snapshot.revision());
    }

    public DraftView prepare(long userId, AssistantOrderRequest request) {
        return tx.execute(status -> {
            var snapshot=memory.load(userId,true);
            var selection=snapshot.state().orderSelection();
            if (selection==null || !selection.id().equals(request.selectionId().toString()))
                throw conflict("SELECTION_CHANGED","Lựa chọn đã thay đổi. Hãy chọn lại sản phẩm trong chat.");
            if (snapshot.state().pendingDraftId()!=null
                    && drafts.load(snapshot.state().pendingDraftId(),userId,true).orderId()!=null)
                throw conflict("SELECTION_ORDERED","Lựa chọn này đã tạo đơn. Hãy kiểm tra đơn hàng hoặc chọn mua lại rõ ràng trong chat.");
            var cart=new CheckoutCart();
            cart.lines=List.of(new CheckoutCart.Line(selection.product().variantId(),selection.product().quantity()));
            cart.couponCode=request.couponCode();
            var quote=pricing.calculate(cart,userId,false);
            var checkout=new CheckoutRequest(quote.token(),cart.version,request.recipientName().trim(),
                    request.recipientEmail().trim(),request.recipientPhone().trim(),request.shippingAddress().trim(),
                    request.customerNote(),PaymentMethod.COD);
            var draft=new AssistantOrderDraft(cart.identity,quote,checkout,request,selection);
            String id=UUID.randomUUID().toString();
            drafts.insert(id,userId,draft);
            long revision=memory.save(userId,snapshot.revision(),snapshot.state().withDraft(id));
            return view(new AssistantDraftRepository.Stored(id,draft,null),userId,revision);
        });
    }

    /** Never registered as an LLM tool. Only an authenticated, CSRF-protected explicit confirmation may enter here. */
    public DraftView confirm(long userId, String id) {
        return tx.execute(status -> {
            var snapshot=memory.load(userId,true);
            var stored=drafts.load(id,userId,true);
            // A lost HTTP response can be retried even after expiry or a new conversation.
            if (stored.orderId()!=null) return view(stored,userId,snapshot.revision());
            var draft=stored.draft();
            if (!id.equals(snapshot.state().pendingDraftId()) || snapshot.state().orderSelection()==null
                    || !draft.selection().id().equals(snapshot.state().orderSelection().id()))
                throw conflict("DRAFT_CHANGED","Đơn nháp đã được thay thế. Hãy xem lại báo giá mới nhất.");
            if (!draft.quote().expiresAt().isAfter(Instant.now()))
                throw conflict("QUOTE_CHANGED","Báo giá đã hết hạn. Hãy lấy lại báo giá rồi xác nhận.");
            var result=orders.create(userId,draft.cart(),draft.checkout(),"assistant-"+id);
            long orderId=Long.parseLong(result.order().getId());
            drafts.complete(id,userId,orderId);
            var old=snapshot.state();
            var entries=new ArrayList<>(old.messages());
            entries.add(new AssistantConversation.Entry(UUID.randomUUID().toString(),"assistant",
                    "Đã tạo đơn "+result.order().getOrderCode()+". Thanh toán khi nhận hàng; đơn chưa được thanh toán.",List.of(),null,null));
            var updated=new AssistantConversation(List.copyOf(entries.subList(Math.max(0,entries.size()-20),entries.size())),
                    old.latestProducts(),old.orderSelection(),id);
            long revision=memory.save(userId,snapshot.revision(),updated);
            return view(new AssistantDraftRepository.Stored(id,draft,orderId),userId,revision);
        });
    }

    private DraftView view(AssistantDraftRepository.Stored stored, long userId, long revision) {
        var draft=stored.draft(); var q=draft.quote();
        var order=stored.orderId()==null ? null : orders.detail(stored.orderId(),userId,false).order();
        // Display the priced snapshot, not the earlier search/card price.
        var line=q.lines().getFirst(); var selected=draft.selection().product();
        var product=new AssistantCartProposal(selected.productId(),line.variantId(),line.name(),line.color(),line.size(),line.quantity(),line.unitPrice());
        return new DraftView(stored.id(),draft.selection().id(),product,
                order!=null ? "CONFIRMED" : q.expiresAt().isAfter(Instant.now()) ? "PREPARED" : "EXPIRED",
                q.expiresAt(),q.subtotal(),q.discountAmount(),q.shippingFee(),q.totalAmount(),draft.delivery(),
                order==null ? null : order.getId(),order==null ? null : order.getOrderCode(),revision);
    }
}
