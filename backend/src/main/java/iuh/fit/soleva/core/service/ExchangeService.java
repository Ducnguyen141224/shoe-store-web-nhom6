package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ExchangeDtos.*;
import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.repository.ExchangeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import static iuh.fit.soleva.core.service.CheckoutPricingService.*;

@Service @RequiredArgsConstructor
public class ExchangeService {
    private final ExchangeRepository data;
    private final CheckoutPricingService pricing;
    private final org.springframework.transaction.support.TransactionTemplate transactions;
    private static final List<String> STATUSES=List.of("REQUESTED","APPROVED","REJECTED","COMPLETED","CANCELLED");

    @Value("${soleva.after-sales.window-days:14}")
    private long windowDays=14;
    @Value("${soleva.after-sales.exchange-reserve-days:7}")
    private long reserveDays=7;
    @Value("${soleva.after-sales.return-warehouse-name:Kho Hậu Mãi SOLEVA}")
    private String returnWarehouseName="Kho Hậu Mãi SOLEVA";
    @Value("${soleva.after-sales.return-warehouse-phone:0983823558}")
    private String returnWarehousePhone="0983823558";
    @Value("${soleva.after-sales.return-warehouse-address:Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh}")
    private String returnWarehouseAddress="Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh";

    private long windowDays() { return windowDays>0 ? windowDays : 14; }
    private long reserveDays() { return reserveDays>0 ? reserveDays : 7; }

    @Transactional(readOnly=true)
    public PageResponse<View> list(long user,boolean operator,Long orderId,String status,int page,int size) {
        if(page<0 || page>100000 || size<1 || size>50) throw error(400,"BAD_PAGE","Phân trang không hợp lệ.");
        var where=new StringBuilder(" WHERE 1=1"); var args=new ArrayList<Object>();
        if(!operator) { where.append(" AND user_id=?"); args.add(user); }
        if(orderId!=null) { where.append(" AND order_id=?"); args.add(orderId); }
        if(status!=null && !status.isBlank()) {
            if(!STATUSES.contains(status)) throw error(400,"BAD_STATUS","Trạng thái đổi hàng không hợp lệ.");
            where.append(" AND status=?"); args.add(status);
        }
        long total=number(data.one("SELECT COUNT(*) n FROM exchange_requests"+where,args.toArray()),"n");
        args.add(size); args.add((long)page*size);
        var rows=data.query("SELECT id FROM exchange_requests"+where+" ORDER BY id DESC LIMIT ? OFFSET ?",args.toArray());
        return new PageResponse<>(rows.stream().map(r->view(number(r,"id"))).toList(),page,size,total,(int)((total+size-1)/size));
    }

    @Transactional(readOnly=true)
    public Options options(long itemId,long user) {
        var item=item(itemId); var order=order(number(item,"order_id"),false);
        requireOwner(order,user);
        int remaining=Math.max(0,((Number)item.get("quantity")).intValue()-data.claimed(itemId));
        String problem=eligibility(order,false);
        if(problem!=null) return new Options(false,remaining,problem,List.of(),returnWarehouseName,returnWarehousePhone,returnWarehouseAddress);
        if(remaining==0) return new Options(false,0,"Số lượng của dòng hàng đã được yêu cầu đổi hết.",List.of(),returnWarehouseName,returnWarehousePhone,returnWarehouseAddress);
        long original=number(item,"variant_id"); long product=productId(original);
        var variants=data.query("""
            SELECT v.id,c.name color,s.label size,v.stock_quantity stock FROM product_variants v
            JOIN products p ON p.id=v.product_id JOIN categories cat ON cat.id=p.category_id
            JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id
            WHERE v.product_id=? AND v.id<>? AND v.active=1 AND v.stock_initialized=1
              AND v.stock_quantity>0 AND c.active=1 AND s.active=1 AND p.lifecycle_status='ACTIVE' AND cat.active=1
            ORDER BY c.id,s.sort_order,v.id
            """,product,original).stream().map(r->{
                long variantId=((Number)r.get("id")).longValue();
                int stock=((Number)r.get("stock")).intValue();
                int available=Math.max(0,stock-data.reserved(variantId,0L,false));
                return new Variant(r.get("id").toString(),(String)r.get("color"),(String)r.get("size"),available);
            }).filter(v->v.stock()>0).toList();
        return new Options(!variants.isEmpty(),remaining,variants.isEmpty()?"Chưa có size/màu khác còn hàng để đổi.":"Đổi size/màu cùng sản phẩm trong vòng "+windowDays()+" ngày, không thu chênh lệch giá. Shop giữ size mới "+reserveDays()+" ngày sau khi duyệt.",variants,returnWarehouseName,returnWarehousePhone,returnWarehouseAddress);
    }

    public View create(long user,Create request) { return write(()->createInside(user,request)); }
    private View createInside(long user,Create request) {
        var first=item(request.orderItemId());
        var order=order(number(first,"order_id"),true); requireOwner(order,user);
        var item=data.one("SELECT * FROM order_items WHERE id=? FOR UPDATE",request.orderItemId());
        var existing=data.one("SELECT * FROM exchange_requests WHERE user_id=? AND request_key=? FOR UPDATE",user,request.requestKey().toString());
        if(existing!=null) {
            if(number(existing,"order_item_id")!=request.orderItemId() || number(existing,"replacement_variant_id")!=request.replacementVariantId()
                    || number(existing,"quantity")!=request.quantity() || !request.reason().trim().equals(existing.get("reason")))
                throw error(409,"REQUEST_KEY_REUSED","Khóa yêu cầu đã dùng cho nội dung khác.");
            return view(number(existing,"id"));
        }
        String problem=eligibility(order,true);
        if(problem!=null) throw error(409,"EXCHANGE_NOT_ELIGIBLE",problem);
        if(request.quantity()<1 || request.quantity()>999 || request.quantity()>number(item,"quantity")-data.claimedForUpdate(request.orderItemId()))
            throw error(409,"EXCHANGE_QUANTITY","Số lượng đổi vượt số lượng còn được đổi của dòng hàng.");
        long original=number(item,"variant_id");
        if(original==request.replacementVariantId()) throw error(400,"SAME_VARIANT","Vui lòng chọn size hoặc màu khác.");
        var replacement=data.variant(request.replacementVariantId());
        if(replacement==null || number(replacement,"product_id")!=productId(original))
            throw error(400,"DIFFERENT_PRODUCT","Chỉ đổi size/màu của cùng sản phẩm đã mua.");
        pricing.requireAvailable(replacement,request.quantity());
        int availableStock=((Number)replacement.get("stock_quantity")).intValue()-data.reserved(request.replacementVariantId(),0L,true);
        if(availableStock<request.quantity())
            throw error(409,"INSUFFICIENT_STOCK","Size/màu thay thế không đủ tồn kho khả dụng (đang được giữ cho yêu cầu đổi hàng khác).");
        data.update("INSERT INTO exchange_requests(request_key,user_id,order_id,order_item_id,replacement_variant_id,quantity,reason) VALUES(?,?,?,?,?,?,?)",
                request.requestKey().toString(),user,number(order,"id"),request.orderItemId(),request.replacementVariantId(),request.quantity(),request.reason().trim());
        long id=number(data.one("SELECT LAST_INSERT_ID() id"),"id");
        event(id,user,"REQUESTED",request.reason().trim()); return view(id);
    }

    public View cancel(long id,long user,long version) { return write(()->cancelInside(id,user,version)); }
    private View cancelInside(long id,long user,long version) {
        var row=locked(id); if(number(row,"user_id")!=user) throw missing();
        if("CANCELLED".equals(row.get("status"))) return view(id);
        version(row,version);
        if(!"REQUESTED".equals(row.get("status"))) throw error(409,"EXCHANGE_STATE","Chỉ hủy yêu cầu đang chờ duyệt.");
        data.update("UPDATE exchange_requests SET status='CANCELLED',version=version+1 WHERE id=?",id);
        event(id,user,"CANCELLED","Khách hàng hủy yêu cầu."); return view(id);
    }

    public View submitReturnShipment(long id,long user,Shipment request) { return write(()->submitReturnShipmentInside(id,user,request)); }
    private View submitReturnShipmentInside(long id,long user,Shipment request) {
        var row=locked(id); if(number(row,"user_id")!=user) throw missing();
        if(!"APPROVED".equals(row.get("status"))) throw error(409,"EXCHANGE_STATE","Chỉ cập nhật vận đơn gửi trả khi shop đã duyệt giữ size.");
        version(row,request.version());
        String carrier=request.carrier().trim(), tracking=request.trackingCode().trim();
        data.update("UPDATE exchange_requests SET return_carrier=?,return_tracking_code=?,return_shipped_at=UTC_TIMESTAMP(6),reserve_expires_at=GREATEST(COALESCE(reserve_expires_at,UTC_TIMESTAMP(6)),DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 14 DAY)),version=version+1 WHERE id=?",
                carrier,tracking,id);
        event(id,user,"APPROVED","Khách đã gửi hàng đổi qua "+carrier+" · MVĐ: "+tracking+" (gia hạn giữ size 14 ngày).");
        return view(id);
    }

    public View process(long id,long actor,Decision request) { return write(()->processInside(id,actor,request)); }
    public View quickComplete(long id,long actor,QuickComplete request) { return write(()->quickCompleteInside(id,actor,request)); }

    private View processInside(long id,long actor,Decision request) {
        var row=locked(id); String before=(String)row.get("status");
        if("COMPLETED".equals(before) && "COMPLETED".equals(request.status())) return view(id);
        version(row,request.version());
        boolean valid="REQUESTED".equals(before) && List.of("APPROVED","REJECTED").contains(request.status())
                || "APPROVED".equals(before) && List.of("COMPLETED","REJECTED").contains(request.status());
        if(!valid) throw error(409,"EXCHANGE_STATE","Không thể chuyển yêu cầu theo bước này.");
        String note=resolveExchangeNote(request.status(),request.note());
        LocalDateTime reserveExpiresAt=null;
        if("APPROVED".equals(request.status()) || "COMPLETED".equals(request.status())) {
            var order=order(number(row,"order_id"),false); String problem=eligibility(order,true,date(row.get("created_at")));
            if(problem!=null) throw error(409,"EXCHANGE_NOT_ELIGIBLE",problem);
        }
        if("APPROVED".equals(request.status())) {
            long replacement=number(row,"replacement_variant_id");
            data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE",replacement);
            var replacementRow=data.variant(replacement);
            int quantity=((Number)row.get("quantity")).intValue();
            pricing.requireAvailable(replacementRow,quantity);
            int available=((Number)replacementRow.get("stock_quantity")).intValue()-data.reserved(replacement,id,true);
            if(available<quantity) throw error(409,"INSUFFICIENT_STOCK","Size/màu thay thế không đủ tồn kho khả dụng để giữ chỗ.");
            reserveExpiresAt=LocalDateTime.now(ZoneOffset.UTC).plusDays(reserveDays());
        }
        String outCarrier=blankOrNull(request.outboundCarrier()), outTracking=blankOrNull(request.outboundTrackingCode());
        if("COMPLETED".equals(request.status())) {
            completeExchangeStock(row,id,actor,request.receivedReturned(),request.restockReturned());
        }
        if("COMPLETED".equals(request.status()) && (outCarrier!=null || outTracking!=null)) {
            data.update("UPDATE exchange_requests SET status=?,staff_note=?,processed_by=?,restock_returned=?,reserve_expires_at=?,outbound_carrier=?,outbound_tracking_code=?,version=version+1 WHERE id=?",
                    request.status(),note,actor,request.restockReturned(),reserveExpiresAt,outCarrier,outTracking,id);
        } else {
            data.update("UPDATE exchange_requests SET status=?,staff_note=?,processed_by=?,restock_returned=?,reserve_expires_at=?,version=version+1 WHERE id=?",
                    request.status(),note,actor,"COMPLETED".equals(request.status()) && request.restockReturned(),reserveExpiresAt,id);
        }
        event(id,actor,request.status(),note);
        notifyExchange(row,id,request.status(),note);
        return view(id);
    }

    private View quickCompleteInside(long id,long actor,QuickComplete request) {
        var row=locked(id); String before=(String)row.get("status");
        if("COMPLETED".equals(before)) return view(id);
        version(row,request.version());
        if(!"REQUESTED".equals(before)) throw error(409,"EXCHANGE_STATE","Chỉ hoàn tất trực tiếp cho yêu cầu đang chờ duyệt.");
        var order=order(number(row,"order_id"),false); String problem=eligibility(order,true,date(row.get("created_at")));
        if(problem!=null) throw error(409,"EXCHANGE_NOT_ELIGIBLE",problem);
        completeExchangeStock(row,id,actor,request.receivedReturned(),request.restockReturned());
        String note=resolveExchangeNote("COMPLETED",request.note());
        String outCarrier=blankOrNull(request.outboundCarrier()), outTracking=blankOrNull(request.outboundTrackingCode());
        if(outCarrier!=null || outTracking!=null) {
            data.update("UPDATE exchange_requests SET status='COMPLETED',staff_note=?,processed_by=?,restock_returned=?,reserve_expires_at=NULL,outbound_carrier=?,outbound_tracking_code=?,version=version+1 WHERE id=?",
                    note,actor,request.restockReturned(),outCarrier,outTracking,id);
        } else {
            data.update("UPDATE exchange_requests SET status='COMPLETED',staff_note=?,processed_by=?,restock_returned=?,reserve_expires_at=NULL,version=version+1 WHERE id=?",
                    note,actor,request.restockReturned(),id);
        }
        event(id,actor,"COMPLETED",note);
        notifyExchange(row,id,"COMPLETED",note);
        return view(id);
    }

    private static String blankOrNull(String v) { return v==null||v.isBlank()?null:v.trim(); }

    private void completeExchangeStock(Map<String,Object> row,long id,long actor,boolean receivedReturned,boolean restockReturned) {
        if(!receivedReturned) throw error(400,"RETURN_NOT_RECEIVED","Cần xác nhận đã nhận và kiểm tra hàng trả trước khi hoàn tất.");
        var item=item(number(row,"order_item_id")); long original=number(item,"variant_id"), replacement=number(row,"replacement_variant_id");
        java.util.stream.LongStream.of(original,replacement).distinct().sorted().forEach(v->data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE",v));
        var replacementRow=data.variant(replacement);
        if(replacementRow==null || number(replacementRow,"product_id")!=productId(original)) throw error(409,"DIFFERENT_PRODUCT","Biến thể thay thế không còn phù hợp.");
        int quantity=((Number)row.get("quantity")).intValue();
        pricing.requireAvailable(replacementRow,quantity);
        int available=((Number)replacementRow.get("stock_quantity")).intValue()-data.reserved(replacement,id,true);
        if(available<quantity) throw error(409,"INSUFFICIENT_STOCK","Không đủ tồn kho để hoàn tất đổi hàng.");
        stock(replacement,-quantity,number(row,"order_id"),id,actor,"EXCHANGE_OUT");
        if(restockReturned) stock(original,quantity,number(row,"order_id"),id,actor,"EXCHANGE_RETURN");
    }

    private String resolveExchangeNote(String status,String rawNote) {
        String note=rawNote==null?"":rawNote.trim();
        if("REJECTED".equals(status) && note.isBlank()) throw error(400,"NOTE_REQUIRED","Cần nhập lý do từ chối yêu cầu đổi hàng.");
        if(!note.isBlank()) return note;
        return "APPROVED".equals(status)
                ? "Đã duyệt yêu cầu đổi hàng; giữ size thay thế trong "+reserveDays()+" ngày chờ nhận hàng gửi về."
                : "Đã nhận, kiểm tra hàng trả và hoàn tất đổi sản phẩm.";
    }

    @Scheduled(fixedDelayString="${soleva.after-sales.reserve-expiry-delay-ms:60000}")
    public void expireApprovedExchanges() {
        var due=data.query("SELECT id FROM exchange_requests WHERE status='APPROVED' AND reserve_expires_at IS NOT NULL AND reserve_expires_at<UTC_TIMESTAMP(6) LIMIT 100");
        for(var entry:due) {
            long id=((Number)entry.get("id")).longValue();
            write(()->{
                var row=locked(id);
                if(!"APPROVED".equals(row.get("status")) || row.get("reserve_expires_at")==null
                        || !date(row.get("reserve_expires_at")).isBefore(LocalDateTime.now(ZoneOffset.UTC))) return null;
                long actor=row.get("processed_by")==null?number(row,"user_id"):number(row,"processed_by");
                String note="Tự động hủy do quá hạn "+reserveDays()+" ngày chưa nhận được hàng đổi gửi về.";
                data.update("UPDATE exchange_requests SET status='CANCELLED',staff_note=?,reserve_expires_at=NULL,version=version+1 WHERE id=?",note,id);
                event(id,actor,"CANCELLED",note);
                notifyExchange(row,id,"CANCELLED",note);
                return null;
            });
        }
    }

    private void notifyExchange(Map<String,Object> row,long exchangeId,String status,String note) {
        var order=data.one("SELECT order_code,recipient_name,recipient_email,user_id FROM orders WHERE id=?",row.get("order_id"));
        if(order==null || order.get("recipient_email")==null || order.get("user_id")==null) return;
        String eventKey="exchange-"+exchangeId+"-"+status+"-"+(number(row,"version")+1);
        data.update("""
            INSERT IGNORE INTO email_outbox(event_key,user_id,template_code,recipient_email,payload)
            VALUES(?,?,?,?,?)
            """,eventKey,order.get("user_id"),"EXCHANGE_UPDATED",order.get("recipient_email"),
            pricing.encode(Map.of("requestId",Long.toString(exchangeId),"orderCode",order.get("order_code"),
                    "fullName",order.get("recipient_name")==null?"":order.get("recipient_name"),
                    "status",status,"note",note)));
    }

    private Map<String,Object> locked(long id) {
        var initial=data.one("SELECT order_id FROM exchange_requests WHERE id=?",id); if(initial==null) throw missing();
        order(number(initial,"order_id"),true);
        var row=data.one("SELECT * FROM exchange_requests WHERE id=? FOR UPDATE",id); if(row==null) throw missing(); return row;
    }
    private Map<String,Object> item(long id) { var row=data.one("SELECT * FROM order_items WHERE id=?",id); if(row==null) throw missing(); return row; }
    private Map<String,Object> order(long id,boolean lock) { var row=data.one("SELECT * FROM orders WHERE id=?"+(lock?" FOR UPDATE":""),id); if(row==null) throw missing(); return row; }
    private long productId(long variant) { var row=data.one("SELECT product_id FROM product_variants WHERE id=?",variant); if(row==null) throw missing(); return number(row,"product_id"); }
    private void requireOwner(Map<String,Object> order,long user) { if(number(order,"user_id")!=user) throw missing(); }
    private String eligibility(Map<String,Object> order,boolean lock) {
        return eligibility(order,lock,LocalDateTime.now(ZoneOffset.UTC));
    }
    private String eligibility(Map<String,Object> order,boolean lock,LocalDateTime submittedAt) {
        if(!"COMPLETED".equals(order.get("status"))) return "Chỉ yêu cầu đổi hàng sau khi đơn đã hoàn thành.";
        if(order.get("updated_at")!=null && date(order.get("updated_at")).plusDays(windowDays()).isBefore(submittedAt==null?LocalDateTime.now(ZoneOffset.UTC):submittedAt))
            return "Đã quá thời hạn đổi hàng "+windowDays()+" ngày kể từ khi đơn hàng hoàn thành.";
        var payment=data.one("SELECT status FROM payments WHERE order_id=?"+(lock?" FOR UPDATE":""),number(order,"id"));
        return payment==null || !List.of("PAID","PARTIALLY_REFUNDED","REFUND_PENDING").contains(payment.get("status"))?"Đơn cần được xác nhận đã thanh toán và chưa hoàn tiền toàn bộ.":null;
    }
    private void version(Map<String,Object> row,long expected) { if(number(row,"version")!=expected) throw error(409,"STALE_EXCHANGE","Yêu cầu đã thay đổi. Vui lòng tải lại."); }
    private void stock(long variant,int delta,long order,long exchange,long actor,String reason) {
        if(data.update("UPDATE product_variants SET stock_quantity=stock_quantity+?,version=version+1 WHERE id=? AND stock_quantity+?>=0",delta,variant,delta)!=1)
            throw error(409,"INSUFFICIENT_STOCK","Không đủ tồn kho để hoàn tất đổi hàng.");
        data.update("INSERT INTO inventory_movements(variant_id,order_id,delta_quantity,reason,operation_key,actor_id) VALUES(?,?,?,?,?,?)",
                variant,order,delta,reason,"exchange-"+exchange+"-"+reason,actor);
    }
    private void event(long id,long actor,String status,String note) {
        data.update("INSERT INTO exchange_events(exchange_id,actor_id,status,note) VALUES(?,?,?,?)",id,actor,status,note);
        data.update("INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary) VALUES(?,?,?,?,?)",actor,"EXCHANGE_"+status,"EXCHANGE",Long.toString(id),pricing.encode(Map.of("note",note)));
    }
    private View view(long id) {
        var r=data.view(id); if(r==null) throw missing();
        var history=data.query("SELECT e.status,e.note,e.occurred_at,u.full_name actor_name FROM exchange_events e JOIN users u ON u.id=e.actor_id WHERE e.exchange_id=? ORDER BY e.id",id)
                .stream().map(e->new Event((String)e.get("status"),(String)e.get("note"),(String)e.get("actor_name"),date(e.get("occurred_at")))).toList();
        return new View(r.get("id").toString(),r.get("order_id").toString(),r.get("order_item_id").toString(),r.get("user_id").toString(),
                (String)r.get("order_code"),(String)r.get("customer_name"),(String)r.get("customer_email"),(String)r.get("product_name"),
                (String)r.get("original_color"),(String)r.get("original_size"),(String)r.get("replacement_color"),(String)r.get("replacement_size"),
                ((Number)r.get("quantity")).intValue(),(String)r.get("reason"),(String)r.get("status"),(String)r.get("staff_note"),truth(r.get("restock_returned")),
                number(r,"version"),date(r.get("created_at")),date(r.get("updated_at")),date(r.get("reserve_expires_at")),history,
                (String)r.get("return_carrier"),(String)r.get("return_tracking_code"),date(r.get("return_shipped_at")),
                (String)r.get("outbound_carrier"),(String)r.get("outbound_tracking_code"));
    }
    private long number(Map<String,Object> row,String key) { return ((Number)row.get(key)).longValue(); }
    private <T> T write(java.util.function.Supplier<T> work) {
        for(int attempt=0;;attempt++) {
            try { return transactions.execute(status->work.get()); }
            catch(org.springframework.dao.DataAccessException exception) {
                boolean retry=exception instanceof org.springframework.dao.TransientDataAccessException;
                for(Throwable cause=exception;cause!=null;cause=cause.getCause())
                    if(cause instanceof java.sql.SQLException sql && sql.getErrorCode()==1020) retry=true;
                if(!retry) throw exception;
                if(attempt>=2) throw error(409,"CONCURRENT_EXCHANGE","Dữ liệu đang được xử lý ở phiên khác. Vui lòng tải lại và thử lại.");
            }
        }
    }
    private CatalogException missing() { return error(404,"EXCHANGE_NOT_FOUND","Không tìm thấy dữ liệu đổi hàng."); }
    private CatalogException error(int status,String code,String message) { return new CatalogException(status,code,message); }
}
