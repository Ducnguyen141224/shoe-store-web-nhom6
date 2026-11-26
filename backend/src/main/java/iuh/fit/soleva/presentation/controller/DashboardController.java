package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.DashboardSummaryResponse;
import iuh.fit.soleva.core.service.DashboardService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reports/dashboard")
@RequiredArgsConstructor
@Validated
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public ResponseEntity<DashboardSummaryResponse> getDashboardSummary(
            @RequestParam(defaultValue = "30") @Min(1) @Max(365) int days,
            @RequestParam(defaultValue = "all") String metric
    ) {
        return ResponseEntity.ok(dashboardService.getDashboardSummary(days, metric));
    }
}
