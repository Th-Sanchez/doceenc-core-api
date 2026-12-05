package dev.peluci.doceenccoreapi.settings;

import dev.peluci.doceenccoreapi.settings.dto.SettingsResponse;
import dev.peluci.doceenccoreapi.settings.dto.UpdateSettingsRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SettingsService {

    private static final Logger log = LoggerFactory.getLogger(SettingsService.class);

    private final SettingsRepository settings;

    public SettingsService(SettingsRepository settings) {
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public SettingsResponse get() {
        return SettingsResponse.from(load());
    }

    @Transactional(readOnly = true)
    public TargetMargins targetMargins() {
        Settings current = load();
        return new TargetMargins(current.getTargetMarginRetail(), current.getTargetMarginWholesale());
    }

    @Transactional(readOnly = true)
    public PricingSettings pricing() {
        Settings current = load();
        return new PricingSettings(
                new TargetMargins(current.getTargetMarginRetail(), current.getTargetMarginWholesale()),
                current.getHourlyLaborRate());
    }

    public SettingsResponse update(UpdateSettingsRequest request) {
        Settings current = load();
        current.update(request.targetMarginRetail(), request.targetMarginWholesale(), request.hourlyLaborRate());
        Settings saved = settings.saveAndFlush(current);
        log.info("audit.event=settings.updated retailMargin={} wholesaleMargin={} hourlyLaborRate={}",
                saved.getTargetMarginRetail(), saved.getTargetMarginWholesale(), saved.getHourlyLaborRate());
        return SettingsResponse.from(saved);
    }

    private Settings load() {
        return settings.findById(Settings.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("Settings row is missing; the V11 migration creates it."));
    }
}
