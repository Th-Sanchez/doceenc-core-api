package dev.peluci.doceenccoreapi.order;

import dev.peluci.doceenccoreapi.shared.numeric.Scale;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public final class OrderPricingCalculator {

    public enum LineStatus {
        PRICED,
        NO_PRICE
    }

    public record Item(BigDecimal retailPrice, BigDecimal wholesalePrice, BigDecimal unitCost, int quantity) {
    }

    public record Line(LineStatus status, BigDecimal unitPrice, BigDecimal unitCost, BigDecimal subtotal) {
    }

    public record Result(List<Line> lines, BigDecimal subtotal, BigDecimal deliveryFee, BigDecimal discount,
                         BigDecimal total) {
    }

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(Scale.MONEY, Scale.ROUNDING);

    private OrderPricingCalculator() {
    }

    public static Result calculate(PriceChannel channel, List<Item> items) {
        return calculate(channel, items, ZERO, ZERO);
    }

    public static Result calculate(PriceChannel channel, List<Item> items, BigDecimal deliveryFee, BigDecimal discount) {
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(items, "items");

        BigDecimal fee = normalizeNonNegative(deliveryFee, "deliveryFee");
        BigDecimal disc = normalizeNonNegative(discount, "discount");

        List<Line> lines = items.stream().map(item -> line(channel, item)).toList();

        BigDecimal subtotal = Scale.money(lines.stream()
                .map(Line::subtotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        BigDecimal total = Scale.money(subtotal.add(fee).subtract(disc));

        return new Result(lines, subtotal, fee, disc, total);
    }

    private static BigDecimal normalizeNonNegative(BigDecimal value, String field) {
        if (value == null) {
            return ZERO;
        }
        BigDecimal normalized = Scale.money(value);
        if (normalized.signum() < 0) {
            throw new IllegalArgumentException(field + " must not be negative");
        }
        return normalized;
    }

    private static Line line(PriceChannel channel, Item item) {
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(item.unitCost(), "unitCost");

        if (item.quantity() <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }

        if (item.unitCost().signum() < 0) {
            throw new IllegalArgumentException("unitCost must not be negative");
        }

        BigDecimal unitCost = Scale.money(item.unitCost());
        BigDecimal price = switch (channel) {
            case RETAIL -> item.retailPrice();
            case WHOLESALE -> item.wholesalePrice();
        };

        if (price == null) {
            return new Line(LineStatus.NO_PRICE, null, unitCost, null);
        }

        BigDecimal unitPrice = Scale.money(price);
        if (unitPrice.signum() <= 0) {
            throw new IllegalArgumentException("price must be positive");
        }

        BigDecimal subtotal = Scale.money(unitPrice.multiply(BigDecimal.valueOf(item.quantity())));
        return new Line(LineStatus.PRICED, unitPrice, unitCost, subtotal);
    }

}
