package iuh.fit.soleva.presentation.controller;
import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.service.CouponService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/v1/admin/coupons")
public class CouponController {
    private final CouponService coupons;
    public CouponController(CouponService coupons) { this.coupons=coupons; }
    @GetMapping public List<CouponResponse> list(@RequestParam(defaultValue="0") int page) { return coupons.list(page); }
    @PostMapping public CouponResponse create(@Valid @RequestBody CouponRequest request) { return coupons.save(null,request); }
    @PutMapping("/{id}") public CouponResponse update(@PathVariable long id,@Valid @RequestBody CouponRequest request) { return coupons.save(id,request); }
}
