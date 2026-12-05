package dev.peluci.doceenccoreapi.product;

import dev.peluci.doceenccoreapi.shared.numeric.Scale;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Objects;

public final class ProductPricingCalculator {

    public enum MarginStatus {
        NO_PRICE,
        LOSS,
        BELOW_TARGET,
        ON_TARGET
    }

    public record UnitCost(BigDecimal recipePortion, BigDecimal extras, BigDecimal labor,
                           BigDecimal batchLabor, BigDecimal hourlyLaborRate, BigDecimal batchYieldUnits,
                           BigDecimal total) {
    }

    public record ChannelPricing(BigDecimal price, BigDecimal grossProfit, BigDecimal marginPercent,
                                 MarginStatus status, BigDecimal suggestedPrice) {
    }

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MINUTES_PER_HOUR = BigDecimal.valueOf(60);

    private ProductPricingCalculator() {
    }

    public static UnitCost unitCost(BigDecimal recipeTotalCost, BigDecimal recipeYieldQuantity,
                                    BigDecimal recipeQuantity, Collection<BigDecimal> extraItemCosts) {
        return unitCost(recipeTotalCost, recipeYieldQuantity, recipeQuantity, RecipeQuantityMode.YIELD_UNIT,
                extraItemCosts, null, BigDecimal.ZERO);
    }

    public static UnitCost unitCost(BigDecimal recipeTotalCost, BigDecimal recipeYieldQuantity,
                                    BigDecimal recipeQuantity, RecipeQuantityMode quantityMode,
                                    Collection<BigDecimal> extraItemCosts,
                                    Integer recipePrepTimeMinutes, BigDecimal hourlyLaborRate) {
        Objects.requireNonNull(recipeTotalCost, "recipeTotalCost");
        Objects.requireNonNull(quantityMode, "quantityMode");
        Objects.requireNonNull(extraItemCosts, "extraItemCosts");
        Objects.requireNonNull(hourlyLaborRate, "hourlyLaborRate");

        requirePositive(recipeYieldQuantity, "recipeYieldQuantity");
        requirePositive(recipeQuantity, "recipeQuantity");

        if (recipeTotalCost.signum() < 0) {
            throw new IllegalArgumentException("recipeTotalCost must not be negative");
        }
        if (hourlyLaborRate.signum() < 0) {
            throw new IllegalArgumentException("hourlyLaborRate must not be negative");
        }
        if (recipePrepTimeMinutes != null && recipePrepTimeMinutes <= 0) {
            throw new IllegalArgumentException("recipePrepTimeMinutes must be positive");
        }

        BigDecimal recipePortion = switch (quantityMode) {
            case YIELD_UNIT -> Scale.money(Scale.divide(recipeTotalCost.multiply(recipeQuantity), recipeYieldQuantity));
            case BATCH -> Scale.money(recipeTotalCost.multiply(recipeQuantity));
        };
        BigDecimal extras = Scale.money(extraItemCosts.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal normalizedRate = Scale.money(hourlyLaborRate);
        BigDecimal batchYieldUnits = switch (quantityMode) {
            case YIELD_UNIT -> Scale.quantity(Scale.divide(recipeYieldQuantity, recipeQuantity));
            case BATCH -> Scale.quantity(Scale.divide(BigDecimal.ONE, recipeQuantity));
        };

        BigDecimal batchLabor;
        BigDecimal labor;
        if (recipePrepTimeMinutes == null || normalizedRate.signum() == 0) {
            batchLabor = Scale.money(BigDecimal.ZERO);
            labor = Scale.money(BigDecimal.ZERO);
        } else {
            BigDecimal minutes = BigDecimal.valueOf(recipePrepTimeMinutes);
            batchLabor = Scale.money(Scale.divide(normalizedRate.multiply(minutes), MINUTES_PER_HOUR));
            labor = switch (quantityMode) {
                case YIELD_UNIT -> Scale.money(Scale.divide(
                        normalizedRate.multiply(minutes).multiply(recipeQuantity),
                        MINUTES_PER_HOUR.multiply(recipeYieldQuantity)));
                case BATCH -> Scale.money(Scale.divide(
                        normalizedRate.multiply(minutes).multiply(recipeQuantity),
                        MINUTES_PER_HOUR));
            };
        }

        return new UnitCost(recipePortion, extras, labor, batchLabor, normalizedRate, batchYieldUnits,
                recipePortion.add(extras).add(labor));
    }

    public static ChannelPricing channel(BigDecimal unitCost, BigDecimal price, BigDecimal targetMarginPercent) {
        Objects.requireNonNull(unitCost, "unitCost");
        Objects.requireNonNull(targetMarginPercent, "targetMarginPercent");

        if (unitCost.signum() < 0) {
            throw new IllegalArgumentException("unitCost must not be negative");
        }

        if (targetMarginPercent.signum() < 0 || targetMarginPercent.compareTo(HUNDRED) >= 0) {
            throw new IllegalArgumentException("targetMarginPercent must be in [0, 100)");
        }

        BigDecimal suggested = suggestedPrice(unitCost, targetMarginPercent);
        if (price == null) {
            return new ChannelPricing(null, null, null, MarginStatus.NO_PRICE, suggested);
        }

        BigDecimal sellingPrice = Scale.money(price);
        requirePositive(sellingPrice, "price");

        BigDecimal profit = sellingPrice.subtract(unitCost);
        BigDecimal margin = Scale.percentage(Scale.divide(profit.multiply(HUNDRED), sellingPrice));
        return new ChannelPricing(sellingPrice, Scale.money(profit), margin,
                status(profit, sellingPrice, targetMarginPercent), suggested);
    }

    private static BigDecimal suggestedPrice(BigDecimal unitCost, BigDecimal targetMarginPercent) {
        if (unitCost.signum() == 0) {
            return null;
        }
        return Scale.divideMoneyUp(unitCost.multiply(HUNDRED), HUNDRED.subtract(targetMarginPercent));
    }

    private static MarginStatus status(BigDecimal profit, BigDecimal price, BigDecimal targetMarginPercent) {
        if (profit.signum() < 0) {
            return MarginStatus.LOSS;
        }

        boolean reachesTarget = profit.multiply(HUNDRED).compareTo(targetMarginPercent.multiply(price)) >= 0;
        return reachesTarget ? MarginStatus.ON_TARGET : MarginStatus.BELOW_TARGET;
    }

    private static void requirePositive(BigDecimal value, String name) {
        Objects.requireNonNull(value, name);
        if (value.signum() <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

}
