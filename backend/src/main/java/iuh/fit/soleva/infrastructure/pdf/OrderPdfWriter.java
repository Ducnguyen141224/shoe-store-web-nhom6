package iuh.fit.soleva.infrastructure.pdf;
import iuh.fit.soleva.core.entity.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import java.io.*;
import java.math.BigDecimal;
import java.text.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Phiếu tiếng Việt dùng font Unicode kèm PDFBox, phân trang theo chiều cao nội dung. */
public final class OrderPdfWriter implements AutoCloseable {
    private final PDDocument document = new PDDocument();
    private final PDType0Font font;
    private PDPageContentStream stream;
    private float y;
    private int page;
    private final String code;
    private OrderPdfWriter(String code) throws IOException {
        this.code=code;
        try(var resource=PDDocument.class.getResourceAsStream("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")) {
            if(resource==null) throw new IOException("Không tải được font Unicode cho phiếu đơn hàng.");
            font=PDType0Font.load(document,resource);
        }
        newPage();
    }
    private void newPage() throws IOException {
        if(stream!=null) stream.close();
        var sheet=new PDPage(PDRectangle.A4); document.addPage(sheet);
        stream=new PDPageContentStream(document,sheet); y=790; page++;
        write("SOLEVA | PHIẾU ĐƠN HÀNG",17); y-=5;
        write(code+" | Trang "+page,10); y-=15;
    }
    private void write(String text,float size) throws IOException {
        stream.beginText(); stream.setFont(font,size); stream.newLineAtOffset(50,y); stream.showText(text); stream.endText(); y-=size+6;
    }
    private void line(String value,float size) throws IOException {
        String text=Normalizer.normalize(Objects.toString(value,""),Normalizer.Form.NFC).replaceAll("[\\p{Cntrl}&&[^\\n\\t]]","").replace('\t',' ');
        for(String paragraph:text.split("\\n",-1)) {
            StringBuilder buffer=new StringBuilder();
            for(int cp:paragraph.codePoints().toArray()) {
                String glyph=new String(Character.toChars(cp));
                try { font.getStringWidth(glyph); } catch(IllegalArgumentException ex) { glyph="?"; }
                if(font.getStringWidth(buffer+glyph)*size/1000>495) {
                    if(y<75) newPage(); write(buffer.toString(),size); buffer.setLength(0);
                }
                buffer.append(glyph);
            }
            if(y<75) newPage(); write(buffer.toString(),size);
        }
    }
    private void rule() throws IOException {
        if(y<85) newPage();
        stream.moveTo(50,y); stream.lineTo(545,y); stream.setLineWidth(.4f); stream.stroke(); y-=16;
    }
    private static String money(BigDecimal value) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(value==null?BigDecimal.ZERO:value)+" VND";
    }
    public static byte[] render(Order order,java.util.List<OrderItem> items,Payment payment) throws IOException {
        try(var pdf=new OrderPdfWriter(order.getOrderCode())) {
            if(order.getOrderedAt()!=null) pdf.line("Ngày đặt: "+order.getOrderedAt().atZone(ZoneOffset.UTC).withZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh")).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),10);
            pdf.line("Người nhận: "+Objects.toString(order.getRecipientName(),""),11);
            pdf.line("Điện thoại: "+Objects.toString(order.getRecipientPhone(),""),10);
            pdf.line("Email: "+Objects.toString(order.getRecipientEmail(),""),10);
            pdf.line("Địa chỉ: "+Objects.toString(order.getShippingAddress(),""),10);
            pdf.line("Trạng thái đơn: "+order.getStatus()+" | Thanh toán: "+order.getPaymentMethod(),10);
            if(payment!=null) pdf.line("Trạng thái thanh toán: "+payment.getStatus(),10);
            if(order.getCustomerNote()!=null) pdf.line("Ghi chú: "+order.getCustomerNote(),10);
            pdf.rule();
            int index=0;
            for(var item:items) {
                pdf.line(++index+". "+item.getProductNameSnapshot(),11);
                pdf.line("SKU: "+item.getSkuSnapshot()+" | "+item.getColorNameSnapshot()+" | Size "+item.getSizeLabelSnapshot(),10);
                pdf.line("Số lượng: "+item.getQuantity()+" | Đơn giá: "+money(item.getUnitPrice())+" | Thành tiền: "+money(item.getLineTotal()),10);
                pdf.rule();
            }
            pdf.line("Tiền hàng: "+money(order.getSubtotal()),11);
            pdf.line("Giảm giá: "+money(order.getDiscountAmount()),11);
            pdf.line("Phí vận chuyển: "+money(order.getShippingFee()),11);
            pdf.line("TỔNG CỘNG: "+money(order.getTotalAmount()),14);
            pdf.line("Cảm ơn quý khách đã mua sắm tại SOLEVA.",10);
            pdf.stream.close(); pdf.stream=null;
            var output=new ByteArrayOutputStream(); pdf.document.save(output); return output.toByteArray();
        }
    }
    @Override public void close() throws IOException { try { if(stream!=null) stream.close(); } finally { document.close(); } }
}
