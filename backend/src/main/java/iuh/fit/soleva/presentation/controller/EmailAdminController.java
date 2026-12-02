package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AuthDtos.MessageResponse;
import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.infrastructure.mail.EmailDeliveryStore;
import iuh.fit.soleva.infrastructure.mail.EmailDeliveryStore.DeliveryView;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/email-deliveries")
public class EmailAdminController {
    private final EmailDeliveryStore delivery;

    public EmailAdminController(EmailDeliveryStore delivery) {
        this.delivery = delivery;
    }

    @GetMapping
    public PageResponse<DeliveryView> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return delivery.list(page, size);
    }

    @PostMapping("/{id}/retry")
    public MessageResponse retry(@PathVariable long id) {
        delivery.retry(id);
        return new MessageResponse("Email đã được xếp hàng gửi lại.");
    }
}
