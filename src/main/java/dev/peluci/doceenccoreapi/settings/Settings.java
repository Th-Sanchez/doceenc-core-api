package dev.peluci.doceenccoreapi.settings;

import dev.peluci.doceenccoreapi.shared.numeric.Scale;
import dev.peluci.doceenccoreapi.shared.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Table(name = "settings")
public class Settings extends AuditableEntity {

    public static final short SINGLETON_ID = 1;

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Id
    private Short id;

    @Column(name = "target_margin_retail", nullable = false, precision = 5, scale = Scale.PERCENTAGE)
    private BigDecimal targetMarginRetail;

    @Column(name = "target_margin_wholesale", nullable = false, precision = 5, scale = Scale.PERCENTAGE)
    private BigDecimal targetMarginWholesale;

    @Column(name = "hourly_labor_rate", nullable = false, precision = 12, scale = Scale.MONEY)
    private BigDecimal hourlyLaborRate = BigDecimal.ZERO;

    protected Settings() {
    }

    public void update(BigDecimal retail, BigDecimal wholesale, BigDecimal hourlyLaborRate) {
        this.targetMarginRetail = normalizeMargin(retail, "targetMarginRetail");
        this.targetMarginWholesale = normalizeMargin(wholesale, "targetMarginWholesale");
        this.hourlyLaborRate = normalizeHourlyLaborRate(hourlyLaborRate);
    }

    private static BigDecimal normalizeHourlyLaborRate(BigDecimal value) {
        Objects.requireNonNull(value, "hourlyLaborRate");
        BigDecimal normalized = Scale.money(value);

        if (normalized.signum() < 0) {
            throw new IllegalArgumentException("hourlyLaborRate must not be negative");
        }

        return normalized;
    }

    private static BigDecimal normalizeMargin(BigDecimal value, String name) {
        Objects.requireNonNull(value, name);
        BigDecimal normalized = Scale.percentage(value);

        if (normalized.signum() < 0 || normalized.compareTo(HUNDRED) >= 0) {
            throw new IllegalArgumentException(name + " must be in [0, 100)");
        }

        return normalized;
    }

    public Short getId() {
        return id;
    }

    public BigDecimal getTargetMarginRetail() {
        return targetMarginRetail;
    }

    public BigDecimal getTargetMarginWholesale() {
        return targetMarginWholesale;
    }

    public BigDecimal getHourlyLaborRate() {
        return hourlyLaborRate;
    }
}
