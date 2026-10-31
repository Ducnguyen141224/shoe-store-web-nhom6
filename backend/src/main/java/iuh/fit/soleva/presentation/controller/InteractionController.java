package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.InteractionRequest;
import iuh.fit.soleva.core.service.InteractionService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/interactions")
public class InteractionController {
    private final InteractionService service;
    public InteractionController(InteractionService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void record(@AuthenticationPrincipal AccountPrincipal user, @Valid @RequestBody InteractionRequest request,
                       HttpSession session) {
        // Bound accidental loops/client flooding; identity always comes from server authentication.
        synchronized (session) {
            long now = System.currentTimeMillis();
            long[] window = (long[]) session.getAttribute("interaction-rate-window");
            if (window == null || now - window[0] >= 60000) window = new long[]{now, 0};
            if (++window[1] > 120) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Quá nhiều tương tác.");
            session.setAttribute("interaction-rate-window", window);
        }
        service.record(user.id(), request);
    }
}
