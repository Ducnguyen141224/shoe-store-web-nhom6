/*
 * @ (#) OrderController.java       1.0     24/10/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */
package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.service.OrderWorkflowService;
import iuh.fit.soleva.infrastructure.security.UserIdPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/*
 * @description:
 * author: Nguyen Van Duc
 * @date: 24/10/2026
 * @version     1.0
 */
@RestController
@RequestMapping("/api/v1/me/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderWorkflowService orderService;

    @GetMapping("/{orderId}")
    public OrderWorkflowService.OrderView getOrderDetail(@PathVariable Long orderId, @AuthenticationPrincipal UserIdPrincipal principal){
        if(principal == null || principal.getUserId() == null){
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Bạn cần đăng nhập để xem đơn hàng."
            );
        }
        return orderService.detail(orderId, principal.getUserId(), false);
    }
}
