package dev.peluci.doceenccoreapi.report;

import dev.peluci.doceenccoreapi.order.PriceChannel;
import dev.peluci.doceenccoreapi.payment.PaymentMethod;
import dev.peluci.doceenccoreapi.payment.PaymentType;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse.ChannelBreakdown;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse.CustomerPerformance;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse.MonthlyPoint;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse.PaymentMethodBreakdown;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse.ProductPerformance;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse.ReportSummary;
import dev.peluci.doceenccoreapi.shared.numeric.Scale;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ReportCalculator {

    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(Scale.MONEY, Scale.ROUNDING);
    private static final BigDecimal ZERO_PERCENT = BigDecimal.ZERO.setScale(Scale.PERCENTAGE, Scale.ROUNDING);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public record DeliveredOrder(
            UUID id,
            Instant deliveredAt,
            PriceChannel channel,
            BigDecimal totalAmount,
            BigDecimal deliveryFee,
            BigDecimal discount,
            UUID customerId,
            String customerName,
            String storeName) {
    }

    public record DeliveredItem(
            UUID orderId,
            UUID productId,
            String productName,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal unitCost) {
    }

    public record PaymentEntry(
            LocalDate paidOn,
            PaymentMethod method,
            PaymentType type,
            BigDecimal amount) {
    }

    private ReportCalculator() {
    }

    public static ReportResponse calculate(LocalDate from, LocalDate to, ZoneId zone,
                                           List<DeliveredOrder> orders,
                                           List<DeliveredItem> items,
                                           List<PaymentEntry> payments) {
        Map<YearMonth, MonthAccumulator> months = new LinkedHashMap<>();
        for (YearMonth cursor = YearMonth.from(from); !cursor.isAfter(YearMonth.from(to)); cursor = cursor.plusMonths(1)) {
            months.put(cursor, new MonthAccumulator(cursor));
        }

        Map<UUID, BigDecimal> orderCosts = new HashMap<>();
        Map<UUID, ProductAccumulator> productsById = new LinkedHashMap<>();
        int totalUnitsSold = 0;

        for (DeliveredItem item : items) {
            totalUnitsSold += item.quantity();
            BigDecimal qty = BigDecimal.valueOf(item.quantity());
            BigDecimal lineRevenue = Scale.money(item.unitPrice().multiply(qty));
            BigDecimal lineCost = Scale.money(item.unitCost().multiply(qty));

            orderCosts.merge(item.orderId(), lineCost, BigDecimal::add);

            ProductAccumulator acc = productsById.computeIfAbsent(
                    item.productId(),
                    ignored -> new ProductAccumulator(item.productId(), item.productName()));
            acc.add(item.orderId(), item.quantity(), lineRevenue, lineCost);
        }

        Map<PriceChannel, ChannelAccumulator> channelsByType = new EnumMap<>(PriceChannel.class);
        for (PriceChannel channel : PriceChannel.values()) {
            channelsByType.put(channel, new ChannelAccumulator(channel));
        }

        Map<UUID, CustomerAccumulator> customersById = new LinkedHashMap<>();

        BigDecimal totalRevenue = ZERO_MONEY;
        BigDecimal totalEstimatedCost = ZERO_MONEY;
        BigDecimal totalDeliveryFees = ZERO_MONEY;
        BigDecimal totalDiscounts = ZERO_MONEY;

        for (DeliveredOrder order : orders) {
            BigDecimal revenue = Scale.money(order.totalAmount());
            BigDecimal cost = Scale.money(orderCosts.getOrDefault(order.id(), ZERO_MONEY));
            BigDecimal profit = Scale.money(revenue.subtract(cost));

            totalRevenue = totalRevenue.add(revenue);
            totalEstimatedCost = totalEstimatedCost.add(cost);
            totalDeliveryFees = totalDeliveryFees.add(Scale.money(order.deliveryFee()));
            totalDiscounts = totalDiscounts.add(Scale.money(order.discount()));

            YearMonth orderMonth = YearMonth.from(order.deliveredAt().atZone(zone).toLocalDate());
            MonthAccumulator monthAcc = months.get(orderMonth);
            if (monthAcc != null) {
                monthAcc.addOrder(revenue, cost, profit);
            }

            if (order.channel() != null) {
                channelsByType.get(order.channel()).add(revenue, profit);
            }

            customersById.computeIfAbsent(order.customerId(),
                            ignored -> new CustomerAccumulator(order.customerId(), order.customerName(), order.storeName()))
                    .add(revenue);
        }

        Map<PaymentMethod, PaymentAccumulator> paymentsByMethod = new EnumMap<>(PaymentMethod.class);
        for (PaymentMethod method : PaymentMethod.values()) {
            paymentsByMethod.put(method, new PaymentAccumulator(method));
        }

        BigDecimal totalCashReceived = ZERO_MONEY;
        for (PaymentEntry payment : payments) {
            BigDecimal amount = Scale.money(payment.amount());
            BigDecimal signed = payment.type() == PaymentType.PAYMENT ? amount : amount.negate();
            totalCashReceived = totalCashReceived.add(signed);

            paymentsByMethod.get(payment.method()).add(payment.type(), amount);

            YearMonth paymentMonth = YearMonth.from(payment.paidOn());
            MonthAccumulator monthAcc = months.get(paymentMonth);
            if (monthAcc != null) {
                monthAcc.addCash(signed);
            }
        }

        BigDecimal grossProfit = Scale.money(totalRevenue.subtract(totalEstimatedCost));
        BigDecimal marginPercent = percentOf(grossProfit, totalRevenue);
        BigDecimal averageTicket = orders.isEmpty()
                ? ZERO_MONEY
                : Scale.money(Scale.divide(totalRevenue, BigDecimal.valueOf(orders.size())));

        ReportSummary summary = new ReportSummary(
                orders.size(),
                totalUnitsSold,
                Scale.money(totalRevenue),
                Scale.money(totalEstimatedCost),
                grossProfit,
                marginPercent,
                averageTicket,
                Scale.money(totalDeliveryFees),
                Scale.money(totalDiscounts),
                Scale.money(totalCashReceived));

        List<MonthlyPoint> monthly = months.values().stream()
                .map(MonthAccumulator::toDto)
                .toList();

        BigDecimal finalRevenue = Scale.money(totalRevenue);
        List<ChannelBreakdown> channels = channelsByType.values().stream()
                .map(acc -> acc.toDto(finalRevenue))
                .toList();

        List<PaymentMethodBreakdown> paymentMethods = paymentsByMethod.values().stream()
                .map(PaymentAccumulator::toDto)
                .toList();

        List<ProductPerformance> topProducts = new ArrayList<>(productsById.size());
        for (ProductAccumulator acc : productsById.values()) {
            topProducts.add(acc.toDto());
        }
        topProducts.sort(Comparator.comparing(ProductPerformance::revenue).reversed()
                .thenComparing(Comparator.comparingInt(ProductPerformance::quantitySold).reversed())
                .thenComparing(p -> p.productName().toLowerCase(Locale.ROOT)));

        List<CustomerPerformance> topCustomers = new ArrayList<>(customersById.size());
        for (CustomerAccumulator acc : customersById.values()) {
            topCustomers.add(acc.toDto());
        }
        topCustomers.sort(Comparator.comparing(CustomerPerformance::revenue).reversed()
                .thenComparing(Comparator.comparingInt(CustomerPerformance::ordersCount).reversed())
                .thenComparing(c -> c.customerName().toLowerCase(Locale.ROOT)));

        return new ReportResponse(from, to, summary, monthly, channels, paymentMethods, topProducts, topCustomers);
    }

    private static BigDecimal percentOf(BigDecimal part, BigDecimal whole) {
        if (whole.signum() <= 0) {
            return ZERO_PERCENT;
        }
        return Scale.percentage(Scale.divide(part.multiply(HUNDRED), whole));
    }

    private static final class MonthAccumulator {
        final YearMonth month;
        long ordersCount;
        BigDecimal revenue = ZERO_MONEY;
        BigDecimal estimatedCost = ZERO_MONEY;
        BigDecimal grossProfit = ZERO_MONEY;
        BigDecimal cashReceived = ZERO_MONEY;

        MonthAccumulator(YearMonth month) {
            this.month = month;
        }

        void addOrder(BigDecimal rev, BigDecimal cost, BigDecimal profit) {
            this.ordersCount++;
            this.revenue = this.revenue.add(rev);
            this.estimatedCost = this.estimatedCost.add(cost);
            this.grossProfit = this.grossProfit.add(profit);
        }

        void addCash(BigDecimal signed) {
            this.cashReceived = this.cashReceived.add(signed);
        }

        MonthlyPoint toDto() {
            return new MonthlyPoint(
                    month.toString(),
                    ordersCount,
                    Scale.money(revenue),
                    Scale.money(estimatedCost),
                    Scale.money(grossProfit),
                    Scale.money(cashReceived));
        }
    }

    private static final class ChannelAccumulator {
        final PriceChannel channel;
        long ordersCount;
        BigDecimal revenue = ZERO_MONEY;
        BigDecimal grossProfit = ZERO_MONEY;

        ChannelAccumulator(PriceChannel channel) {
            this.channel = channel;
        }

        void add(BigDecimal rev, BigDecimal profit) {
            this.ordersCount++;
            this.revenue = this.revenue.add(rev);
            this.grossProfit = this.grossProfit.add(profit);
        }

        ChannelBreakdown toDto(BigDecimal totalRevenue) {
            BigDecimal rev = Scale.money(revenue);
            return new ChannelBreakdown(
                    channel,
                    ordersCount,
                    rev,
                    Scale.money(grossProfit),
                    percentOf(rev, totalRevenue));
        }
    }

    private static final class PaymentAccumulator {
        final PaymentMethod method;
        long paymentsCount;
        BigDecimal received = ZERO_MONEY;
        BigDecimal refunded = ZERO_MONEY;

        PaymentAccumulator(PaymentMethod method) {
            this.method = method;
        }

        void add(PaymentType type, BigDecimal amount) {
            if (type == PaymentType.PAYMENT) {
                this.paymentsCount++;
                this.received = this.received.add(amount);
            } else {
                this.refunded = this.refunded.add(amount);
            }
        }

        PaymentMethodBreakdown toDto() {
            BigDecimal rec = Scale.money(received);
            BigDecimal ref = Scale.money(refunded);
            return new PaymentMethodBreakdown(method, paymentsCount, rec, ref, Scale.money(rec.subtract(ref)));
        }
    }

    private static final class ProductAccumulator {
        final UUID productId;
        final String productName;
        final Set<UUID> orderIds = new HashSet<>();
        int quantitySold;
        BigDecimal revenue = ZERO_MONEY;
        BigDecimal estimatedCost = ZERO_MONEY;

        ProductAccumulator(UUID productId, String productName) {
            this.productId = productId;
            this.productName = productName;
        }

        void add(UUID orderId, int quantity, BigDecimal rev, BigDecimal cost) {
            this.orderIds.add(orderId);
            this.quantitySold += quantity;
            this.revenue = this.revenue.add(rev);
            this.estimatedCost = this.estimatedCost.add(cost);
        }

        ProductPerformance toDto() {
            BigDecimal rev = Scale.money(revenue);
            BigDecimal cost = Scale.money(estimatedCost);
            BigDecimal profit = Scale.money(rev.subtract(cost));
            return new ProductPerformance(
                    productId,
                    productName,
                    quantitySold,
                    orderIds.size(),
                    rev,
                    cost,
                    profit,
                    percentOf(profit, rev));
        }
    }

    private static final class CustomerAccumulator {
        final UUID customerId;
        final String customerName;
        final String storeName;
        int ordersCount;
        BigDecimal revenue = ZERO_MONEY;

        CustomerAccumulator(UUID customerId, String customerName, String storeName) {
            this.customerId = customerId;
            this.customerName = customerName;
            this.storeName = storeName;
        }

        void add(BigDecimal rev) {
            this.ordersCount++;
            this.revenue = this.revenue.add(rev);
        }

        CustomerPerformance toDto() {
            BigDecimal rev = Scale.money(revenue);
            BigDecimal avg = ordersCount == 0
                    ? ZERO_MONEY
                    : Scale.money(Scale.divide(rev, BigDecimal.valueOf(ordersCount)));
            return new CustomerPerformance(customerId, customerName, storeName, ordersCount, rev, avg);
        }
    }
}
