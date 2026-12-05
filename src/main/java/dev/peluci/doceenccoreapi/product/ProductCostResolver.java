package dev.peluci.doceenccoreapi.product;

import dev.peluci.doceenccoreapi.settings.SettingsService;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
public class ProductCostResolver {

    private final SettingsService settings;

    public ProductCostResolver(SettingsService settings) {
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public BigDecimal hourlyLaborRate() {
        return settings.pricing().hourlyLaborRate();
    }
}
