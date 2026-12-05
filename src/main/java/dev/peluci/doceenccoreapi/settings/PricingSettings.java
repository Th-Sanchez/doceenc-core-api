package dev.peluci.doceenccoreapi.settings;

import java.math.BigDecimal;

public record PricingSettings(TargetMargins margins, BigDecimal hourlyLaborRate) {
}
