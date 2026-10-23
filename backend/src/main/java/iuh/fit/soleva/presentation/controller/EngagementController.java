package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.service.EngagementService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.MediaType;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.HtmlUtils;
import java.util.List;

@RestController @RequestMapping("/api/v1")
public class EngagementController {
    private final EngagementService engagement;
    public EngagementController(EngagementService engagement) { this.engagement=engagement; }
    @PostMapping("/newsletter/subscriptions")
    public MessageResponse subscribe(@Valid @RequestBody EmailRequest request) {
        engagement.subscribe(request); return new MessageResponse("Nếu cần xác nhận, email hướng dẫn sẽ được gửi đến bạn.");
    }
    @PostMapping(value="/newsletter/confirm",consumes=MediaType.APPLICATION_JSON_VALUE)
    public MessageResponse confirm(@Valid @RequestBody TokenRequest request) { engagement.confirm(request.token()); return new MessageResponse("Đã xác nhận đăng ký nhận tin."); }
    @PostMapping(value="/newsletter/unsubscribe",consumes=MediaType.APPLICATION_JSON_VALUE)
    public MessageResponse unsubscribe(@Valid @RequestBody TokenRequest request) { engagement.unsubscribe(request.token()); return new MessageResponse("Đã hủy nhận tin."); }
    @GetMapping(value="/newsletter/{action:confirm|unsubscribe}",produces=MediaType.TEXT_HTML_VALUE)
    public String confirmationPage(@PathVariable String action,@RequestParam @Pattern(regexp="[A-Za-z0-9_-]{43}") String token,CsrfToken csrf) {
        String label="confirm".equals(action)?"Xác nhận đăng ký":"Hủy nhận tin";
        return "<!doctype html><html lang=\"vi\"><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>SOLEVA</title>"
                +"<main><h1>"+label+"</h1><form method=\"post\"><input type=\"hidden\" name=\"token\" value=\""+HtmlUtils.htmlEscape(token)+"\">"
                +"<input type=\"hidden\" name=\""+csrf.getParameterName()+"\" value=\""+HtmlUtils.htmlEscape(csrf.getToken())+"\"><button type=\"submit\">"+label+"</button></form></main></html>";
    }
    @PostMapping(value="/newsletter/{action:confirm|unsubscribe}",consumes=MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public MessageResponse form(@PathVariable String action,@RequestParam @Pattern(regexp="[A-Za-z0-9_-]{43}") String token) {
        if("confirm".equals(action)) engagement.confirm(token); else engagement.unsubscribe(token);
        return new MessageResponse("Đã cập nhật lựa chọn nhận tin.");
    }
    @PostMapping("/contact-messages") public ContactResponse contact(@Valid @RequestBody ContactRequest request) { return engagement.contact(request); }
    @GetMapping("/admin/contact-messages") public List<ContactResponse> contacts(@RequestParam(defaultValue="0") int page) { return engagement.contacts(page); }
    @PatchMapping("/admin/contact-messages/{id}") public ContactResponse update(@PathVariable long id,@Valid @RequestBody ContactStatus request) { return engagement.updateContact(id,request.status()); }
}
