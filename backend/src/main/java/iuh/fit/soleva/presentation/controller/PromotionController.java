package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.PromotionDtos.*;
import iuh.fit.soleva.core.service.PromotionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1/admin/promotions") @RequiredArgsConstructor
public class PromotionController {
    private final PromotionService promotions;
    @GetMapping public List<Response> list() { return promotions.list(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Response create(@Valid @RequestBody Request request) { return promotions.save(null, request); }
    @PutMapping("/{id}")
    public Response update(@PathVariable long id, @Valid @RequestBody Request request) { return promotions.save(id, request); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, @RequestParam long expectedVersion) { promotions.delete(id, expectedVersion); }
}
