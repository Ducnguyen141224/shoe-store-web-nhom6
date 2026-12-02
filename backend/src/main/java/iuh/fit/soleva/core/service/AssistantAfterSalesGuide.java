package iuh.fit.soleva.core.service;

import java.util.regex.Pattern;

/**
 * Authoritative SOLEVA return, exchange, refund, and cancellation guidance injected into
 * the Sole sales assistant when customers ask about after-sales procedures.
 */
public final class AssistantAfterSalesGuide {

    static final String SECTION_HEADER =
            "Hướng dẫn chính thức về quy trình đổi hàng, trả hàng, hoàn tiền và hủy đơn của SOLEVA (luôn dùng trực tiếp các thông tin dưới đây để hướng dẫn khách; không nói chưa có dữ liệu chính sách):";

    private static final Pattern AFTER_SALES_TOPIC = Pattern.compile(
            "(?s).*\\b(?:"
                    + "doi tra|tra hang|tra san pham|tra lai hang|tra lai giay|tra lai san pham|tra giay"
                    + "|hoan tien|hoan tra|tien hoan|lay lai tien|nhan tien hoan|tai khoan nhan hoan|stk nhan hoan|chuyen hoan|hoan phi ship|hoan lai tien"
                    + "|doi hang|doi san pham|doi lai hang|doi lai giay|doi lai size|doi lai mau|hang doi|hang tra"
                    + "|huy don|rut yeu cau|gui hang tra|gui tra hang|gui hang doi|gui doi hang|gui tra ve|gui ve kho"
                    + "|kho hau mai|kho nhan hang|dia chi kho|ma van don|van don gui tra|van don tra hang|van don doi hang|xac nhan nhan hang doi|gia han giu size|giu size"
                    + "|quy trinh doi|quy trinh tra|quy trinh hoan|chinh sach doi|chinh sach tra|chinh sach hoan|thu tuc doi|thu tuc tra|thu tuc hoan"
                    + "|cach doi size|cach doi mau|cach tra hang|cach hoan tien|cach huy don"
                    + "|phi ship.{0,30}(?:hoan|tra)|hoan.{0,20}phi ship"
                    + "|doi size.{0,40}(?:khong|the nao|ra sao|lam sao|o dau|bao lau|phi|duoc khong|da mua|da nhan|don hang)"
                    + "|doi mau.{0,40}(?:khong|the nao|ra sao|lam sao|o dau|bao lau|phi|duoc khong|da mua|da nhan|don hang)"
                    + "|(?:da mua|da nhan|mua ve|don hang|bi chat|bi rong|khong vua|khong ung|nham size|nham co).{0,50}(?:doi size|doi mau|doi co|doi hang|doi tra|doi lai|tra hang|tra lai|hoan tien|hoan tra)"
                    + "|(?:nham size|nham co|bi chat|bi rong|khong vua|khong ung).{0,35}(?:thi doi|co doi|duoc doi|muon doi|doi the nao|doi nhu the nao|doi lam sao|doi duoc khong)"
                    + ")\\b.*"
    );

    private static final Pattern GENERAL_STORE_POLICY = Pattern.compile(
            "(?s).*\\b(?:chinh sach|bao hanh|van chuyen|phi ship|lien he|hotline)\\b.*"
    );

    private AssistantAfterSalesGuide() {
    }

    public static boolean isAfterSalesTopic(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        String normalized = clean(message);
        return AFTER_SALES_TOPIC.matcher(normalized).matches();
    }

    public static boolean shouldInjectGuide(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        String normalized = clean(message);
        return AFTER_SALES_TOPIC.matcher(normalized).matches()
                || GENERAL_STORE_POLICY.matcher(normalized).matches();
    }

    public static String prompt(
            long windowDays,
            long reserveDays,
            String warehouseName,
            String warehousePhone,
            String warehouseAddress) {
        return prompt(windowDays, reserveDays, 2, 15, warehouseName, warehousePhone, warehouseAddress);
    }

    public static String prompt(
            long windowDays,
            long reserveDays,
            int maxExchangesPerItem,
            long vietqrExpireMinutes,
            String warehouseName,
            String warehousePhone,
            String warehouseAddress) {
        long days = windowDays > 0 ? windowDays : 14;
        long reserve = reserveDays > 0 ? reserveDays : 7;
        int maxExchanges = maxExchangesPerItem > 0 ? maxExchangesPerItem : 2;
        long qrMinutes = vietqrExpireMinutes > 0 ? vietqrExpireMinutes : 15;
        String name = fallback(warehouseName, "Kho Hậu Mãi SOLEVA");
        String phone = fallback(warehousePhone, "0983823558");
        String address = fallback(warehouseAddress, "Số 12 Nguyễn Văn Bảo, Phường 4, Quận Gò Vấp, TP. Hồ Chí Minh");

        return SECTION_HEADER + "\n"
                + "Cách trả lời:\n"
                + "- Trả lời thẳng đúng trọng tâm khách hỏi bằng văn bản thuần tiếng Việt, có đánh số bước hoặc gạch đầu dòng (-), tuyệt đối không dùng ký tự sao hay Markdown in đậm.\n"
                + "- Nếu khách hỏi chung về quy trình đổi trả hàng hoàn tiền, trình bày đầy đủ và gọn gàng theo từng mục: Điều kiện chung, Cách gửi yêu cầu Trả hàng hoàn tiền, Cách gửi yêu cầu Đổi size/màu, Địa chỉ kho gửi hàng và Kênh hỗ trợ trực tiếp. Nếu khách chỉ hỏi một phần cụ thể (ví dụ chỉ đổi size, chỉ trả hàng hoàn tiền, chỉ hủy đơn, chỉ phí ship hay địa chỉ kho), trả lời thẳng đúng phần đó.\n"
                + "- Trung thực về phạm vi của Sole: Sole có thể tra cứu trạng thái đơn hàng của tài khoản đang đăng nhập khi khách nhắn mã đơn (VD: SLV...) hoặc hỏi xem đơn gần nhất, nhưng không tự tạo, hủy hay duyệt yêu cầu đổi trả/hoàn tiền trong khung chat này. Không yêu cầu khách gửi số tài khoản ngân hàng, mật khẩu hay OTP trong khung chat; hướng dẫn khách thao tác trực tiếp tại Tài khoản -> Đơn hàng (/tai-khoan/don-hang).\n\n"
                + "1. Nơi thao tác trên website SOLEVA:\n"
                + "- Khách đăng nhập, vào mục Tài khoản -> Đơn hàng (đường dẫn /tai-khoan/don-hang) và mở chi tiết đơn hàng cần xử lý.\n"
                + "- Khách cũng có thể lưu sẵn tài khoản ngân hàng nhận hoàn mặc định trong mục Tài khoản (Hồ sơ).\n\n"
                + "2. Quy trình TRẢ HÀNG VÀ HOÀN TIỀN:\n"
                + "- Điều kiện: Đơn hàng đã ở trạng thái Hoàn thành và đã xác nhận thanh toán (cả COD đã thu tiền và chuyển khoản VietQR), trong vòng " + days + " ngày kể từ lúc đơn hoàn thành. Sản phẩm đã từng đổi và đã xác nhận nhận hàng đổi cũng được trả hàng hoàn tiền trong " + days + " ngày kể từ mốc nhận hàng đổi đó. Không gửi trùng số lượng đang có yêu cầu đổi chưa hoàn tất hoặc yêu cầu trả đang chờ xử lý.\n"
                + "- Mức tiền hoàn: Hoàn theo giá thực trả của sản phẩm sau khi trừ phần giảm giá/mã khuyến mãi (nếu có); không hoàn phí vận chuyển. Hệ thống tự hiển thị số tiền dự kiến hoàn khi khách chọn sản phẩm và số lượng.\n"
                + "- Bước 1: Mở chi tiết đơn hàng, kéo tới mục Hủy đơn / Trả hàng và hoàn tiền, bấm Trả sản phẩm / Hoàn tiền.\n"
                + "- Bước 2: Chọn sản phẩm đang giữ (từ đơn gốc hoặc từ lần đổi đã nhận), nhập số lượng trả, ghi rõ lý do, tình trạng sản phẩm và tải lên bắt buộc 1 đến 5 ảnh minh chứng thực tế.\n"
                + "- Bước 3: Nhập tài khoản ngân hàng nhận hoàn tiền (bắt buộc): chọn hoặc nhập Tên ngân hàng, nhập Số tài khoản (4 đến 40 ký tự chữ hoặc số, không dấu cách) và Tên chủ tài khoản đúng theo ngân hàng, rồi bấm Gửi yêu cầu. Khi yêu cầu còn Chờ duyệt, khách vẫn có thể bấm Rút yêu cầu.\n"
                + "- Bước 4: Sau khi cửa hàng duyệt yêu cầu trả hàng, khách đóng gói nguyên hộp giày, ghi chú mã đơn hàng trên kiện và gửi về kho hậu mãi. Sau đó quay lại mục yêu cầu trả hàng trên đơn để nhập Đơn vị vận chuyển (GHN, GHTK, Viettel Post, J&T Express hoặc đơn vị khác) và Mã vận đơn gửi trả, bấm Xác nhận đã gửi hàng.\n"
                + "- Bước 5: Kho nhận và kiểm tra hàng trả xong sẽ hoàn tất yêu cầu và lập khoản chờ hoàn tiền. Trong lúc khoản hoàn đang Chờ hoàn, khách vẫn có thể vào mục Thanh toán và hoàn tiền trong chi tiết đơn để xem hoặc bấm Thay đổi tài khoản nhận hoàn. Khi cửa hàng chuyển tiền xong và xác nhận mã chứng từ hoàn tiền, đơn cập nhật Đã hoàn tiền (hoặc Đã hoàn tiền một phần) và gửi email thông báo kèm mã chứng từ.\n\n"
                + "3. Quy trình ĐỔI HÀNG (Đổi size hoặc đổi màu cùng sản phẩm):\n"
                + "- Điều kiện: Đơn hàng đã Hoàn thành và đã thanh toán (chưa hoàn tiền toàn bộ), trong vòng " + days + " ngày kể từ lúc hoàn thành đơn (hoặc " + days + " ngày từ mốc nhận hàng đổi trước đó). Chỉ áp dụng đổi size hoặc đổi màu của CÙNG sản phẩm đã mua còn tồn kho khả dụng, không thu chênh lệch giá. Hỗ trợ chọn đổi 1 hoặc nhiều sản phẩm cùng lúc, và mỗi sản phẩm được hỗ trợ đổi tối đa " + maxExchanges + " lần: sau khi nhận hàng đổi lần 1 khách còn 1 lượt đổi tiếp trong " + days + " ngày; sau khi hoàn tất lần đổi thứ " + maxExchanges + " thì hết lượt đổi tiếp (nhưng vẫn được yêu cầu trả hàng hoàn tiền trong " + days + " ngày kể từ mốc nhận hàng đổi đó).\n"
                + "- Bước 1: Mở chi tiết đơn hàng, vào mục Đổi hàng và theo dõi giao hàng đổi.\n"
                + "- Bước 2: Chọn sản phẩm muốn đổi, chọn size/màu thay thế còn hàng, số lượng đổi, nhập lý do, tình trạng sản phẩm và tải lên bắt buộc 1 đến 5 ảnh minh chứng thực tế rồi bấm Gửi yêu cầu đổi hàng. Khi còn Chờ duyệt, khách có thể bấm Hủy yêu cầu.\n"
                + "- Bước 3: Sau khi cửa hàng duyệt, hệ thống giữ chỗ size/màu thay thế trong " + reserve + " ngày để chờ khách gửi hàng cũ về (nếu quá hạn giữ chỗ chưa gửi, yêu cầu sẽ tự động hủy).\n"
                + "- Bước 4: Đóng gói nguyên hộp kèm mã đơn hàng gửi về kho hậu mãi, rồi nhập Đơn vị vận chuyển và Mã vận đơn gửi trả trên đơn hàng (có thể dùng chung 1 mã vận đơn nếu đóng chung kiện nhiều sản phẩm). Khi báo đã gửi hàng, hệ thống gia hạn giữ size lên 14 ngày.\n"
                + "- Bước 5: Sau khi kho nhận và kiểm tra hàng cũ, cửa hàng tạo vận đơn chiều đi gửi hàng thay thế để khách theo dõi.\n"
                + "- Bước 6: Khi đơn vị vận chuyển báo giao thành công hoặc cửa hàng xác nhận đã giao hàng đổi thành công thì yêu cầu đổi hàng hoàn tất (ngoài ra khi nhận đủ hàng đổi xong, khách cũng có thể bấm Tôi đã nhận hàng đổi). Nếu khách chưa bấm, hệ thống tự động xác nhận sau 14 ngày kể từ lần gửi hàng đổi gần nhất. Sau khi hoàn tất lần đổi đầu tiên, khách có thêm " + days + " ngày để đổi tiếp 1 lần nữa hoặc yêu cầu trả hàng hoàn tiền nếu cần.\n\n"
                + "4. HỦY ĐƠN HÀNG VÀ HOÀN TIỀN KHI HỦY:\n"
                + "- Đơn đang Chờ xác nhận: Khách hủy ngay toàn bộ đơn trong mục Hủy đơn / Trả hàng và hoàn tiền (bấm Hủy đơn hàng). Đơn COD hoặc VietQR chưa thanh toán sẽ hủy ngay, không phát sinh hoàn tiền. Đơn VietQR đã thanh toán cần nhập tài khoản ngân hàng nhận hoàn để hệ thống tự tạo khoản chờ hoàn toàn bộ số tiền đã thanh toán.\n"
                + "- Đơn Đã xác nhận (chưa giao vận): Khách bấm Gửi yêu cầu hủy (nhập lý do và tài khoản nhận hoàn nếu đã thanh toán) để quản trị viên duyệt trước khi giao hàng; có thể Rút yêu cầu khi còn chờ duyệt.\n"
                + "- Đơn Đang giao: Không thể hủy trực tiếp trên web; khách cần liên hệ trực tiếp cửa hàng để được hỗ trợ. Cửa hàng chỉ hoàn kho và tạo khoản hoàn (nếu đã thanh toán) sau khi nhận lại hàng giao không thành công.\n"
                + "- Chuyển khoản VietQR đến muộn sau khi đơn quá hạn " + qrMinutes + " phút và tự hủy: cửa hàng sẽ đối soát ghi nhận vào danh sách chờ hoàn cho khách.\n\n"
                + "5. Địa chỉ kho nhận hàng hoàn / đổi và kênh hỗ trợ trực tiếp:\n"
                + "- Địa chỉ kho: " + name + " - SĐT: " + phone + " - Địa chỉ: " + address + ".\n"
                + "- Khi gửi hàng về kho: đóng gói nguyên hộp giày và ghi chú mã đơn hàng trên kiện hàng.\n"
                + "- Cần hỗ trợ trực tiếp cho đơn hàng cụ thể: nhắn qua khung chat với Chủ cửa hàng SOLEVA ngay trên website, gọi/nhắn Zalo Hotline 0949 276 795 hoặc Messenger ở cuối trang.";
    }

    private static String clean(String message) {
        return AssistantSearchConstraints.normalize(message)
                .replaceAll("[!?.…,;:()\\[\\]\"']+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static String fallback(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }
}
