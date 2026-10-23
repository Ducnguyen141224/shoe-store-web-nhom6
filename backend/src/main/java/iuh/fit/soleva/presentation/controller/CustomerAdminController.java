package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AuthDtos.*;
import iuh.fit.soleva.core.service.CustomerAdminService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/customers")
public class CustomerAdminController {
    private final CustomerAdminService customers;

    public CustomerAdminController(CustomerAdminService customers) { this.customers = customers; }

    @GetMapping
    public PageResponse<CustomerView> list(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return customers.list(q, status, page, size);
    }

    @GetMapping("/{id}")
    public CustomerView get(@PathVariable long id) { return customers.get(id); }

    @PostMapping
    public ResponseEntity<CustomerView> invite(@Valid @RequestBody InviteCustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customers.invite(request));
    }

    @PatchMapping("/{id}")
    public CustomerView update(@PathVariable long id, @Valid @RequestBody CustomerUpdateRequest request) {
        return customers.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public CustomerView status(@PathVariable long id, @Valid @RequestBody StatusRequest request) {
        return customers.changeStatus(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) { customers.delete(id); }

    @PostMapping("/{id}/password-reset")
    public MessageResponse passwordReset(@PathVariable long id) {
        customers.sendPasswordReset(id);
        return new MessageResponse("Nếu tài khoản đang hoạt động, email khôi phục sẽ được gửi.");
    }
}
