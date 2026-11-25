/*
 * @ (#) AssistantController.java       1.0     29/10/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */
package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AssistantChatRequest;
import iuh.fit.soleva.core.dto.AssistantChatResponse;
import iuh.fit.soleva.core.dto.AssistantOrderRequest;
import iuh.fit.soleva.core.service.AssistantOrderService;
import iuh.fit.soleva.core.service.AssistantService;
import iuh.fit.soleva.infrastructure.security.UserIdPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import iuh.fit.soleva.core.dto.AssistantImageSearchRequest;
import iuh.fit.soleva.core.service.AssistantImageSearchService;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

/*
 * @description:
 * author: Nguyen Van Duc
 * @date: 29/10/2026
 * @version     1.0
 */
@RestController
@RequestMapping("/api/v1/assistant")
public class AssistantController {
    private final AssistantService assistantService;
    private final AssistantOrderService orderService;
    private final AssistantImageSearchService imageSearch;

    public AssistantController(AssistantService assistantService, AssistantOrderService orderService,
                               AssistantImageSearchService imageSearch) {
        this.assistantService = assistantService;
        this.orderService = orderService;
        this.imageSearch = imageSearch;
    }

    @PostMapping("/chat")
    public AssistantChatResponse chat(
            @Valid @RequestBody AssistantChatRequest request,
            @AuthenticationPrincipal UserIdPrincipal user) {
        long userId = user.getUserId();
        return assistantService.chat(request, userId);
    }

    @GetMapping("/conversation")
    public AssistantService.ConversationView conversation(@AuthenticationPrincipal UserIdPrincipal user) {
        return assistantService.conversation(user.getUserId());
    }

    @PostMapping(value = "/search/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AssistantChatResponse searchImage(@Valid @ModelAttribute AssistantImageSearchRequest request,
                                             @AuthenticationPrincipal UserIdPrincipal user) {
        return imageSearch.search(request, user.getUserId());
    }

    @DeleteMapping("/conversation")
    public AssistantService.ConversationView reset(@AuthenticationPrincipal UserIdPrincipal user) {
        return assistantService.reset(user.getUserId());
    }

    @GetMapping("/orders/draft")
    public ResponseEntity<AssistantOrderService.DraftView> draft(@AuthenticationPrincipal UserIdPrincipal user) {
        AssistantOrderService.DraftView currentDraft = orderService.current(user.getUserId());
        if (currentDraft == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(currentDraft);
    }

    @PostMapping("/orders/draft")
    public AssistantOrderService.DraftView prepare(@AuthenticationPrincipal UserIdPrincipal user,
                                                  @Valid @RequestBody AssistantOrderRequest request) {
        return orderService.prepare(user.getUserId(), request);
    }

    @PostMapping("/orders/{id}/confirm")
    public AssistantOrderService.DraftView confirm(@AuthenticationPrincipal UserIdPrincipal user,
            @PathVariable UUID id, @Valid @RequestBody AssistantOrderRequest.Confirm request) {
        return orderService.confirm(user.getUserId(), id.toString());
    }
}
