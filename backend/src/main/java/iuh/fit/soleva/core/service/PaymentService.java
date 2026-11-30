package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.PaymentMapper;
import iuh.fit.soleva.presentation.exception.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor
public class PaymentService {
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final PaymentMapper paymentMapper;
    private final CheckoutDataRepository data;

    @Value("${soleva.payment.vietqr.bank-bin:}") private String bankBin;
    @Value("${soleva.payment.vietqr.bank-name:}") private String bankName;
    @Value("${soleva.payment.vietqr.account-number:}") private String accountNumber;
    @Value("${soleva.payment.vietqr.account-holder:}") private String accountHolder;
    @Value("${soleva.payment.vietqr.expire-minutes:15}") private long qrExpireMinutes = 15;

    private long qrExpireMinutes() { return qrExpireMinutes > 0 ? qrExpireMinutes : 15; }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
    private static void reject(String message) { throw new InvalidPaymentStateException(message); }
    private static void positiveMoney(BigDecimal amount) {
        if(amount==null || amount.signum()<=0 || amount.stripTrailingZeros().scale()>0)
            reject("Số tiền phải là số nguyên VND lớn hơn 0.");
    }
    private void lockUsers(long owner,Long actor) {
        java.util.stream.Stream.of(owner,actor).filter(Objects::nonNull).distinct().sorted().forEach(id -> {
            var row=data.one("SELECT id,status FROM users WHERE id=? FOR UPDATE",id);
            if(row==null || Objects.equals(id,actor) && !"ACTIVE".equals(row.get("status"))) reject("Tài khoản thực hiện không hoạt động.");
        });
    }
    private record Locked(Payment payment,String orderStatus) {}
    private Locked lock(long paymentId,Long actor) {
        var location=data.one("SELECT p.order_id,o.user_id FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.id=?",paymentId);
        if(location==null) throw new ResourceNotFoundException("Không tìm thấy thanh toán.");
        lockUsers(((Number)location.get("user_id")).longValue(),actor);
        var order=data.one("SELECT status FROM orders WHERE id=? FOR UPDATE",location.get("order_id"));
        var payment=paymentRepository.findByIdForUpdate(paymentId).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy thanh toán."));
        return new Locked(payment,(String)order.get("status"));
    }

    @Transactional
    public PaymentResponse createPayment(CreatePaymentRequest request) {
        var owner=data.one("SELECT user_id FROM orders WHERE id=?",request.getOrderId());
        if(owner==null) throw new ResourceNotFoundException("Không tìm thấy đơn hàng.");
        lockUsers(((Number)owner.get("user_id")).longValue(),null);
        var order=data.one("SELECT * FROM orders WHERE id=? FOR UPDATE",request.getOrderId());
        if("CANCELLED".equals(order.get("status"))) reject("Không tạo thanh toán cho đơn đã hủy.");
        var existing=paymentRepository.findByOrderId(request.getOrderId());
        if(existing.isPresent()) return paymentMapper.toPaymentResponse(existing.get());
        BigDecimal amount=(BigDecimal)order.get("total_amount");
        PaymentMethod method=PaymentMethod.valueOf((String)order.get("payment_method"));
        if(request.getAmount()==null || amount.compareTo(request.getAmount())!=0 || method!=request.getMethod())
            reject("Số tiền/phương thức phải khớp đơn hàng đã lưu.");
        var payment=Payment.builder().orderId(request.getOrderId()).amount(amount).currency("VND")
            .method(method).status(PaymentStatus.UNPAID).reference(order.get("order_code")+"R0")
            .dueAt(method==PaymentMethod.BANK_QR?now().plusMinutes(qrExpireMinutes()):null).build();
        return paymentMapper.toPaymentResponse(paymentRepository.save(payment));
    }

    private String checkConfirmation(Payment payment,ConfirmPaymentRequest request) {
        positiveMoney(payment.getAmount());
        if(request.getAmount()!=null) {
            positiveMoney(request.getAmount());
            if(payment.getAmount().compareTo(request.getAmount())!=0) reject("Số tiền thực nhận không khớp thanh toán.");
        }
        if(request.getExpectedReference()==null || !request.getExpectedReference().equals(payment.getReference()))
            reject("Mã thanh toán đã thay đổi. Hãy tải lại đơn hàng.");
        if(request.getReference()!=null && request.getReference().length()>140)
            reject("Mã giao dịch/biên lai tối đa 140 ký tự.");
        return request.getReference()==null || request.getReference().isBlank()
                ? "manual-receipt-"+payment.getId()+"-r"+payment.getPaymentRevision()
                : request.getReference().trim();
    }
    private void checkVersion(Payment payment,Long version) {
        if(version==null || !Objects.equals(version,payment.getVersion()))
            throw CheckoutPricingService.conflict("STALE_PAYMENT","Thanh toán đã đổi. Hãy tải lại.");
    }
    private void event(Payment payment,String type,String receipt,Long actor) {
        event(payment,type,receipt,actor,payment.getAmount());
    }
    private void event(Payment payment,String type,String receipt,Long actor,BigDecimal amount) {
        String source=payment.getMethod()==PaymentMethod.COD?"MANUAL_COD":"MANUAL_BANK_QR";
        var previous=data.one("SELECT payment_id,event_type,amount FROM payment_events WHERE source=? AND external_event_key=?",source,receipt);
        if(previous!=null) {
            if(((Number)previous.get("payment_id")).longValue()!=payment.getId() || !type.equals(previous.get("event_type"))
                    || ((BigDecimal)previous.get("amount")).compareTo(amount)!=0)
                reject("Mã giao dịch đã dùng cho thanh toán hoặc thao tác khác.");
            return;
        }
        data.update("""
            INSERT INTO payment_events(payment_id,source,external_event_key,event_type,amount,reference,payload,processing_status,processed_at)
            VALUES(?,?,?,?,?,?,JSON_OBJECT('actorId',?,'paymentRevision',?),'PROCESSED',UTC_TIMESTAMP(6))
            """,payment.getId(),source,receipt,type,amount,payment.getReference(),actor,payment.getPaymentRevision());
    }

    @Transactional
    public PaymentResponse confirmPayment(Long id,ConfirmPaymentRequest request) {
        var locked=lock(id,request.getConfirmedBy()); var payment=locked.payment();
        String receipt=checkConfirmation(payment,request);
        if(payment.getStatus()==PaymentStatus.PAID) {
            var prior=data.one("SELECT id FROM payment_events WHERE payment_id=? AND external_event_key=? AND event_type='PAYMENT_RECEIVED'",id,receipt);
            if(prior==null) reject("Thanh toán đã được xác nhận bằng giao dịch khác.");
            return paymentMapper.toPaymentResponse(payment);
        }
        if(payment.getStatus()!=PaymentStatus.UNPAID || "CANCELLED".equals(locked.orderStatus()))
            reject("Chỉ xác nhận thanh toán chưa thu tiền và đơn chưa hủy.");
        checkVersion(payment,request.getVersion());
        if(payment.getMethod()==PaymentMethod.BANK_QR && payment.getDueAt()!=null && !payment.getDueAt().isAfter(now()))
            reject("Đã quá hạn QR. Xử lý đơn hết hạn rồi ghi nhận tiền đến muộn.");
        event(payment,"PAYMENT_RECEIVED",receipt,request.getConfirmedBy());
        payment.setStatus(PaymentStatus.PAID); payment.setConfirmedAt(now()); payment.setConfirmedBy(request.getConfirmedBy());
        var saved=paymentRepository.saveAndFlush(payment);
        notifyOrderPayment(payment,"PAID","Đã xác nhận thanh toán ("+request.getReference().trim()+").","payment-paid-"+payment.getId()+"-"+payment.getVersion());
        return paymentMapper.toPaymentResponse(saved);
    }

    private void notifyOrderPayment(Payment payment,String status,String message,String eventKey) {
        var order=data.one("SELECT user_id,order_code,recipient_name,recipient_email,total_amount FROM orders WHERE id=?",payment.getOrderId());
        if(order==null || order.get("user_id")==null || order.get("recipient_email")==null) return;
        data.update("""
            INSERT IGNORE INTO email_outbox(event_key,user_id,template_code,recipient_email,payload)
            VALUES(?,?,?,?,JSON_OBJECT('orderId',?,'orderCode',?,'fullName',?,'totalAmount',?,'status',?,'message',?))
            """,eventKey,order.get("user_id"),"ORDER_UPDATED",order.get("recipient_email"),
            String.valueOf(payment.getOrderId()),order.get("order_code"),
            order.get("recipient_name")==null?"":order.get("recipient_name"),
            payment.getAmount().toPlainString(),status,message);
    }

    @Transactional
    public PaymentResponse recordLateReceipt(Long id,ConfirmPaymentRequest request) {
        var locked=lock(id,request.getConfirmedBy()); var payment=locked.payment();
        String receipt=checkConfirmation(payment,request);
        String key="late-receipt-"+id;
        var existing=refundRepository.findByOperationKey(key);
        if(existing.isPresent()) {
            var prior=data.one("SELECT id FROM payment_events WHERE payment_id=? AND external_event_key=? AND event_type='LATE_RECEIPT'",id,receipt);
            if(prior==null) reject("Tiền đến muộn đã ghi nhận bằng giao dịch khác.");
            return paymentMapper.toPaymentResponse(payment);
        }
        if(!"CANCELLED".equals(locked.orderStatus()) || payment.getMethod()!=PaymentMethod.BANK_QR || payment.getStatus()!=PaymentStatus.CANCELLED)
            reject("Chỉ ghi nhận tiền QR đến sau khi đơn đã hủy.");
        checkVersion(payment,request.getVersion());
        event(payment,"LATE_RECEIPT",receipt,request.getConfirmedBy());
        payment.setStatus(PaymentStatus.REFUND_PENDING); payment.setConfirmedAt(now()); payment.setConfirmedBy(request.getConfirmedBy());
        refundRepository.save(Refund.builder().paymentId(id).operationKey(key).amount(payment.getAmount())
            .reason("Nhận tiền sau khi đơn đã hủy; không khôi phục đơn/tồn kho.").status(RefundStatus.PENDING).build());
        return paymentMapper.toPaymentResponse(paymentRepository.saveAndFlush(payment));
    }

    @Transactional public PaymentResponse markPaymentFailed(Long id,String reason) {
        var locked=lock(id,null); var payment=locked.payment();
        if(payment.getStatus()!=PaymentStatus.UNPAID) reject("Không được đổi trạng thái của khoản đã thu/hoàn.");
        if(!"CANCELLED".equals(locked.orderStatus())) reject("Hủy đơn qua luồng đơn hàng trước.");
        payment.setStatus(PaymentStatus.CANCELLED);
        return paymentMapper.toPaymentResponse(paymentRepository.saveAndFlush(payment));
    }
    @Transactional(readOnly=true) public PaymentResponse getPaymentByOrderId(Long id) {
        return paymentMapper.toPaymentResponse(paymentRepository.findByOrderId(id).orElseThrow(()->new ResourceNotFoundException("Chưa có thanh toán.")));
    }
    @Transactional(readOnly=true) public PaymentResponse getPaymentByReference(String reference) {
        return paymentMapper.toPaymentResponse(paymentRepository.findByReference(reference).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy thanh toán.")));
    }
    @Transactional(readOnly=true) public void requireOwner(Long paymentId,long userId,boolean admin) {
        var owner=data.one("SELECT o.user_id FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.id=?",paymentId);
        if(owner==null || !admin && ((Number)owner.get("user_id")).longValue()!=userId)
            throw new ResourceNotFoundException("Không tìm thấy thanh toán.");
    }
    @Transactional(readOnly=true) public QrPaymentInfoResponse generateQrPaymentInfo(Long id) {
        var p=paymentRepository.findById(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy thanh toán."));
        if(p.getMethod()!=PaymentMethod.BANK_QR || p.getStatus()!=PaymentStatus.UNPAID)
            reject("QR không còn khả dụng.");
        if(p.getDueAt()!=null && !p.getDueAt().isAfter(now()))
            reject("Thanh toán không thành công: mã QR đã hết hạn.");
        if(!qrConfigured())
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"QR_NOT_CONFIGURED","Chưa cấu hình tài khoản nhận chuyển khoản. Vui lòng chọn COD hoặc liên hệ cửa hàng.");
        String content=p.getReference();
        String url="https://img.vietqr.io/image/"+bankBin+"-"+accountNumber+"-compact2.png?amount="+p.getAmount().toPlainString()
            +"&addInfo="+URLEncoder.encode(content,StandardCharsets.UTF_8)+"&accountName="+URLEncoder.encode(accountHolder,StandardCharsets.UTF_8);
        return QrPaymentInfoResponse.builder().paymentId(id).orderId(p.getOrderId()).orderCode(p.getReference())
            .amount(p.getAmount()).currency(p.getCurrency()).bankName(bankName).bankBin(bankBin).accountNumber(accountNumber)
            .accountHolder(accountHolder).transferContent(content).qrImageUrl(url).note("Giữ nguyên nội dung và số tiền. Chỉ đối soát thực tế mới xác nhận thanh toán.").build();
    }
    public boolean qrConfigured() {
        return bankBin!=null && bankBin.matches("[0-9]{6}") && accountNumber!=null
            && accountNumber.matches("[0-9A-Za-z]{4,40}") && accountHolder!=null && !accountHolder.isBlank();
    }
    @Transactional(readOnly=true) public List<RefundResponse> refunds(Long paymentId) {
        return refunds(paymentId,true);
    }
    @Transactional(readOnly=true) public List<RefundResponse> refunds(Long paymentId,boolean includeBankAccount) {
        return refundRepository.findAllByPaymentIdOrderByIdAsc(paymentId).stream().map(refund -> {
            var result=paymentMapper.toRefundResponse(refund);
            if(!includeBankAccount) result.setBankAccount(null);
            return result;
        }).toList();
    }
    @Transactional public RefundResponse updateRefundBankAccount(long refundId,long userId,RefundBankAccountDtos.Input request) {
        var location=data.one("SELECT r.payment_id,o.user_id FROM refunds r JOIN payments p ON p.id=r.payment_id JOIN orders o ON o.id=p.order_id WHERE r.id=?",refundId);
        if(location==null || ((Number)location.get("user_id")).longValue()!=userId)
            throw new ResourceNotFoundException("Không tìm thấy khoản hoàn.");
        var locked=lock(((Number)location.get("payment_id")).longValue(),userId);
        var refund=refundRepository.findByIdForUpdate(refundId).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy khoản hoàn."));
        if(refund.getStatus()!=RefundStatus.PENDING || locked.payment().getStatus()!=PaymentStatus.REFUND_PENDING)
            throw new ApiException(HttpStatus.CONFLICT,"REFUND_CLOSED","Chỉ sửa tài khoản khi khoản hoàn đang chờ xử lý.");
        requireRefundVersion(refund,request.version());
        refund.setBankName(request.bankName()); refund.setAccountNumber(request.accountNumber()); refund.setAccountHolder(request.accountHolder());
        refund.setBankAccountUpdatedAt(now());
        refundRepository.saveAndFlush(refund);
        data.update("INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary) VALUES(?,?,?,?,?)",
                userId,"REFUND_BANK_ACCOUNT_UPDATED","REFUND",Long.toString(refundId),"{}");
        return paymentMapper.toRefundResponse(refund);
    }
    private void requireRefundVersion(Refund refund,Long version) {
        if(version==null || version!=refund.getVersion())
            throw new ApiException(HttpStatus.CONFLICT,"STALE_REFUND","Thông tin khoản hoàn đã thay đổi. Vui lòng tải lại và kiểm tra tài khoản nhận hoàn.");
    }
    @Transactional public RefundResponse requestRefund(CreateRefundRequest request,Long actor) {
        var locked=lock(request.getPaymentId(),actor); var payment=locked.payment(); positiveMoney(request.getAmount());
        if(request.getOrderId()!=null && !request.getOrderId().equals(payment.getOrderId())) reject("Đơn hàng không khớp thanh toán.");
        if(request.getOperationKey()==null || !request.getOperationKey().matches("[A-Za-z0-9_-]{8,100}")) reject("Khóa hoàn tiền phải dài 8–100 ký tự chữ/số/_/-.");
        var prior=refundRepository.findByOperationKey(request.getOperationKey());
        if(prior.isPresent()) {
            var refund=prior.get();
            if(!refund.getPaymentId().equals(payment.getId()) || refund.getAmount().compareTo(request.getAmount())!=0
                    || !Objects.equals(refund.getReason(),request.getReason())) reject("Khóa hoàn tiền đã dùng cho nội dung khác.");
            return paymentMapper.toRefundResponse(refund);
        }
        if(!"CANCELLED".equals(locked.orderStatus()) || !List.of(PaymentStatus.PAID,PaymentStatus.REFUND_PENDING).contains(payment.getStatus()))
            reject("Chỉ hoàn tiền đã nhận của đơn đã hủy.");
        var reserved=refundRepository.findAllByPaymentIdOrderByIdAsc(payment.getId()).stream()
            .filter(r->r.getStatus()!=RefundStatus.FAILED).map(Refund::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(request.getAmount().add(reserved).compareTo(payment.getAmount())>0) reject("Tổng tiền hoàn và đang chờ hoàn vượt số tiền đã thanh toán.");
        var refund=Refund.builder().paymentId(payment.getId()).operationKey(request.getOperationKey()).amount(request.getAmount())
            .reason(request.getReason()).status(RefundStatus.PENDING).build();
        payment.setStatus(PaymentStatus.REFUND_PENDING); paymentRepository.save(payment);
        return paymentMapper.toRefundResponse(refundRepository.saveAndFlush(refund));
    }
    @Transactional public RefundResponse confirmRefund(Long refundId,Long actor,String reference,long version) {
        if(reference==null || reference.isBlank() || reference.length()>140) reject("Cần mã chứng từ hoàn tiền tối đa 140 ký tự.");
        var location=data.one("SELECT payment_id FROM refunds WHERE id=?",refundId);
        if(location==null) throw new ResourceNotFoundException("Không tìm thấy khoản hoàn.");
        var locked=lock(((Number)location.get("payment_id")).longValue(),actor); var payment=locked.payment();
        var refund=refundRepository.findByIdForUpdate(refundId).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy khoản hoàn."));
        if(refund.getStatus()==RefundStatus.COMPLETED) {
            if(!reference.trim().equals(refund.getReference())) reject("Khoản hoàn đã được xác nhận bằng chứng từ khác.");
            return paymentMapper.toRefundResponse(refund);
        }
        if(refund.getStatus()!=RefundStatus.PENDING || payment.getStatus()!=PaymentStatus.REFUND_PENDING)
            reject("Khoản hoàn không ở trạng thái được xác nhận.");
        requireRefundVersion(refund,version);
        if(!refund.hasBankAccount()) throw new ApiException(HttpStatus.CONFLICT,"REFUND_ACCOUNT_REQUIRED","Khách chưa cung cấp tài khoản ngân hàng nhận hoàn.");
        var complete=refundRepository.findAllByPaymentIdOrderByIdAsc(payment.getId()).stream()
            .filter(r->r.getStatus()==RefundStatus.COMPLETED).map(Refund::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(complete.add(refund.getAmount()).compareTo(payment.getAmount())>0) reject("Tổng hoàn vượt số tiền đã nhận.");
        var used=data.one("SELECT id FROM refunds WHERE reference=? AND id<>? AND status='COMPLETED'",reference.trim(),refundId);
        if(used!=null) reject("Chứng từ hoàn tiền đã dùng cho khoản hoàn khác.");
        event(payment,"REFUND_COMPLETED",reference.trim(),actor,refund.getAmount());
        refund.setStatus(RefundStatus.COMPLETED); refund.setConfirmedAt(now()); refund.setConfirmedBy(actor); refund.setReference(reference.trim());
        refundRepository.saveAndFlush(refund);
        boolean pending=refundRepository.findAllByPaymentIdOrderByIdAsc(payment.getId()).stream().anyMatch(r->r.getStatus()==RefundStatus.PENDING);
        payment.setStatus(complete.add(refund.getAmount()).compareTo(payment.getAmount())==0?PaymentStatus.REFUNDED:
                pending||"CANCELLED".equals(locked.orderStatus())?PaymentStatus.REFUND_PENDING:PaymentStatus.PARTIALLY_REFUNDED);
        paymentRepository.saveAndFlush(payment);
        if(payment.getStatus()==PaymentStatus.REFUNDED) {
            notifyOrderPayment(payment,"REFUNDED","Đã hoàn tiền "+refund.getAmount().toPlainString()+" VND (chứng từ: "+reference.trim()+").","refund-completed-"+refundId);
        }
        return paymentMapper.toRefundResponse(refund);
    }
}
