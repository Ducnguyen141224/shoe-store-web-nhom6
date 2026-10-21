package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.service.ExportService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@RestController
@RequestMapping("/api/reports/export")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ExportController {

    private final ExportService exportService;

    @GetMapping("/orders/csv")
    public void exportOrdersCsv(
            @RequestParam(required = false) String status,
            HttpServletResponse response
    ) throws IOException {
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"soleva-orders-report.csv\"");
        exportService.exportOrdersCsv(response.getOutputStream(), status);
    }

    @GetMapping("/customers/csv")
    public void exportCustomersCsv(HttpServletResponse response) throws IOException {
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"soleva-customers-report.csv\"");
        exportService.exportCustomersCsv(response.getOutputStream());
    }

    @GetMapping("/orders/{orderId}/pdf")
    public ResponseEntity<byte[]> getOrderPdf(@PathVariable Long orderId) throws IOException {
        byte[] pdfBytes = exportService.generateOrderPdf(orderId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"soleva-order-" + orderId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }
}
