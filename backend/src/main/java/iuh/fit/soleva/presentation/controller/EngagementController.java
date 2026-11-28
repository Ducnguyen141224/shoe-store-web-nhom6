package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.service.EngagementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1")
public class EngagementController {
    private final EngagementService engagement;
    public EngagementController(EngagementService engagement) { this.engagement=engagement; }
    @PostMapping("/contact-messages") public ContactResponse contact(@Valid @RequestBody ContactRequest request) { return engagement.contact(request); }
    @GetMapping("/admin/contact-messages") public List<ContactResponse> contacts(@RequestParam(defaultValue="0") int page) { return engagement.contacts(page); }
    @PatchMapping("/admin/contact-messages/{id}") public ContactResponse update(@PathVariable long id,@Valid @RequestBody ContactStatus request) { return engagement.updateContact(id,request.status()); }
}
