package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.DashboardSummaryResponse;
import iuh.fit.soleva.core.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports/dashboard")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public ResponseEntity<DashboardSummaryResponse> getDashboardSummary(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "all") String metric
    ) {
        return ResponseEntity.ok(dashboardService.getDashboardSummary(days, metric));
    }
}
