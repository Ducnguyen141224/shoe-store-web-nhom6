package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.ExchangeDtos.*;
import iuh.fit.soleva.core.dto.ShippingWebhookDtos;
import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.repository.ExchangeRepository;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import static iuh.fit.soleva.core.service.CheckoutPricingService.*;

@Service @RequiredArgsConstructor @lombok.extern.slf4j.Slf4j
public class ExchangeService {
    private final ExchangeRepository data;
    private final CheckoutPricingService pricing;
    private final org.springframework.transaction.support.TransactionTemplate transactions;
    private final CatalogImageStorage storage;
    private static final List<String> STATUSES=List.of("REQUESTED","APPROVED","SHIPPING","DELIVERY_FAILED","REJECTED","COMPLETED","CANCELLED");
    private static final int AUTO_RECEIPT_DAYS=14;

    @Value("${soleva.after-sales.window-days:14}")
    private long windowDays=14;
    @Value("${soleva.after-sales.max-exchanges-per-item:2}")
    private int maxExchangesPerItem=2;
    @Value("${soleva.after-sales.exchange-reserve-days:7}")
    private long reserveDays=7;
    @Value("${soleva.after-sales.return-warehouse-name:Kho Hậu Mãi SOLEVA}")
    private String returnWarehouseName="Kho Hậu Mãi SOLEVA";
    @Value("${soleva.after-sales.return-warehouse-phone:0983823558}")
    private String returnWarehousePhone="0983823558";
    @Value("${soleva.after-sales.return-warehouse-address:Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh}")
    private String returnWarehouseAddress="Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh";

    private long windowDays() { return windowDays>0 ? windowDays : 14; }
    private int maxExchanges() { return maxExchangesPerItem>0 ? maxExchangesPerItem : 2; }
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
    public List<Holding> holdings(long orderId,long user) {
        var order=order(orderId,false); requireOwner(order,user);
        if(!"COMPLETED".equals(order.get("status")))return List.of();
        var payment=data.one("SELECT status FROM payments WHERE order_id=?",orderId);
        if(payment==null||!List.of("PAID","PARTIALLY_REFUNDED","REFUND_PENDING").contains(payment.get("status")))return List.of();
        var holdings=new ArrayList<Holding>();
        if(eligibility(order,false)==null) {
            for(var item:data.query("SELECT * FROM order_items WHERE order_id=? ORDER BY id",orderId)) {
                int quantity=Math.max(0,((Number)item.get("quantity")).intValue()-data.claimed(number(item,"id")));
                if(quantity>0)holdings.add(new Holding(item.get("id").toString(),null,(String)item.get("color_name_snapshot"),(String)item.get("size_label_snapshot"),quantity,null));
            }
        }
        for(var received:data.query("""
                SELECT e.id,e.order_item_id,e.source_exchange_id,e.quantity,e.received_at,c.name color,s.label size
                FROM exchange_requests e JOIN product_variants v ON v.id=e.replacement_variant_id
                JOIN colors c ON c.id=v.color_id JOIN sizes s ON s.id=v.size_id
                WHERE e.order_id=? AND e.status='COMPLETED' AND e.received_at IS NOT NULL ORDER BY e.id
                """,orderId)) {
            if(rowExchangeNumber(received)>=maxExchanges()) continue;
            if(date(received.get("received_at")).plusDays(windowDays()).isBefore(LocalDateTime.now(ZoneOffset.UTC)))continue;
            int quantity=Math.max(0,((Number)received.get("quantity")).intValue()-data.claimed(number(received,"order_item_id"),number(received,"id"),false));
            if(quantity>0)holdings.add(new Holding(received.get("order_item_id").toString(),received.get("id").toString(),(String)received.get("color"),(String)received.get("size"),quantity,date(received.get("received_at"))));
        }
        return holdings;
    }

    @Transactional(readOnly=true)
    public Options options(long itemId,long user) {
        return options(itemId,user,null);
    }
    @Transactional(readOnly=true)
    public Options options(long itemId,long user,Long sourceExchangeId) {
        var item=item(itemId); var order=order(number(item,"order_id"),false);
        requireOwner(order,user);
        var source=source(itemId,item,sourceExchangeId,false);
        int usedTurns=sourceExchangeId==null?0:exchangeDepth(sourceExchangeId);
        int claimed=sourceExchangeId==null?data.claimed(itemId):data.claimed(itemId,sourceExchangeId,false);
        int remaining=Math.max(0,source.quantity()-claimed);
        String problem=eligibility(order,false,LocalDateTime.now(ZoneOffset.UTC),source.receivedAt());
        if(problem!=null) return new Options(false,remaining,problem,List.of(),returnWarehouseName,returnWarehousePhone,returnWarehouseAddress);
        if(usedTurns>=maxExchanges()) return new Options(false,0,"Sản phẩm này đã đạt giới hạn tối đa "+maxExchanges()+" lần đổi.",List.of(),returnWarehouseName,returnWarehousePhone,returnWarehouseAddress);
        if(remaining==0) return new Options(false,0,"Số lượng của dòng hàng đã được yêu cầu đổi hết.",List.of(),returnWarehouseName,returnWarehousePhone,returnWarehouseAddress);
        long original=source.variantId(); long product=productId(original);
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
        return new Options(!variants.isEmpty(),remaining,variants.isEmpty()?"Chưa có size/màu khác còn hàng để đổi.":"Đổi size/màu cùng sản phẩm trong vòng "+windowDays()+" ngày kể từ lần nhận hàng này (lần đổi "+(usedTurns+1)+"/"+maxExchanges()+"), không thu chênh lệch giá. Shop giữ hàng "+reserveDays()+" ngày sau khi duyệt.",variants,returnWarehouseName,returnWarehousePhone,returnWarehouseAddress);
    }

    public View create(long user,Create request) { return write(()->createInside(user,request)); }
    private View createInside(long user,Create request) {
        var first=item(request.orderItemId());
        var order=order(number(first,"order_id"),true); requireOwner(order,user);
        var item=data.one("SELECT * FROM order_items WHERE id=? FOR UPDATE",request.orderItemId());
        var existing=data.one("SELECT * FROM exchange_requests WHERE user_id=? AND request_key=? FOR UPDATE",user,request.requestKey().toString());
        if(existing!=null) {
            List<String> storedImages=pricing.decodeStringList((String)existing.get("evidence_images_json"));
            List<String> incomingImages=normalizeKeyList(request.evidenceImages());
            if(number(existing,"order_item_id")!=request.orderItemId() || number(existing,"replacement_variant_id")!=request.replacementVariantId()
                    || !Objects.equals(nullableId(existing,"source_exchange_id"),request.sourceExchangeId())
                    || number(existing,"quantity")!=request.quantity() || !request.reason().trim().equals(existing.get("reason"))
                    || !Objects.equals(storedImages,incomingImages))
                throw error(409,"REQUEST_KEY_REUSED","Khóa yêu cầu đã dùng cho nội dung khác.");
            return view(number(existing,"id"));
        }
        List<String> evidence=TrackingCodeSupport.validateEvidenceImages(storage,request.evidenceImages(),true);
        var source=source(request.orderItemId(),item,request.sourceExchangeId(),true);
        String problem=eligibility(order,true,LocalDateTime.now(ZoneOffset.UTC),source.receivedAt());
        if(problem!=null) throw error(409,"EXCHANGE_NOT_ELIGIBLE",problem);
        if(request.sourceExchangeId()!=null && exchangeDepth(request.sourceExchangeId())>=maxExchanges())
            throw error(409,"EXCHANGE_LIMIT_REACHED","Sản phẩm này đã đạt giới hạn tối đa "+maxExchanges()+" lần đổi.");
        int claimed=request.sourceExchangeId()==null?data.claimedForUpdate(request.orderItemId()):data.claimed(request.orderItemId(),request.sourceExchangeId(),true);
        if(request.quantity()<1 || request.quantity()>999 || request.quantity()>source.quantity()-claimed)
            throw error(409,"EXCHANGE_QUANTITY","Số lượng đổi vượt số lượng còn được đổi của dòng hàng.");
        long original=source.variantId();
        if(original==request.replacementVariantId()) throw error(400,"SAME_VARIANT","Vui lòng chọn size hoặc màu khác.");
        var replacement=data.variant(request.replacementVariantId());
        if(replacement==null || number(replacement,"product_id")!=productId(original))
            throw error(400,"DIFFERENT_PRODUCT","Chỉ đổi size/màu của cùng sản phẩm đã mua.");
        pricing.requireAvailable(replacement,request.quantity());
        int availableStock=((Number)replacement.get("stock_quantity")).intValue()-data.reserved(request.replacementVariantId(),0L,true);
        if(availableStock<request.quantity())
            throw error(409,"INSUFFICIENT_STOCK","Size/màu thay thế không đủ tồn kho khả dụng (đang được giữ cho yêu cầu đổi hàng khác).");
        data.update("INSERT INTO exchange_requests(request_key,user_id,order_id,order_item_id,replacement_variant_id,quantity,reason,evidence_images_json,source_exchange_id,source_variant_id) VALUES(?,?,?,?,?,?,?,?,?,?)",
                request.requestKey().toString(),user,number(order,"id"),request.orderItemId(),request.replacementVariantId(),request.quantity(),request.reason().trim(),pricing.encode(evidence),request.sourceExchangeId(),original);
        long id=number(data.one("SELECT LAST_INSERT_ID() id"),"id");
        event(id,user,null,"REQUESTED",request.reason().trim()); return view(id);
    }

    public View cancel(long id,long user,long version) { return write(()->cancelInside(id,user,version)); }
    private View cancelInside(long id,long user,long version) {
        var row=locked(id); if(number(row,"user_id")!=user) throw missing();
        if("CANCELLED".equals(row.get("status"))) return view(id);
        version(row,version);
        if(!"REQUESTED".equals(row.get("status"))) throw error(409,"EXCHANGE_STATE","Chỉ hủy yêu cầu đang chờ duyệt.");
        data.update("UPDATE exchange_requests SET status='CANCELLED',version=version+1 WHERE id=?",id);
        event(id,user,null,"CANCELLED","Khách hàng hủy yêu cầu."); return view(id);
    }

    public View submitReturnShipment(long id,long user,Shipment request) { return write(()->submitReturnShipmentInside(id,user,request)); }
    private View submitReturnShipmentInside(long id,long user,Shipment request) {
        var row=locked(id); if(number(row,"user_id")!=user) throw missing();
        if(!"APPROVED".equals(row.get("status"))) throw error(409,"EXCHANGE_STATE","Chỉ cập nhật vận đơn gửi trả khi shop đã duyệt giữ size.");
        version(row,request.version());
        String currentDelivery=(String)row.get("return_delivery_status");
        if("DELIVERED_TO_SHOP".equals(currentDelivery))
            throw error(409,"RETURN_SHIPMENT_LOCKED","Cửa hàng đã nhận và kiểm tra kiện hàng đổi tại kho.");
        String carrier=request.carrier().trim(), tracking=TrackingCodeSupport.normalize(request.trackingCode());
        if(tracking==null) throw error(400,"TRACKING_REQUIRED","Vui lòng nhập mã vận đơn.");
        if(TrackingCodeSupport.usedElsewhereForReturn(data::one,tracking,number(row,"order_id")))
            throw error(409,"DUPLICATE_TRACKING_CODE","Mã vận đơn đã được gắn cho đơn hàng hoặc vận đơn khác.");
        data.update("UPDATE exchange_requests SET return_carrier=?,return_tracking_code=?,return_delivery_status='IN_TRANSIT',return_shipped_at=UTC_TIMESTAMP(6),return_delivered_at=NULL,reserve_expires_at=GREATEST(COALESCE(reserve_expires_at,UTC_TIMESTAMP(6)),DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 14 DAY)),version=version+1 WHERE id=?",
                carrier,tracking,id);
        event(id,user,null,"APPROVED","Khách đã gửi hàng đổi qua "+carrier+" · MVĐ: "+tracking+" (gia hạn giữ size 14 ngày).");
        return view(id);
    }

    public View confirmReturnReceived(long id,long actor,ConfirmReturn request) { return write(()->confirmReturnReceivedInside(id,actor,request)); }
    private View confirmReturnReceivedInside(long id,long actor,ConfirmReturn request) {
        var row=locked(id);
        if(!"APPROVED".equals(row.get("status")))
            throw error(409,"EXCHANGE_STATE","Chỉ xác nhận nhận hàng cũ khi yêu cầu đang ở trạng thái Chờ nhận hàng cũ.");
        version(row,request.version());
        if("DELIVERED_TO_SHOP".equals(row.get("return_delivery_status")))
            throw error(409,"RETURN_ALREADY_CONFIRMED","Đã xác nhận nhận và kiểm tra đôi giày cũ trước đó. Hãy tạo vận đơn gửi đôi mới.");
        if(!request.receivedReturned())
            throw error(400,"RETURN_NOT_RECEIVED","Cần tích xác nhận đã nhận và kiểm tra đôi giày cũ tại kho.");
        var order=order(number(row,"order_id"),false);
        String problem=requestEligibility(row,order);
        if(problem!=null) throw error(409,"EXCHANGE_NOT_ELIGIBLE",problem);
        long original=originalVariantId(row);
        data.one("SELECT id FROM product_variants WHERE id=? FOR UPDATE",original);
        int quantity=((Number)row.get("quantity")).intValue();
        if(request.restockReturned()) {
            stock(original,quantity,number(row,"order_id"),id,actor,"EXCHANGE_RETURN");
        }
        String rawNote=blankOrNull(request.note());
        String note=rawNote!=null?rawNote:"Đã nhận và kiểm tra đôi giày cũ tại kho ("+(request.restockReturned()?"đủ điều kiện nhập lại kho":"không nhập lại kho bán")+"). Chờ tạo vận đơn gửi đôi mới.";
        data.update("""
            UPDATE exchange_requests
            SET return_delivery_status='DELIVERED_TO_SHOP',
                return_delivered_at=UTC_TIMESTAMP(6),
                restock_returned=?,
                reserve_expires_at=GREATEST(COALESCE(reserve_expires_at,UTC_TIMESTAMP(6)),DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 30 DAY)),
                staff_note=?,
                processed_by=?,
                version=version+1
            WHERE id=?
            """,request.restockReturned(),note,actor,id);
        event(id,actor,null,"APPROVED",note);
        notifyExchange(row,id,"APPROVED",note);
        return view(id);
    }

    public View process(long id,long actor,Decision request) { return write(()->processInside(id,actor,request)); }

    public View confirmOutboundPickup(long id,long actor,OutboundManualAction request) {
        return write(()->confirmOutboundPickupInside(id,actor,request));
    }

    private View confirmOutboundPickupInside(long id,long actor,OutboundManualAction request) {
        var row=locked(id);
        if(!"SHIPPING".equals(row.get("status")))
            throw error(409,"EXCHANGE_STATE","Chỉ xác nhận shipper lấy hàng khi yêu cầu đang ở trạng thái Đang giao hàng đổi.");
        version(row,request.version());
        String deliveryStatus=(String)row.get("outbound_delivery_status");
        if(List.of("IN_TRANSIT","DELIVERED").contains(deliveryStatus))
            throw error(409,"OUTBOUND_ALREADY_PICKED_UP","Vận đơn chiều đi đã qua bước shipper lấy hàng.");
        String label=formatOutboundLabel(row);
        String defaultNote=label.isEmpty()
                ?"Cửa hàng xác nhận shipper đã lấy hàng đổi đi giao."
                :"Cửa hàng xác nhận shipper đã lấy hàng đổi đi giao ("+label+").";
        String note=blankOrNull(request.note())!=null?request.note().trim():defaultNote;
        data.update("UPDATE exchange_requests SET outbound_delivery_status='IN_TRANSIT',outbound_shipped_at=UTC_TIMESTAMP(6),staff_note=?,processed_by=?,version=version+1 WHERE id=?",
                note,actor,id);
        event(id,actor,null,"SHIPPING",note);
        notifyExchange(row,id,"SHIPPING",note);
        return view(id);
    }

    public View confirmOutboundDelivered(long id,long actor,OutboundManualAction request) {
        return write(()->confirmOutboundDeliveredInside(id,actor,request));
    }

    private View confirmOutboundDeliveredInside(long id,long actor,OutboundManualAction request) {
        var row=locked(id);
        if("COMPLETED".equals(row.get("status"))) return view(id);
        version(row,request.version());
        if(!"SHIPPING".equals(row.get("status")))
            throw error(409,"EXCHANGE_STATE","Chỉ xác nhận giao thành công khi hàng đổi đang được giao.");
        if("AWAITING_PICKUP".equals(row.get("outbound_delivery_status")))
            throw error(409,"INVALID_DELIVERY_STATE","Kiện hàng đổi chưa qua bước shipper lấy hàng. Hãy xác nhận shipper đã lấy hàng trước.");
        String label=formatOutboundLabel(row);
        String suffix=label.isEmpty()?"":" ("+label+")";
        String defaultNote="Cửa hàng xác nhận đã giao thành công hàng đổi"+suffix+". "+completionFollowUpNote(row);
        String note=blankOrNull(request.note())!=null?request.note().trim():defaultNote;
        data.update("UPDATE exchange_requests SET status='COMPLETED',outbound_delivery_status='DELIVERED',received_at=UTC_TIMESTAMP(6),staff_note=?,processed_by=?,version=version+1 WHERE id=?",
                note,actor,id);
        event(id,actor,null,"COMPLETED",note);
        notifyExchange(row,id,"COMPLETED",note);
        return view(id);
    }

    private int exchangeDepth(Long exchangeId) {
        int depth=0;
        Long cur=exchangeId;
        var seen=new HashSet<Long>();
        while(cur!=null && seen.add(cur) && depth<=20) {
            var row=data.one("SELECT source_exchange_id FROM exchange_requests WHERE id=?",cur);
            if(row==null) break;
            depth++;
            cur=nullableId(row,"source_exchange_id");
        }
        return depth;
    }

    private int rowExchangeNumber(Map<String,Object> row) {
        Long parent=nullableId(row,"source_exchange_id");
        return parent==null ? 1 : 1 + exchangeDepth(parent);
    }

    private String completionFollowUpNote(Map<String,Object> row) {
        int remainingTurns=Math.max(0,maxExchanges()-rowExchangeNumber(row));
        return remainingTurns>0
                ? "Còn "+remainingTurns+" lượt đổi tiếp trong "+windowDays()+" ngày kể từ hôm nay."
                : "Đã sử dụng hết tối đa "+maxExchanges()+" lần đổi cho sản phẩm này.";
    }

    private static String formatOutboundLabel(Map<String,Object> row) {
        String carrier=blankOrNull((String)row.get("outbound_carrier"));
        String tracking=blankOrNull((String)row.get("outbound_tracking_code"));
        if(carrier!=null && tracking!=null) return carrier+" · MVĐ: "+tracking;
        if(tracking!=null) return "MVĐ: "+tracking;
        if(carrier!=null) return carrier;
        return "";
    }

    public View confirmReceipt(long id,long user,Receipt request) { return write(()->{
        var row=locked(id);
        if(number(row,"user_id")!=user) throw missing();
        if("COMPLETED".equals(row.get("status"))) return view(id);
        version(row,request.version());
        if(!"SHIPPING".equals(row.get("status"))) throw error(409,"EXCHANGE_STATE","Chỉ xác nhận nhận hàng khi hàng đổi đang được giao.");
        data.update("UPDATE exchange_requests SET status='COMPLETED',outbound_delivery_status='DELIVERED',received_at=UTC_TIMESTAMP(6),version=version+1 WHERE id=?",id);
        String note="Khách xác nhận đã nhận hàng đổi. "+completionFollowUpNote(row);
        event(id,user,null,"COMPLETED",note);
        notifyExchange(row,id,"COMPLETED",note);
        return view(id);
    }); }

    private View processInside(long id,long actor,Decision request) {
        var row=locked(id); String before=(String)row.get("status");
        version(row,request.version());
        boolean valid="REQUESTED".equals(before) && List.of("APPROVED","REJECTED").contains(request.status())
                || "APPROVED".equals(before) && List.of("SHIPPING","REJECTED").contains(request.status())
                || "SHIPPING".equals(before) && "DELIVERY_FAILED".equals(request.status())
                || "DELIVERY_FAILED".equals(before) && "SHIPPING".equals(request.status());
        if(!valid) throw error(409,"EXCHANGE_STATE","Không thể chuyển yêu cầu theo bước này.");
        if("REJECTED".equals(request.status()) && "DELIVERED_TO_SHOP".equals(row.get("return_delivery_status")))
            throw error(409,"EXCHANGE_RETURN_ALREADY_ACCEPTED","Đã xác nhận nhận giày cũ đạt yêu cầu nên không thể từ chối. Vui lòng tạo vận đơn gửi đôi mới.");
        String note=resolveExchangeNote(request.status(),request.note());
        LocalDateTime reserveExpiresAt=null;
        if("APPROVED".equals(request.status()) || "APPROVED".equals(before) && "SHIPPING".equals(request.status())) {
            var order=order(number(row,"order_id"),false); String problem=requestEligibility(row,order);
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
        String outCarrier=blankOrNull(request.outboundCarrier()), outTracking=TrackingCodeSupport.normalize(request.outboundTrackingCode());
        if("SHIPPING".equals(request.status())) {
            if(outCarrier==null) throw error(400,"OUTBOUND_SHIPMENT_REQUIRED","Cần chọn đơn vị vận chuyển gửi hàng đổi.");
            String prevOutbound=TrackingCodeSupport.normalize((String)row.get("outbound_tracking_code"));
            if(outTracking==null || ("DELIVERY_FAILED".equals(before) && outTracking.equals(prevOutbound))) {
                outTracking=TrackingCodeSupport.generateUnique(outCarrier,c->TrackingCodeSupport.usedElsewhereForOutbound(data::one,c,null));
            } else if(TrackingCodeSupport.usedElsewhereForOutbound(data::one,outTracking,id)) {
                throw error(409,"DUPLICATE_TRACKING_CODE","Mã vận đơn chiều đi đã được dùng cho đơn hàng hoặc vận đơn khác.");
            }
            boolean alreadyReceived="DELIVERED_TO_SHOP".equals(row.get("return_delivery_status"));
            boolean restock="APPROVED".equals(before)
                    ? (alreadyReceived ? truth(row.get("restock_returned")) : request.restockReturned())
                    : truth(row.get("restock_returned"));
            if("APPROVED".equals(before)) {
                completeExchangeStock(row,id,actor,alreadyReceived||request.receivedReturned(),!alreadyReceived&&request.restockReturned());
            }
            if(blankOrNull(request.note())==null) {
                note="Đã tạo vận đơn chiều đi ("+outCarrier+" · MVĐ: "+outTracking+") gửi đôi mới cho khách.";
            }
            data.update("""
                UPDATE exchange_requests
                SET status='SHIPPING',staff_note=?,processed_by=?,restock_returned=?,reserve_expires_at=NULL,
                    return_delivery_status='DELIVERED_TO_SHOP',
                    return_delivered_at=COALESCE(return_delivered_at,UTC_TIMESTAMP(6)),
                    outbound_carrier=?,outbound_tracking_code=?,outbound_delivery_status='AWAITING_PICKUP',
                    outbound_shipped_at=UTC_TIMESTAMP(6),version=version+1
                WHERE id=?
                """,note,actor,restock,outCarrier,outTracking,id);
        } else if("DELIVERY_FAILED".equals(request.status())) {
            data.update("UPDATE exchange_requests SET status='DELIVERY_FAILED',outbound_delivery_status='RETURNED_TO_SHOP',staff_note=?,processed_by=?,restock_returned=?,reserve_expires_at=?,version=version+1 WHERE id=?",
                    note,actor,truth(row.get("restock_returned")),reserveExpiresAt,id);
        } else {
            data.update("UPDATE exchange_requests SET status=?,staff_note=?,processed_by=?,restock_returned=?,reserve_expires_at=?,version=version+1 WHERE id=?",
                    request.status(),note,actor,truth(row.get("restock_returned")),reserveExpiresAt,id);
        }
        event(id,actor,null,request.status(),note);
        notifyExchange(row,id,request.status(),note);
        return view(id);
    }

    /** Webhook handler for outbound replacement parcel delivery updates (`exchange_requests.outbound_tracking_code`). */
    ShippingWebhookDtos.Result processOutboundWebhook(long orderId, String cleanTracking, ShippingWebhookDtos.Signal signal) {
        return write(() -> {
            var order = order(orderId, true);
            String orderCode = String.valueOf(order.get("order_code"));
            var row = data.one(
                    "SELECT * FROM exchange_requests WHERE order_id=? AND outbound_tracking_code IS NOT NULL AND UPPER(TRIM(outbound_tracking_code))=? FOR UPDATE",
                    orderId, cleanTracking);
            if (row == null) {
                throw error(409, "STALE_TRACKING_CODE", "Mã vận đơn gửi hàng đổi đã thay đổi. Vui lòng kiểm tra lại.");
            }
            long id = number(row, "id");
            String assignedCarrier = blankOrNull((String) row.get("outbound_carrier"));
            String carrierInput = blankOrNull(signal.carrier());
            if (carrierInput != null && assignedCarrier != null && !carrierInput.equalsIgnoreCase(assignedCarrier)) {
                throw error(409, "CARRIER_MISMATCH", "Đơn vị vận chuyển không khớp vận đơn đổi đã tạo (" + assignedCarrier + ").");
            }
            if (signal.codCollectedAmount() != null && signal.codCollectedAmount().signum() > 0) {
                throw error(400, "UNEXPECTED_COD_AMOUNT", "Đơn giao hàng đổi không thu tiền COD.");
            }
            String effectiveCarrier = assignedCarrier != null ? assignedCarrier : (carrierInput != null ? carrierInput : "Shipper");
            String actorLabel = "ĐVVC (" + effectiveCarrier + ")";
            String eventName = signal.event().trim().toUpperCase(Locale.ROOT);
            String status = (String) row.get("status");
            String deliveryStatus = (String) row.get("outbound_delivery_status");
            String suffix = blankOrNull(signal.note()) != null ? " (" + signal.note().trim() + ")" : "";

            return switch (eventName) {
                case "PICKED_UP" -> {
                    if ("SHIPPING".equals(status) && List.of("IN_TRANSIT", "DELIVERED").contains(deliveryStatus)) {
                        yield new ShippingWebhookDtos.Result(true, true, "PICKED_UP", orderCode, cleanTracking,
                                "SHIPPING", null, "Kiện hàng đổi đã đang trên đường giao đến khách.");
                    }
                    if (!"SHIPPING".equals(status)) {
                        throw error(409, "INVALID_EXCHANGE_STATE", "Chỉ xác nhận lấy hàng đổi khi yêu cầu đang ở trạng thái Đang giao hàng đổi.");
                    }
                    String note = "Shipper đã lấy hàng đổi đi giao · MVĐ: " + cleanTracking + suffix;
                    data.update("UPDATE exchange_requests SET outbound_delivery_status='IN_TRANSIT',outbound_shipped_at=UTC_TIMESTAMP(6),version=version+1 WHERE id=?", id);
                    event(id, null, actorLabel, "SHIPPING", note);
                    notifyExchange(row, id, "SHIPPING", note);
                    yield new ShippingWebhookDtos.Result(true, false, "PICKED_UP", orderCode, cleanTracking,
                            "SHIPPING", null, "Shipper đã lấy hàng đổi đi giao cho khách.");
                }
                case "DELIVERED" -> {
                    if ("COMPLETED".equals(status)) {
                        yield new ShippingWebhookDtos.Result(true, true, "DELIVERED", orderCode, cleanTracking,
                                "COMPLETED", null, "Đơn hàng đổi đã giao thành công trước đó.");
                    }
                    if (!"SHIPPING".equals(status)) {
                        throw error(409, "INVALID_EXCHANGE_STATE", "Chỉ chốt giao thành công khi hàng đổi đang ở trạng thái Đang giao.");
                    }
                    if (!"IN_TRANSIT".equals(deliveryStatus)) {
                        throw error(409, "INVALID_DELIVERY_STATE", "Kiện hàng đổi chưa qua bước shipper lấy hàng (PICKED_UP). Hãy gửi sự kiện PICKED_UP trước.");
                    }
                    String note = "Shipper đã giao thành công hàng đổi · MVĐ: " + cleanTracking + suffix + ". " + completionFollowUpNote(row);
                    data.update("UPDATE exchange_requests SET status='COMPLETED',outbound_delivery_status='DELIVERED',received_at=UTC_TIMESTAMP(6),staff_note=?,version=version+1 WHERE id=?", note, id);
                    event(id, null, actorLabel, "COMPLETED", note);
                    notifyExchange(row, id, "COMPLETED", note);
                    yield new ShippingWebhookDtos.Result(true, false, "DELIVERED", orderCode, cleanTracking,
                            "COMPLETED", null, "Đã xác nhận shipper giao thành công hàng đổi và hoàn tất đổi hàng.");
                }
                case "RETURNED_TO_SHOP" -> {
                    if ("DELIVERY_FAILED".equals(status)) {
                        yield new ShippingWebhookDtos.Result(true, true, "RETURNED_TO_SHOP", orderCode, cleanTracking,
                                "DELIVERY_FAILED", null, "Yêu cầu đổi đã ghi nhận giao thất bại trước đó.");
                    }
                    if (!"SHIPPING".equals(status)) {
                        throw error(409, "INVALID_EXCHANGE_STATE", "Chỉ ghi nhận giao hàng đổi thất bại khi đang giao.");
                    }
                    if (!"IN_TRANSIT".equals(deliveryStatus)) {
                        throw error(409, "INVALID_DELIVERY_STATE", "Kiện hàng đổi chưa qua bước shipper lấy hàng (PICKED_UP).");
                    }
                    String reason = blankOrNull(signal.note());
                    if (reason == null) {
                        throw error(400, "REASON_REQUIRED", "Cần truyền lý do giao thất bại (note) khi hoàn hàng đổi về kho.");
                    }
                    String note = "Giao hàng đổi thất bại (" + cleanTracking + "): " + reason;
                    data.update("UPDATE exchange_requests SET status='DELIVERY_FAILED',outbound_delivery_status='RETURNED_TO_SHOP',staff_note=?,version=version+1 WHERE id=?", note, id);
                    event(id, null, actorLabel, "DELIVERY_FAILED", note);
                    notifyExchange(row, id, "DELIVERY_FAILED", note);
                    yield new ShippingWebhookDtos.Result(true, false, "RETURNED_TO_SHOP", orderCode, cleanTracking,
                            "DELIVERY_FAILED", null, "Đã ghi nhận giao hàng đổi không thành công. Cửa hàng có thể tạo vận đơn giao lại.");
                }
                default -> throw error(400, "UNSUPPORTED_EVENT", "Sự kiện không hợp lệ. Chỉ hỗ trợ: PICKED_UP, DELIVERED, RETURNED_TO_SHOP.");
            };
        });
    }

    private static String blankOrNull(String v) { return v==null||v.isBlank()?null:v.trim(); }
    private static List<String> normalizeKeyList(List<String> raw) {
        if (raw == null || raw.isEmpty()) return List.of();
        return raw.stream().filter(Objects::nonNull).map(s -> s.trim().toLowerCase(Locale.ROOT)).filter(s -> !s.isBlank()).distinct().toList();
    }

    private long originalVariantId(Map<String,Object> row) {
        return row.get("source_variant_id")==null?number(item(number(row,"order_item_id")),"variant_id"):number(row,"source_variant_id");
    }

    private void completeExchangeStock(Map<String,Object> row,long id,long actor,boolean receivedReturned,boolean restockReturned) {
        if(!receivedReturned) throw error(400,"RETURN_NOT_RECEIVED","Cần xác nhận đã nhận và kiểm tra hàng trả trước khi hoàn tất.");
        long original=originalVariantId(row);
        long replacement=number(row,"replacement_variant_id");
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
        if(List.of("REJECTED","DELIVERY_FAILED").contains(status) && note.isBlank()) throw error(400,"NOTE_REQUIRED","Cần nhập lý do từ chối hoặc giao hàng không thành công.");
        if(!note.isBlank()) return note;
        return "APPROVED".equals(status)
                ? "Đã duyệt yêu cầu đổi hàng; giữ size thay thế trong "+reserveDays()+" ngày chờ nhận hàng gửi về."
                : "Đã nhận, kiểm tra hàng cũ và gửi hàng thay thế; chờ khách xác nhận đã nhận.";
    }

    @Scheduled(fixedDelayString="${soleva.after-sales.reserve-expiry-delay-ms:60000}")
    public void expireApprovedExchanges() {
        var due=data.query("SELECT id FROM exchange_requests WHERE status='APPROVED' AND (return_delivery_status IS NULL OR return_delivery_status<>'DELIVERED_TO_SHOP') AND reserve_expires_at IS NOT NULL AND reserve_expires_at<UTC_TIMESTAMP(6) LIMIT 100");
        for(var entry:due) {
            long id=((Number)entry.get("id")).longValue();
            write(()->{
                var row=locked(id);
                if(!"APPROVED".equals(row.get("status")) || "DELIVERED_TO_SHOP".equals(row.get("return_delivery_status"))
                        || row.get("reserve_expires_at")==null || !date(row.get("reserve_expires_at")).isBefore(LocalDateTime.now(ZoneOffset.UTC))) return null;
                long actor=row.get("processed_by")==null?number(row,"user_id"):number(row,"processed_by");
                String note="Tự động hủy do quá hạn "+reserveDays()+" ngày chưa nhận được hàng đổi gửi về.";
                data.update("UPDATE exchange_requests SET status='CANCELLED',staff_note=?,reserve_expires_at=NULL,version=version+1 WHERE id=?",note,id);
                event(id,actor,null,"CANCELLED",note);
                notifyExchange(row,id,"CANCELLED",note);
                return null;
            });
        }
    }

    @Scheduled(fixedDelayString="${soleva.after-sales.exchange-auto-confirm-delay-ms:60000}")
    public void autoConfirmDeliveredExchanges() {
        var due=data.query("""
                SELECT id FROM exchange_requests
                WHERE status='SHIPPING' AND received_at IS NULL
                  AND outbound_shipped_at<=DATE_SUB(UTC_TIMESTAMP(6),INTERVAL 14 DAY)
                ORDER BY outbound_shipped_at,id LIMIT 100
                """);
        for(var entry:due) {
            long id=number(entry,"id");
            try {
                write(()->{
                    var row=locked(id);
                    if(!"SHIPPING".equals(row.get("status")) || row.get("received_at")!=null || row.get("outbound_shipped_at")==null) return null;
                    LocalDateTime deadline=date(row.get("outbound_shipped_at")).plusDays(AUTO_RECEIPT_DAYS);
                    // Recheck after locking: a customer receipt or delivery retry may have won the race.
                    if(deadline.isAfter(LocalDateTime.now(ZoneOffset.UTC))) return null;
                    String note="Hệ thống tự xác nhận khách đã nhận hàng đổi sau 14 ngày kể từ lần gửi hàng thay thế gần nhất. "
                            +completionFollowUpNote(row);
                    data.update("UPDATE exchange_requests SET status='COMPLETED',outbound_delivery_status='DELIVERED',received_at=?,staff_note=?,version=version+1 WHERE id=?",deadline,note,id);
                    event(id,null,null,"COMPLETED",note);
                    notifyExchange(row,id,"COMPLETED",note);
                    return null;
                });
            } catch(RuntimeException exception) {
                log.warn("Could not automatically confirm exchange {}; it will be retried next run",id,exception);
            }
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
        return eligibility(order,lock,submittedAt,null);
    }
    private String eligibility(Map<String,Object> order,boolean lock,LocalDateTime submittedAt,LocalDateTime receivedAt) {
        if(!"COMPLETED".equals(order.get("status"))) return "Chỉ yêu cầu đổi hàng sau khi đơn đã hoàn thành.";
        LocalDateTime baseline=receivedAt;
        if(baseline==null) {
            var completion=data.one("SELECT MAX(occurred_at) completed_at FROM order_status_history WHERE order_id=? AND to_status='COMPLETED'",order.get("id"));
            baseline=completion!=null&&completion.get("completed_at")!=null?date(completion.get("completed_at")):date(order.get("updated_at"));
        }
        if(baseline!=null && baseline.plusDays(windowDays()).isBefore(submittedAt==null?LocalDateTime.now(ZoneOffset.UTC):submittedAt))
            return "Đã quá thời hạn đổi hàng "+windowDays()+" ngày kể từ lần nhận hàng này.";
        var payment=data.one("SELECT status FROM payments WHERE order_id=?"+(lock?" FOR UPDATE":""),number(order,"id"));
        return payment==null || !List.of("PAID","PARTIALLY_REFUNDED","REFUND_PENDING").contains(payment.get("status"))?"Đơn cần được xác nhận đã thanh toán và chưa hoàn tiền toàn bộ.":null;
    }
    private record Source(long variantId,int quantity,LocalDateTime receivedAt) {}
    private Source source(long itemId,Map<String,Object> item,Long exchangeId,boolean lock) {
        if(exchangeId==null) return new Source(number(item,"variant_id"),((Number)item.get("quantity")).intValue(),null);
        var previous=data.one("SELECT * FROM exchange_requests WHERE id=?"+(lock?" FOR UPDATE":""),exchangeId);
        if(previous==null || number(previous,"order_item_id")!=itemId) throw missing();
        if(!"COMPLETED".equals(previous.get("status")) || previous.get("received_at")==null)
            throw error(409,"EXCHANGE_NOT_RECEIVED","Cần xác nhận đã nhận hàng đổi trước khi đổi tiếp.");
        return new Source(number(previous,"replacement_variant_id"),((Number)previous.get("quantity")).intValue(),date(previous.get("received_at")));
    }
    private String requestEligibility(Map<String,Object> row,Map<String,Object> order) {
        Long previous=nullableId(row,"source_exchange_id");
        LocalDateTime received=previous==null?null:source(number(row,"order_item_id"),item(number(row,"order_item_id")),previous,true).receivedAt();
        return eligibility(order,true,date(row.get("created_at")),received);
    }
    private Long nullableId(Map<String,Object> row,String field) {return row.get(field)==null?null:((Number)row.get(field)).longValue();}
    private void version(Map<String,Object> row,long expected) { if(number(row,"version")!=expected) throw error(409,"STALE_EXCHANGE","Yêu cầu đã thay đổi. Vui lòng tải lại."); }
    private void stock(long variant,int delta,long order,long exchange,long actor,String reason) {
        if(data.update("UPDATE product_variants SET stock_quantity=stock_quantity+?,version=version+1 WHERE id=? AND stock_quantity+?>=0",delta,variant,delta)!=1)
            throw error(409,"INSUFFICIENT_STOCK","Không đủ tồn kho để hoàn tất đổi hàng.");
        data.update("INSERT INTO inventory_movements(variant_id,order_id,delta_quantity,reason,operation_key,actor_id) VALUES(?,?,?,?,?,?)",
                variant,order,delta,reason,"exchange-"+exchange+"-"+reason,actor);
    }
    private void event(long id,Long actor,String actorNameOverride,String status,String note) {
        data.update("INSERT INTO exchange_events(exchange_id,actor_id,actor_name_override,status,note) VALUES(?,?,?,?,?)",id,actor,actorNameOverride,status,note);
        data.update("INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary) VALUES(?,?,?,?,?)",actor,"EXCHANGE_"+status,"EXCHANGE",Long.toString(id),pricing.encode(Map.of("note",note)));
    }
    private View view(long id) {
        var r=data.view(id); if(r==null) throw missing();
        var historyRows=data.query("SELECT e.status,e.note,e.occurred_at,e.actor_id,e.actor_name_override,COALESCE(e.actor_name_override,u.full_name,'Hệ thống') actor_name FROM exchange_events e LEFT JOIN users u ON u.id=e.actor_id WHERE e.exchange_id=? ORDER BY e.id",id);
        boolean receiptAutomatic=historyRows.stream().anyMatch(e->"COMPLETED".equals(e.get("status"))&&e.get("actor_id")==null&&e.get("actor_name_override")==null);
        var history=historyRows
                .stream().map(e->new Event((String)e.get("status"),(String)e.get("note"),(String)e.get("actor_name"),date(e.get("occurred_at")))).toList();
        return new View(r.get("id").toString(),r.get("order_id").toString(),r.get("order_item_id").toString(),r.get("user_id").toString(),
                (String)r.get("order_code"),(String)r.get("customer_name"),(String)r.get("customer_email"),(String)r.get("product_name"),
                (String)r.get("original_color"),(String)r.get("original_size"),(String)r.get("replacement_color"),(String)r.get("replacement_size"),
                ((Number)r.get("quantity")).intValue(),(String)r.get("reason"),(String)r.get("status"),(String)r.get("staff_note"),truth(r.get("restock_returned")),
                number(r,"version"),date(r.get("created_at")),date(r.get("updated_at")),date(r.get("reserve_expires_at")),history,
                (String)r.get("return_carrier"),(String)r.get("return_tracking_code"),date(r.get("return_shipped_at")),
                (String)r.get("outbound_carrier"),(String)r.get("outbound_tracking_code"),
                r.get("source_exchange_id")==null?null:r.get("source_exchange_id").toString(),date(r.get("outbound_shipped_at")),date(r.get("received_at")),
                "COMPLETED".equals(r.get("status"))&&r.get("received_at")!=null&&rowExchangeNumber(r)<maxExchanges()&&date(r.get("received_at")).plusDays(windowDays()).isAfter(LocalDateTime.now(ZoneOffset.UTC))
                    ? Math.max(0,((Number)r.get("quantity")).intValue()-data.claimed(number(r,"order_item_id"),id,false)):0,receiptAutomatic,
                pricing.decodeStringList((String)r.get("evidence_images_json")),(String)r.get("return_delivery_status"),date(r.get("return_delivered_at")),(String)r.get("outbound_delivery_status"));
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
