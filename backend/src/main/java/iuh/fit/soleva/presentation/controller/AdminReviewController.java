package iuh.fit.soleva.presentation.controller;
import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.dto.ReviewDtos.*;
import iuh.fit.soleva.core.service.ProductReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/admin/reviews") @RequiredArgsConstructor
public class AdminReviewController {
    private final ProductReviewService service;
    @GetMapping public PageResponse<AdminReviewView> list(@RequestParam(required=false) String status,
        @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) { return service.adminList(status,page,size); }
    @PatchMapping("/{id}") public AdminReviewView update(@PathVariable Long id,@Valid @RequestBody ReviewStatusInput input) { return service.moderate(id,input); }
}
