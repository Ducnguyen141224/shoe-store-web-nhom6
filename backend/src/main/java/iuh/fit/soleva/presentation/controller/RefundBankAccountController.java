package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.RefundBankAccountDtos;
import iuh.fit.soleva.core.dto.RefundResponse;
import iuh.fit.soleva.core.service.PaymentService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/me/refunds") @RequiredArgsConstructor
public class RefundBankAccountController {
    private final PaymentService payments;

    @PatchMapping("/{id}/bank-account")
    public RefundResponse update(@PathVariable long id,@AuthenticationPrincipal AccountPrincipal user,
                                 @Valid @RequestBody RefundBankAccountDtos.Input request) {
        return payments.updateRefundBankAccount(id,user.id(),request);
    }
}
