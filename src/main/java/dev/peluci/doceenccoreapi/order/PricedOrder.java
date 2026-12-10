package dev.peluci.doceenccoreapi.order;

import dev.peluci.doceenccoreapi.customer.Customer;
import dev.peluci.doceenccoreapi.order.OrderPricingCalculator.Item;
import dev.peluci.doceenccoreapi.order.OrderPricingCalculator.Line;
import dev.peluci.doceenccoreapi.order.OrderPricingCalculator.LineStatus;
import dev.peluci.doceenccoreapi.order.OrderPricingCalculator.Result;
import dev.peluci.doceenccoreapi.product.Product;

import dev.peluci.doceenccoreapi.shared.numeric.Scale;

import java.math.BigDecimal;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record PricedOrder(Order order, PriceChannel channel, List<PricedLine> lines,
                          BigDecimal subtotal, BigDecimal total, Result calculation) {

    public record PricedLine(OrderItem item, String productName, BigDecimal unitPrice, BigDecimal unitCost,
                             BigDecimal subtotal, LineIssue issue) {
    }

    public static PricedOrder of(Order order, BigDecimal hourlyLaborRate) {
        return order.isPending() ? live(order, hourlyLaborRate) : frozen(order);
    }

    public static BigDecimal totalOf(Order order, BigDecimal hourlyLaborRate) {
        return order.isPending() ? live(order, hourlyLaborRate).total() : order.getTotalAmount();
    }

    private static PricedOrder live(Order order, BigDecimal hourlyLaborRate) {
        PriceChannel channel = channelOf(order.getCustomer());

        List<OrderItem> priceable = order.getItems().stream()
                .filter(item -> item.getProduct().isActive())
                .toList();
        Result result = OrderPricingCalculator.calculate(channel,
                priceable.stream().map(item -> calculatorItem(item, hourlyLaborRate)).toList(),
                order.getDeliveryFee(),
                order.getDiscount());

        Map<OrderItem, Line> lineByItem = new IdentityHashMap<>();
        for (int i = 0; i < priceable.size(); i++) {
            lineByItem.put(priceable.get(i), result.lines().get(i));
        }

        List<PricedLine> lines = order.getItems().stream().map(item -> {
            Product product = item.getProduct();
            Line line = lineByItem.get(item);

            if (line == null) {
                return new PricedLine(item, product.getName(), null, null, null, LineIssue.ARCHIVED);
            }
            if (line.status() == LineStatus.NO_PRICE) {
                return new PricedLine(item, product.getName(), null, line.unitCost(), null, LineIssue.NO_PRICE);
            }

            return new PricedLine(item, product.getName(), line.unitPrice(), line.unitCost(), line.subtotal(), null);
        }).toList();

        BigDecimal total = Scale.money(result.total().max(BigDecimal.ZERO));
        return new PricedOrder(order, channel, lines, result.subtotal(), total, result);
    }

    private static PricedOrder frozen(Order order) {
        List<PricedLine> lines = order.getItems().stream()
                .map(item -> new PricedLine(item, nameOf(item), item.getUnitPrice(), item.getUnitCost(),
                        item.frozenSubtotal(), null))
                .toList();
        BigDecimal subtotal = Scale.money(lines.stream()
                .map(PricedLine::subtotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        return new PricedOrder(order, order.getPriceChannel(), lines, subtotal, order.getTotalAmount(), null);
    }

    private static String nameOf(OrderItem item) {
        return item.getProductName() != null ? item.getProductName() : item.getProduct().getName();
    }

    private static Item calculatorItem(OrderItem item, BigDecimal hourlyLaborRate) {
        return itemFor(item.getProduct(), item.getQuantity(), hourlyLaborRate);
    }

    static Item itemFor(Product product, int quantity, BigDecimal hourlyLaborRate) {
        return new Item(product.getRetailPrice(), product.getWholesalePrice(),
                product.unitCost(hourlyLaborRate).total(), quantity);
    }

    static PriceChannel channelOf(Customer customer) {
        return switch (customer.getType()) {
            case RETAIL -> PriceChannel.RETAIL;
            case WHOLESALE -> PriceChannel.WHOLESALE;
        };
    }
}
