package dev.peluci.doceenccoreapi.dashboard;

import dev.peluci.doceenccoreapi.dashboard.dto.DashboardResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "getDashboard", summary = "Deliveries, sales, cash received and receivables for the home screen")
    public DashboardResponse get() {
        return service.get();
    }
}
