package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AfterSalesDtos.*;
import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.repository.AfterSalesRepository;
import iuh.fit.soleva.core.repository.PaymentRepository;
import iuh.fit.soleva.core.entity.PaymentStatus;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import static iuh.fit.soleva.core.service.CheckoutPricingService.*;

@Service @RequiredArgsConstructor
public class AfterSalesService {
    private final AfterSalesRepository data;
    private final OrderWorkflowService orders;
    private final CheckoutPricingService pricing;
    private final TransactionTemplate transactions;
    private final PaymentRepository payments;
    private final CatalogImageStorage storage;
    private static final List<String> STATES=List.of("REQUESTED","APPROVED","REJECTED","COMPLETED","CANCELLED");
    private static final List<String> SETTLED=List.of("PAID","REFUND_PENDING","PARTIALLY_REFUNDED");

    @Value("${soleva.after-sales.window-days:14}")
    private long windowDays=14;
    @Value("${soleva.after-sales.return-warehouse-name:Kho Hậu Mãi SOLEVA}")
    private String returnWarehouseName="Kho Hậu Mãi SOLEVA";
    @Value("${soleva.after-sales.return-warehouse-phone:0983823558}")
    private String returnWarehousePhone="0983823558";
    @Value("${soleva.after-sales.return-warehouse-address:Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh}")
    private String returnWarehouseAddress="Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh";

    private long windowDays(){return windowDays>0?windowDays:14;}

    @Transactional(readOnly=true)
    public Options options(long orderId,long user){
        var order=order(orderId,false);owner(order,user);
        boolean cancellation=List.of("PENDING_CONFIRMATION","CONFIRMED").contains(order.get("status"));
        var pendingRow=data.one("SELECT id FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL' AND status='REQUESTED'",orderId);
        boolean pending=pendingRow!=null && pendingRow.get("id")!=null;
        var payment=payment(orderId,false);
        LocalDateTime baseline=effectiveCompletedAt(order);
        boolean withinWindow=baseline==null || !baseline.plusDays(windowDays()).isBefore(LocalDateTime.now(ZoneOffset.UTC));
        var lines=new ArrayList<>(data.query("SELECT * FROM order_items WHERE order_id=? ORDER BY id",orderId).stream().map(i->new Line(
                i.get("id").toString(),(String)i.get("product_name_snapshot"),(String)i.get("color_name_snapshot"),(String)i.get("size_label_snapshot"),
                withinWindow?Math.max(0,(int)n(i,"quantity")-data.claimed(n(i,"id"),false)):0)).toList());
        for(var received:data.query("""
                SELECT e.id,e.order_item_id,e.quantity,e.received_at,i.product_name_snapshot,c.name color,s.label size
                FROM exchange_requests e JOIN order_items i ON i.id=e.order_item_id
                JOIN product_variants v ON v.id=e.replacement_variant_id JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id
                WHERE e.order_id=? AND e.status='COMPLETED' AND e.received_at IS NOT NULL ORDER BY e.id
                """,orderId)) {
            boolean inTime=!date(received.get("received_at")).plusDays(windowDays()).isBefore(LocalDateTime.now(ZoneOffset.UTC));
            int remaining=inTime?Math.max(0,(int)n(received,"quantity")-data.claimed(n(received,"order_item_id"),n(received,"id"),false)):0;
            lines.add(new Line(id(received,"order_item_id"),(String)received.get("product_name_snapshot"),(String)received.get("color"),(String)received.get("size"),remaining,id(received,"id")));
        }
        boolean returns="COMPLETED".equals(order.get("status"))&&payment!=null&&SETTLED.contains(payment.get("status"))&&lines.stream().anyMatch(i->i.remainingQuantity()>0);
        boolean requiresApproval="CONFIRMED".equals(order.get("status"));
        boolean cancellationRequiresRefundBankAccount=payment!=null&&"PAID".equals(payment.get("status"));
        String cancellationMessage=pending?"Đơn đã có yêu cầu hủy đang chờ xử lý.":
                "PENDING_CONFIRMATION".equals(order.get("status"))?"Đơn chưa được cửa hàng xác nhận nên bạn có thể hủy ngay. Nếu đơn được xác nhận trước khi bạn gửi, hệ thống sẽ chuyển thành yêu cầu chờ duyệt.":
                requiresApproval?"Đơn đã được xác nhận. Yêu cầu hủy cần quản trị viên duyệt trước khi giao hàng.":"Không thể hủy đơn đã giao vận hoặc đã kết thúc.";
        String returnMessage="COMPLETED".equals(order.get("status")) && payment!=null && SETTLED.contains(payment.get("status")) && !returns && !withinWindow
                ?"Đã quá thời hạn trả hàng "+windowDays()+" ngày kể từ khi đơn hàng hoàn thành."
                :"Chọn sản phẩm và số lượng trả trong vòng "+windowDays()+" ngày. Hoàn theo giá thực trả sau giảm giá, không hoàn phí vận chuyển. Số lượng đã gửi đổi chưa hoàn tất hoặc đang yêu cầu trả không được gửi trùng.";
        return new Options(cancellation&&!pending,requiresApproval,cancellationRequiresRefundBankAccount,cancellationMessage,
                returns&&lines.stream().anyMatch(i->i.remainingQuantity()>0),
                returnMessage,lines,returnWarehouseName,returnWarehousePhone,returnWarehouseAddress);
    }

    @Transactional(readOnly=true)
    public PageResponse<View> list(long user,boolean operator,Long orderId,String type,String status,int page,int size){
        page(page,size);var where=new StringBuilder(" WHERE 1=1");var args=new ArrayList<Object>();
        if(!operator){where.append(" AND user_id=?");args.add(user);}
        if(orderId!=null){where.append(" AND order_id=?");args.add(orderId);}
        if(type!=null&&!type.isBlank()){if(!List.of("CANCEL","RETURN").contains(type))throw error(400,"BAD_TYPE","Loại yêu cầu không hợp lệ.");where.append(" AND request_type=?");args.add(type);}
        if(status!=null&&!status.isBlank()){if(!STATES.contains(status))throw error(400,"BAD_STATUS","Trạng thái không hợp lệ.");where.append(" AND status=?");args.add(status);}
        long total=n(data.one("SELECT COUNT(*) n FROM after_sales_requests"+where,args.toArray()),"n");
        args.add(size);args.add((long)page*size);
        var items=data.query("SELECT id FROM after_sales_requests"+where+" ORDER BY id DESC LIMIT ? OFFSET ?",args.toArray()).stream().map(r->view(n(r,"id"))).toList();
        return new PageResponse<>(items,page,size,total,(int)((total+size-1)/size));
    }

    public View create(long user,Create request){return create(user,request,true);}
    private View create(long user,Create request,boolean requireRefundBankAccount){return write(request.orderId(),user,()->{
        var order=order(request.orderId(),true);owner(order,user);
        var previous=data.one("SELECT * FROM after_sales_requests WHERE user_id=? AND request_key=? FOR UPDATE",user,request.requestKey().toString());
        if(previous!=null){
            boolean hasStoredBank=previous.get("refund_bank_name")!=null||previous.get("refund_account_number")!=null||previous.get("refund_account_holder")!=null;
            boolean checkBank=hasStoredBank||"RETURN".equals(previous.get("request_type"))||(previous.get("refund_amount")!=null&&((BigDecimal)previous.get("refund_amount")).signum()>0);
            List<String> storedImages="RETURN".equals(request.type())?pricing.decodeStringList((String)previous.get("evidence_images_json")):List.of();
            List<String> incomingImages="RETURN".equals(request.type())?normalizeKeyList(request.evidenceImages()):List.of();
            if(!request.type().equals(previous.get("request_type")) || n(previous,"order_id")!=request.orderId()
                || !Objects.equals(id(previous,"order_item_id"),request.orderItemId()==null?null:request.orderItemId().toString())
                || !Objects.equals(previous.get("quantity"),request.quantity()) || !request.reason().trim().equals(previous.get("reason"))
                || !Objects.equals(id(previous,"source_exchange_id"),request.sourceExchangeId()==null?null:request.sourceExchangeId().toString())
                || !Objects.equals(storedImages,incomingImages)
                || (checkBank && (!Objects.equals(previous.get("refund_bank_name"),request.bankName())
                    || !Objects.equals(previous.get("refund_account_number"),request.accountNumber())
                    || !Objects.equals(previous.get("refund_account_holder"),request.accountHolder()))))
                throw error(409,"KEY_REUSED","Mã yêu cầu đã dùng cho nội dung khác.");
            return view(n(previous,"id"));
        }
        BigDecimal refund=BigDecimal.ZERO;
        Long returnVariantId=null;
        List<String> evidence=List.of();
        if("CANCEL".equals(request.type())){
            if(request.orderItemId()!=null||request.quantity()!=null||request.sourceExchangeId()!=null)throw error(400,"BAD_CANCEL","Yêu cầu hủy áp dụng cho toàn bộ đơn.");
            if(!List.of("PENDING_CONFIRMATION","CONFIRMED").contains(order.get("status")))throw error(409,"CANCEL_NOT_ALLOWED","Chỉ yêu cầu hủy trước khi giao hàng.");
            if(data.one("SELECT id FROM after_sales_requests WHERE order_id=? AND request_type='CANCEL' AND status='REQUESTED' FOR UPDATE",request.orderId())!=null)
                throw error(409,"CANCEL_PENDING","Đã có yêu cầu hủy đang chờ xử lý.");
            var payment=payment(request.orderId(),true);if(payment!=null&&"PAID".equals(payment.get("status")))refund=(BigDecimal)payment.get("amount");
        }else{
            if(!"RETURN".equals(request.type())||request.orderItemId()==null||request.quantity()==null||request.quantity()<1||request.quantity()>999)
                throw error(400,"BAD_RETURN","Cần chọn sản phẩm và số lượng trả từ 1 đến 999.");
            evidence=TrackingCodeSupport.validateEvidenceImages(storage,request.evidenceImages(),true);
            var item=data.one("SELECT * FROM order_items WHERE id=? AND order_id=? FOR UPDATE",request.orderItemId(),request.orderId());if(item==null)throw missing();
            var source=returnSource(request.orderItemId(),item,request.sourceExchangeId(),true);
            requireReturn(order,payment(request.orderId(),true),LocalDateTime.now(ZoneOffset.UTC),source.receivedAt());
            int claimed=request.sourceExchangeId()==null?data.claimed(request.orderItemId(),true):data.claimed(request.orderItemId(),request.sourceExchangeId(),true);
            if(request.quantity()>source.quantity()-claimed)throw error(409,"RETURN_QUANTITY","Số lượng vượt phần hàng còn được trả hoặc đã gửi đổi/trả.");
            returnVariantId=source.variantId();
            refund=refundAmount(order,item,request.quantity());
            if(refund.signum()<=0)throw error(409,"NOT_REFUNDABLE","Phần hàng này không còn giá trị thanh toán để hoàn.");
        }
        boolean needsBankAccount="RETURN".equals(request.type())||("CANCEL".equals(request.type())&&refund.signum()>0);
        String bankName=needsBankAccount?blankToNull(request.bankName()):null;
        String accountNumber=needsBankAccount?blankToNull(request.accountNumber()):null;
        String accountHolder=needsBankAccount?blankToNull(request.accountHolder()):null;
        if(needsBankAccount&&(requireRefundBankAccount||bankName!=null||accountNumber!=null||accountHolder!=null)){
            if(bankName==null||bankName.length()<2||bankName.length()>160)throw error(400,"REFUND_BANK_REQUIRED","Vui lòng nhập tên ngân hàng nhận hoàn tiền (2 đến 160 ký tự).");
            if(accountNumber==null||!accountNumber.matches("[A-Za-z0-9]{4,40}"))throw error(400,"REFUND_ACCOUNT_INVALID","Vui lòng nhập số tài khoản nhận hoàn gồm 4 đến 40 chữ hoặc số.");
            if(accountHolder==null||accountHolder.length()<2||accountHolder.length()>160)throw error(400,"REFUND_HOLDER_REQUIRED","Vui lòng nhập tên chủ tài khoản nhận hoàn tiền (2 đến 160 ký tự).");
        }
        String evidenceJson=evidence.isEmpty()?null:pricing.encode(evidence);
        data.update("INSERT INTO after_sales_requests(request_key,request_type,user_id,order_id,order_item_id,quantity,reason,evidence_images_json,refund_amount,refund_bank_name,refund_account_number,refund_account_holder,source_exchange_id,return_variant_id) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                request.requestKey().toString(),request.type(),user,request.orderId(),request.orderItemId(),request.quantity(),request.reason().trim(),evidenceJson,refund,bankName,accountNumber,accountHolder,request.sourceExchangeId(),returnVariantId);
        long id=n(data.one("SELECT LAST_INSERT_ID() id"),"id");
        if(bankName!=null&&accountNumber!=null&&accountHolder!=null){
            data.update("UPDATE users SET refund_bank_name=?,refund_account_number=?,refund_account_holder=? WHERE id=? AND (refund_account_number IS NULL OR refund_account_number='')",
                    bankName,accountNumber,accountHolder,user);
        }
        // Decide from the locked order, so approval and customer cancellation cannot race.
        if("CANCEL".equals(request.type())&&"PENDING_CONFIRMATION".equals(order.get("status"))){
            orders.cancelFromAfterSales(request.orderId(),user,false,request.reason().trim(),n(order,"version"));
            linkCancellationRefund(id,request.orderId(),bankName,accountNumber,accountHolder);
            update(id,"COMPLETED","Khách tự hủy đơn trước khi cửa hàng xác nhận.",user,false);
        }else event(id,user,null,"REQUESTED",request.reason().trim());
        return view(id);
    });}

    public View requestCancellation(long order,long user,String reason,long version){
        var userRow=data.one("SELECT refund_bank_name,refund_account_number,refund_account_holder FROM users WHERE id=?",user);
        String bName=userRow==null?null:blankToNull((String)userRow.get("refund_bank_name"));
        String aNum=userRow==null?null:blankToNull((String)userRow.get("refund_account_number"));
        String aHolder=userRow==null?null:blankToNull((String)userRow.get("refund_account_holder"));
        return create(user,new Create(UUID.randomUUID(),"CANCEL",order,null,null,reason,bName,aNum,aHolder),false);
    }

    public View submitReturnShipment(long id,long user,Shipment request){return forRequest(id,user,()->{
        var row=locked(id);if(n(row,"user_id")!=user)throw missing();
        if(!"RETURN".equals(row.get("request_type")))throw error(400,"BAD_TYPE","Chỉ cập nhật vận đơn cho yêu cầu trả hàng.");
        if(!"APPROVED".equals(row.get("status")))throw error(409,"REQUEST_STATE","Chỉ nhập mã vận đơn khi cửa hàng đã duyệt trả hàng.");
        version(row,request.version());
        String currentDelivery=(String)row.get("return_delivery_status");
        if("DELIVERED_TO_SHOP".equals(currentDelivery))
            throw error(409,"RETURN_SHIPMENT_LOCKED","Cửa hàng đã nhận và kiểm tra hàng trả tại kho.");
        String carrier=request.carrier().trim(),tracking=TrackingCodeSupport.normalize(request.trackingCode());
        if(tracking==null)throw error(400,"TRACKING_REQUIRED","Vui lòng nhập mã vận đơn.");
        if(TrackingCodeSupport.usedElsewhereForReturn(data::one,tracking,n(row,"order_id")))
            throw error(409,"DUPLICATE_TRACKING_CODE","Mã vận đơn đã được gắn cho đơn hàng hoặc vận đơn khác.");
        data.update("UPDATE after_sales_requests SET return_carrier=?,return_tracking_code=?,return_delivery_status='IN_TRANSIT',return_shipped_at=UTC_TIMESTAMP(6),return_delivered_at=NULL,version=version+1 WHERE id=?",
                carrier,tracking,id);
        event(id,user,null,"APPROVED","Khách đã gửi hàng trả qua "+carrier+" · MVĐ: "+tracking);
        return view(id);
    });}

    public View withdraw(long id,long user,long version){return forRequest(id,user,()->{
        var row=locked(id);if(n(row,"user_id")!=user)throw missing();
        if("CANCELLED".equals(row.get("status")))return view(id);
        version(row,version);if(!"REQUESTED".equals(row.get("status")))throw error(409,"REQUEST_STATE","Chỉ rút yêu cầu đang chờ duyệt.");
        update(id,"CANCELLED","Khách rút yêu cầu.",user,false);return view(id);
    });}

    public View process(long id,long actor,Decision decision){return forRequest(id,actor,()->{
        var row=locked(id);String before=(String)row.get("status"),type=(String)row.get("request_type");
        if("COMPLETED".equals(before)&&("COMPLETED".equals(decision.status())||"CANCEL".equals(type)&&"APPROVED".equals(decision.status())))return view(id);
        version(row,decision.version());
        boolean valid="REQUESTED".equals(before)&&List.of("APPROVED","REJECTED").contains(decision.status())
                || "RETURN".equals(type)&&"APPROVED".equals(before)&&List.of("COMPLETED","REJECTED").contains(decision.status());
        if(!valid)throw error(409,"REQUEST_STATE","Không thể xử lý theo bước này.");
        String next=decision.status();
        String note=resolveAfterSalesNote(type,next,decision.note());
        if("CANCEL".equals(type)&&"APPROVED".equals(next)){
            var order=order(n(row,"order_id"),true);
            orders.cancelFromAfterSales(n(row,"order_id"),actor,true,note,n(order,"version"));
            linkCancellationRefund(id,n(row,"order_id"),(String)row.get("refund_bank_name"),(String)row.get("refund_account_number"),(String)row.get("refund_account_holder"));
            next="COMPLETED";
        }else if("RETURN".equals(type)&&!"REJECTED".equals(next)){
            var order=order(n(row,"order_id"),true);var payment=payment(n(row,"order_id"),true);requireReturn(order,payment,date(row.get("created_at")),requestReceipt(row));
            if("COMPLETED".equals(next)){
                completeReturn(row,id,actor,payment,decision.receivedReturned(),decision.restockReturned());
            }
        }
        update(id,next,note,actor,"COMPLETED".equals(next)&&decision.restockReturned());
        notifyAfterSales(row,id,type,next,note);
        return view(id);
    });}

    public View quickComplete(long id,long actor,QuickComplete request){return forRequest(id,actor,()->{
        var row=locked(id);String before=(String)row.get("status"),type=(String)row.get("request_type");
        if(!"RETURN".equals(type))throw error(400,"BAD_TYPE","Hoàn tất nhanh chỉ áp dụng cho yêu cầu trả hàng.");
        if("COMPLETED".equals(before))return view(id);
        version(row,request.version());
        if(!"REQUESTED".equals(before))throw error(409,"REQUEST_STATE","Chỉ hoàn tất trực tiếp cho yêu cầu đang chờ duyệt.");
        var order=order(n(row,"order_id"),true);var payment=payment(n(row,"order_id"),true);requireReturn(order,payment,date(row.get("created_at")),requestReceipt(row));
        completeReturn(row,id,actor,payment,request.receivedReturned(),request.restockReturned());
        String note=resolveAfterSalesNote("RETURN","COMPLETED",request.note());
        update(id,"COMPLETED",note,actor,request.restockReturned());
        notifyAfterSales(row,id,"RETURN","COMPLETED",note);
        return view(id);
    });}

    private void completeReturn(Map<String,Object> row,long id,long actor,Map<String,Object> payment,boolean receivedReturned,boolean restockReturned){
        if(!receivedReturned)throw error(400,"GOODS_NOT_RECEIVED","Cần xác nhận đã nhận và kiểm tra hàng trả.");
        long variant=row.get("return_variant_id")!=null
                ? n(row,"return_variant_id")
                : n(data.one("SELECT variant_id FROM order_items WHERE id=?",n(row,"order_item_id")),"variant_id");
        if(restockReturned){
            data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE",variant);
            data.update("UPDATE product_variants SET stock_quantity=stock_quantity+?,version=version+1 WHERE id=?",row.get("quantity"),variant);
            data.update("INSERT INTO inventory_movements(variant_id,order_id,delta_quantity,reason,operation_key,actor_id) VALUES(?,?,?,'RETURN_RECEIVED',?,?)",
                    variant,row.get("order_id"),row.get("quantity"),"return-stock-"+id,actor);
        }
        BigDecimal reserved=data.query("SELECT amount FROM refunds WHERE payment_id=? AND status<>'FAILED' FOR UPDATE",n(payment,"id")).stream()
                .map(r->(BigDecimal)r.get("amount")).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(reserved.add((BigDecimal)row.get("refund_amount")).compareTo((BigDecimal)payment.get("amount"))>0)throw error(409,"REFUND_LIMIT","Tổng tiền hoàn vượt số tiền đã nhận.");
        String bankName=(String)row.get("refund_bank_name"),accountNumber=(String)row.get("refund_account_number"),accountHolder=(String)row.get("refund_account_holder");
        if(bankName!=null&&accountNumber!=null&&accountHolder!=null){
            data.update("INSERT INTO refunds(payment_id,operation_key,amount,reason,bank_name,account_number,account_holder,bank_account_updated_at) VALUES(?,?,?,?,?,?,?,UTC_TIMESTAMP(6))",
                    payment.get("id"),"return-refund-"+id,row.get("refund_amount"),"Hoàn tiền hàng trả theo yêu cầu #"+id+"; "+row.get("quantity")+" sản phẩm.",
                    bankName,accountNumber,accountHolder);
        }else{
            data.update("INSERT INTO refunds(payment_id,operation_key,amount,reason) VALUES(?,?,?,?)",payment.get("id"),"return-refund-"+id,row.get("refund_amount"),"Hoàn tiền hàng trả theo yêu cầu #"+id+"; "+row.get("quantity")+" sản phẩm.");
        }
        long refund=n(data.one("SELECT LAST_INSERT_ID() id"),"id");
        data.update("UPDATE after_sales_requests SET refund_id=?,return_delivery_status='DELIVERED_TO_SHOP',return_delivered_at=COALESCE(return_delivered_at,UTC_TIMESTAMP(6)) WHERE id=?",refund,id);
        var storedPayment=payments.findByIdForUpdate(n(payment,"id")).orElseThrow(this::missing);
        storedPayment.setStatus(PaymentStatus.REFUND_PENDING);payments.saveAndFlush(storedPayment);
    }

    private String resolveAfterSalesNote(String type,String status,String rawNote){
        String note=rawNote==null?"":rawNote.trim();
        if("REJECTED".equals(status)&&note.isBlank())throw error(400,"NOTE_REQUIRED","Cần nhập lý do từ chối yêu cầu.");
        if(!note.isBlank())return note;
        if("CANCEL".equals(type))return "Đã duyệt hủy đơn theo yêu cầu của khách.";
        return "APPROVED".equals(status)?"Đã duyệt yêu cầu trả hàng, chờ nhận hàng gửi về để kiểm tra.":"Đã nhận, kiểm tra hàng trả và lập khoản chờ hoàn tiền.";
    }

    private void notifyAfterSales(Map<String,Object> row,long requestId,String type,String status,String note){
        var order=data.one("SELECT order_code,recipient_name,recipient_email,user_id FROM orders WHERE id=?",row.get("order_id"));
        if(order==null||order.get("recipient_email")==null||order.get("user_id")==null)return;
        String eventKey="after-sales-"+requestId+"-"+status+"-"+(n(row,"version")+1);
        Object refundAmount=row.get("refund_amount");
        data.update("""
            INSERT IGNORE INTO email_outbox(event_key,user_id,template_code,recipient_email,payload)
            VALUES(?,?,?,?,?)
            """,eventKey,order.get("user_id"),"AFTER_SALES_UPDATED",order.get("recipient_email"),
            pricing.encode(Map.of("requestId",Long.toString(requestId),"type",type,"orderCode",order.get("order_code"),
                    "fullName",order.get("recipient_name")==null?"":order.get("recipient_name"),
                    "status",status,"note",note,"refundAmount",refundAmount==null?"0":((BigDecimal)refundAmount).toPlainString())));
    }

    @Transactional(readOnly=true)
    public PageResponse<RefundView> refunds(String status,int page,int size){
        page(page,size);if(!status.isBlank()&&!List.of("PENDING","COMPLETED","FAILED").contains(status))throw error(400,"BAD_STATUS","Trạng thái khoản hoàn không hợp lệ.");
        String filter=status.isBlank()?"":" WHERE r.status=?";var args=new ArrayList<Object>();if(!status.isBlank())args.add(status);
        long total=n(data.one("SELECT COUNT(*) n FROM refunds r"+filter,args.toArray()),"n");args.add(size);args.add((long)page*size);
        var items=data.query("""
            SELECT r.*,p.order_id,o.order_code,u.full_name customer_name,u.email customer_email FROM refunds r
            JOIN payments p ON p.id=r.payment_id JOIN orders o ON o.id=p.order_id JOIN users u ON u.id=o.user_id
            """+filter+" ORDER BY r.id DESC LIMIT ? OFFSET ?",args.toArray()).stream().map(r->new RefundView(id(r,"id"),id(r,"order_id"),(String)r.get("order_code"),
                    (String)r.get("customer_name"),(String)r.get("customer_email"),id(r,"payment_id"),(BigDecimal)r.get("amount"),(String)r.get("status"),(String)r.get("reason"),(String)r.get("reference"),date(r.get("created_at")),
                    r.get("account_number")!=null ? new iuh.fit.soleva.core.dto.RefundBankAccountDtos.View((String)r.get("bank_name"),(String)r.get("account_number"),(String)r.get("account_holder"),date(r.get("bank_account_updated_at"))) : null,
                    r.get("bank_name")!=null && r.get("account_number")!=null && r.get("account_holder")!=null,n(r,"version"))).toList();
        return new PageResponse<>(items,page,size,total,(int)((total+size-1)/size));
    }

    @Transactional(readOnly=true)
    public PendingCounts pendingCounts(){
        var orderCounts=statusCountMap(data.query("SELECT status,COUNT(*) n FROM orders GROUP BY status"),null);
        var afterSalesRows=data.query("SELECT request_type,status,COUNT(*) n FROM after_sales_requests GROUP BY request_type,status");
        var cancelCounts=statusCountMap(afterSalesRows,"CANCEL");
        var returnCounts=statusCountMap(afterSalesRows,"RETURN");
        var exchangeCounts=statusCountMap(data.query("SELECT status,COUNT(*) n FROM exchange_requests GROUP BY status"),null);
        var refundCounts=statusCountMap(data.query("SELECT status,COUNT(*) n FROM refunds GROUP BY status"),null);
        var actionableRow=data.one("SELECT COUNT(*) n FROM orders o LEFT JOIN payments p ON p.order_id=o.id WHERE o.status='PENDING_CONFIRMATION' AND (o.payment_method='COD' OR p.status='PAID')");
        long pendingOrders=actionableRow==null?0L:n(actionableRow,"n");
        var claimRow=data.one("SELECT COUNT(*) n FROM orders o JOIN payments p ON p.order_id=o.id WHERE o.status IN ('PENDING_CONFIRMATION','CONFIRMED') AND p.method='BANK_QR' AND p.status='UNPAID' AND p.claim_status='REPORTED'");
        long paymentClaims=claimRow==null?0L:n(claimRow,"n");
        long cancelRequests=cancelCounts.getOrDefault("REQUESTED",0L);
        long exchangeRequests=exchangeCounts.getOrDefault("REQUESTED",0L)+exchangeCounts.getOrDefault("APPROVED",0L)
                +exchangeCounts.getOrDefault("SHIPPING",0L)+exchangeCounts.getOrDefault("DELIVERY_FAILED",0L);
        long returnRequests=returnCounts.getOrDefault("REQUESTED",0L)+returnCounts.getOrDefault("APPROVED",0L);
        long pendingRefunds=refundCounts.getOrDefault("PENDING",0L);
        return new PendingCounts(pendingOrders,paymentClaims,cancelRequests,exchangeRequests,returnRequests,pendingRefunds,
                Map.of("orders",orderCounts,"cancel",cancelCounts,"exchange",exchangeCounts,"return",returnCounts,"refunds",refundCounts));
    }

    private Map<String,Long> statusCountMap(List<Map<String,Object>> rows,String requestType){
        Map<String,Long> counts=new LinkedHashMap<>();
        long total=0L;
        for(var row:rows){
            if(requestType!=null && !requestType.equals(row.get("request_type")))continue;
            String status=(String)row.get("status");
            long count=n(row,"n");
            if(status!=null){counts.put(status,counts.getOrDefault(status,0L)+count);total+=count;}
        }
        counts.put("",total);
        return counts;
    }

    private void linkCancellationRefund(long id,long orderId,String bankName,String accountNumber,String accountHolder){
        var refund=data.one("SELECT id,amount FROM refunds WHERE operation_key=?","cancel-"+orderId);
        data.update("UPDATE after_sales_requests SET refund_id=?,refund_amount=? WHERE id=?",refund==null?null:n(refund,"id"),refund==null?BigDecimal.ZERO:refund.get("amount"),id);
        if(refund!=null&&bankName!=null&&accountNumber!=null&&accountHolder!=null){
            data.update("UPDATE refunds SET bank_name=?,account_number=?,account_holder=?,bank_account_updated_at=UTC_TIMESTAMP(6) WHERE id=? AND account_number IS NULL",
                    bankName,accountNumber,accountHolder,n(refund,"id"));
        }
    }
    private static String blankToNull(String value){return value==null||value.isBlank()?null:value.trim();}
    private static List<String> normalizeKeyList(List<String> raw){
        if(raw==null||raw.isEmpty())return List.of();
        return raw.stream().filter(Objects::nonNull).map(s->s.trim().toLowerCase(Locale.ROOT)).filter(s->!s.isBlank()).distinct().toList();
    }
    private BigDecimal refundAmount(Map<String,Object> order,Map<String,Object> item,int quantity){
        BigDecimal subtotal=(BigDecimal)order.get("subtotal"),net=subtotal.subtract((BigDecimal)order.get("discount_amount"));
        if(subtotal.signum()<=0)return BigDecimal.ZERO;
        BigDecimal prior=(BigDecimal)data.one("SELECT COALESCE(SUM(line_total),0) amount FROM order_items WHERE order_id=? AND id<?",order.get("id"),item.get("id")).get("amount");
        BigDecimal entitlement=prior.add((BigDecimal)item.get("line_total")).multiply(net).divide(subtotal,0,RoundingMode.DOWN)
                .subtract(prior.multiply(net).divide(subtotal,0,RoundingMode.DOWN));
        var returns=data.returns(n(item,"id"),true);
        long used=returns.stream().mapToLong(r->n(r,"quantity")).sum();
        BigDecimal allocated=returns.stream().map(r->(BigDecimal)r.get("refund_amount")).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal available=entitlement.subtract(allocated).max(BigDecimal.ZERO);
        return used+quantity==n(item,"quantity")?available:entitlement.multiply(BigDecimal.valueOf(quantity)).divide(BigDecimal.valueOf(n(item,"quantity")),0,RoundingMode.DOWN).min(available);
    }
    private void requireReturn(Map<String,Object> order,Map<String,Object> payment,LocalDateTime submittedAt,LocalDateTime receivedAt){
        if(!"COMPLETED".equals(order.get("status"))||payment==null||!SETTLED.contains(payment.get("status")))throw error(409,"RETURN_NOT_ALLOWED","Chỉ trả hàng từ đơn đã hoàn thành và đã thu tiền.");
        LocalDateTime baseline=receivedAt==null?effectiveCompletedAt(order):receivedAt;
        if(baseline!=null&&baseline.plusDays(windowDays()).isBefore(submittedAt==null?LocalDateTime.now(ZoneOffset.UTC):submittedAt))throw error(409,"RETURN_WINDOW_EXPIRED","Đã quá thời hạn trả hàng "+windowDays()+" ngày kể từ lần nhận hàng này.");
    }
    private LocalDateTime effectiveCompletedAt(Map<String,Object> order){
        var completion=data.one("SELECT MAX(occurred_at) completed_at FROM order_status_history WHERE order_id=? AND to_status='COMPLETED'",order.get("id"));
        return completion!=null&&completion.get("completed_at")!=null?date(completion.get("completed_at")):date(order.get("updated_at"));
    }
    private record ReturnSource(long variantId,int quantity,LocalDateTime receivedAt) {}
    private ReturnSource returnSource(long itemId,Map<String,Object> item,Long sourceId,boolean lock){
        if(sourceId==null)return new ReturnSource(n(item,"variant_id"),(int)n(item,"quantity"),null);
        var received=data.one("SELECT * FROM exchange_requests WHERE id=?"+(lock?" FOR UPDATE":""),sourceId);
        if(received==null||n(received,"order_item_id")!=itemId)throw missing();
        if(!"COMPLETED".equals(received.get("status"))||received.get("received_at")==null)
            throw error(409,"EXCHANGE_NOT_RECEIVED","Chỉ trả sản phẩm đổi sau khi xác nhận đã nhận hàng.");
        return new ReturnSource(n(received,"replacement_variant_id"),(int)n(received,"quantity"),date(received.get("received_at")));
    }
    private LocalDateTime requestReceipt(Map<String,Object> request){
        if(request.get("source_exchange_id")==null)return null;
        var received=data.one("SELECT received_at FROM exchange_requests WHERE id=? AND order_item_id=? AND status='COMPLETED'",request.get("source_exchange_id"),request.get("order_item_id"));
        if(received==null||received.get("received_at")==null)throw missing();
        return date(received.get("received_at"));
    }
    private Map<String,Object> order(long id,boolean lock){var row=data.one("SELECT * FROM orders WHERE id=?"+(lock?" FOR UPDATE":""),id);if(row==null)throw missing();return row;}
    private Map<String,Object> payment(long id,boolean lock){return data.one("SELECT * FROM payments WHERE order_id=?"+(lock?" FOR UPDATE":""),id);}
    private Map<String,Object> locked(long id){var row=data.one("SELECT * FROM after_sales_requests WHERE id=? FOR UPDATE",id);if(row==null)throw missing();return row;}
    private void owner(Map<String,Object> order,long user){if(n(order,"user_id")!=user)throw missing();}
    private void version(Map<String,Object> row,long expected){if(n(row,"version")!=expected)throw error(409,"STALE_REQUEST","Yêu cầu đã thay đổi. Vui lòng tải lại.");}
    private void update(long id,String status,String note,long actor,boolean restock){data.update("UPDATE after_sales_requests SET status=?,staff_note=?,processed_by=?,restock_returned=?,version=version+1 WHERE id=?",status,note,actor,restock,id);event(id,actor,null,status,note);}
    private void event(long id,Long actor,String actorNameOverride,String status,String note){data.update("INSERT INTO after_sales_events(request_id,actor_id,actor_name_override,status,note) VALUES(?,?,?,?,?)",id,actor,actorNameOverride,status,note);data.update("INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary) VALUES(?,?,?,?,?)",actor,"AFTER_SALES_"+status,"AFTER_SALES",Long.toString(id),pricing.encode(Map.of("note",note)));}
    private View view(long id){var r=data.view(id);if(r==null)throw missing();var history=data.query("SELECT e.*,COALESCE(e.actor_name_override,u.full_name,'Hệ thống') actor_name FROM after_sales_events e LEFT JOIN users u ON u.id=e.actor_id WHERE request_id=? ORDER BY e.id",id).stream().map(e->new Event((String)e.get("status"),(String)e.get("note"),(String)e.get("actor_name"),date(e.get("occurred_at")))).toList();
        return new View(id(r,"id"),(String)r.get("request_type"),id(r,"order_id"),(String)r.get("order_code"),(String)r.get("customer_name"),(String)r.get("customer_email"),id(r,"order_item_id"),(String)r.get("product_name"),(String)r.get("color_name"),(String)r.get("size_label"),(Integer)r.get("quantity"),(String)r.get("reason"),(String)r.get("status"),(BigDecimal)r.get("refund_amount"),id(r,"refund_id"),(String)r.get("refund_status"),(String)r.get("staff_note"),truth(r.get("restock_returned")),n(r,"version"),date(r.get("created_at")),history,(String)r.get("return_carrier"),(String)r.get("return_tracking_code"),date(r.get("return_shipped_at")),pricing.decodeStringList((String)r.get("evidence_images_json")),(String)r.get("return_delivery_status"),date(r.get("return_delivered_at")));}
    private <T>T forRequest(long id,long actor,java.util.function.Supplier<T> work){var row=data.one("SELECT order_id FROM after_sales_requests WHERE id=?",id);if(row==null)throw missing();return write(n(row,"order_id"),actor,work);}
    private <T>T write(long orderId,Long actor,java.util.function.Supplier<T> work){
        var location=data.one("SELECT user_id FROM orders WHERE id=?",orderId);if(location==null)throw missing();
        for(int attempt=0;;attempt++)try{return transactions.execute(tx->{var stream=actor==null?java.util.stream.LongStream.of(n(location,"user_id")):java.util.stream.LongStream.of(n(location,"user_id"),actor);stream.distinct().sorted().forEach(u->data.one("SELECT id FROM users WHERE id=? FOR UPDATE",u));order(orderId,true);return work.get();});}
        catch(org.springframework.dao.DataAccessException ex){boolean retry=ex instanceof org.springframework.dao.TransientDataAccessException;for(Throwable t=ex;t!=null;t=t.getCause())if(t instanceof java.sql.SQLException s&&s.getErrorCode()==1020)retry=true;if(!retry)throw ex;if(attempt>=2)throw error(409,"CONCURRENT_REQUEST","Dữ liệu đang được xử lý ở phiên khác. Vui lòng tải lại.");}
    }
    private void page(int page,int size){if(page<0||page>100000||size<1||size>50)throw error(400,"BAD_PAGE","Phân trang không hợp lệ.");}
    private long n(Map<String,Object> row,String key){return ((Number)row.get(key)).longValue();}
    private String id(Map<String,Object> row,String key){return row.get(key)==null?null:row.get(key).toString();}
    private CatalogException missing(){return error(404,"AFTER_SALES_NOT_FOUND","Không tìm thấy yêu cầu hoặc đơn hàng.");}
    private CatalogException error(int status,String code,String message){return new CatalogException(status,code,message);}
}
