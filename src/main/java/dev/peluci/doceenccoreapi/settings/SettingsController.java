package dev.peluci.doceenccoreapi.settings;

import dev.peluci.doceenccoreapi.settings.dto.SettingsResponse;
import dev.peluci.doceenccoreapi.settings.dto.UpdateSettingsRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/settings")
@Tag(name = "Settings")
public class SettingsController {

    private final SettingsService service;

    public SettingsController(SettingsService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "getSettings")
    public SettingsResponse get() {
        return service.get();
    }

    @PutMapping
    @Operation(operationId = "updateSettings")
    public SettingsResponse update(@Valid @RequestBody UpdateSettingsRequest request) {
        return service.update(request);
    }
}
