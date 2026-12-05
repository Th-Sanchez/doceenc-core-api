package dev.peluci.doceenccoreapi.report;

import dev.peluci.doceenccoreapi.order.PriceChannel;
import dev.peluci.doceenccoreapi.payment.PaymentMethod;
import dev.peluci.doceenccoreapi.payment.PaymentType;
import dev.peluci.doceenccoreapi.report.ReportCalculator.DeliveredItem;
import dev.peluci.doceenccoreapi.report.ReportCalculator.DeliveredOrder;
import dev.peluci.doceenccoreapi.report.ReportCalculator.PaymentEntry;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse;
import dev.peluci.doceenccoreapi.shared.config.ClockConfig;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReportCalculatorTest {

    @Test
    void calculatesMonthlySeriesChannelsPaymentsAndRankings() {
        UUID order1 = UUID.randomUUID();
        UUID order2 = UUID.randomUUID();
        UUID prod1 = UUID.randomUUID();
        UUID prod2 = UUID.randomUUID();
        UUID cust1 = UUID.randomUUID();
        UUID cust2 = UUID.randomUUID();

        List<DeliveredOrder> orders = List.of(
                new DeliveredOrder(order1, Instant.parse("2026-10-15T15:00:00Z"), PriceChannel.RETAIL,
                        new BigDecimal("105.00"), new BigDecimal("10.00"), new BigDecimal("5.00"),
                        cust1, "Ana", null),
                new DeliveredOrder(order2, Instant.parse("2026-12-02T15:00:00Z"), PriceChannel.WHOLESALE,
                        new BigDecimal("200.00"), new BigDecimal("0.00"), new BigDecimal("0.00"),
                        cust2, "Mercadinho", "Mercadinho Doce"));

        List<DeliveredItem> items = List.of(
                new DeliveredItem(order1, prod1, "Brigadeiro", 10, new BigDecimal("10.00"), new BigDecimal("4.00")),
                new DeliveredItem(order2, prod2, "Brownie", 20, new BigDecimal("10.00"), new BigDecimal("5.00")));

        List<PaymentEntry> payments = List.of(
                new PaymentEntry(LocalDate.of(2026, 10, 15), PaymentMethod.PIX, PaymentType.PAYMENT, new BigDecimal("105.00")),
                new PaymentEntry(LocalDate.of(2026, 12, 2), PaymentMethod.CARD, PaymentType.PAYMENT, new BigDecimal("200.00")),
                new PaymentEntry(LocalDate.of(2026, 12, 3), PaymentMethod.PIX, PaymentType.REFUND, new BigDecimal("15.00")));

        ReportResponse report = ReportCalculator.calculate(
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 12, 31),
                ClockConfig.BUSINESS_ZONE,
                orders, items, payments);

        // Revenue = 305.00, Cost = 40 + 100 = 140.00, Profit = 165.00, Cash = 290.00
        assertThat(report.summary().deliveredOrdersCount()).isEqualTo(2);
        assertThat(report.summary().totalUnitsSold()).isEqualTo(30);
        assertThat(report.summary().revenue()).isEqualByComparingTo("305.00");
        assertThat(report.summary().estimatedCost()).isEqualByComparingTo("140.00");
        assertThat(report.summary().grossProfit()).isEqualByComparingTo("165.00");
        assertThat(report.summary().marginPercent()).isEqualByComparingTo("54.10");
        assertThat(report.summary().averageTicket()).isEqualByComparingTo("152.50");
        assertThat(report.summary().deliveryFees()).isEqualByComparingTo("10.00");
        assertThat(report.summary().discounts()).isEqualByComparingTo("5.00");
        assertThat(report.summary().cashReceived()).isEqualByComparingTo("290.00");

        // 3 consecutive months including empty November
        assertThat(report.monthly()).extracting(ReportResponse.MonthlyPoint::month)
                .containsExactly("2026-10", "2026-11", "2026-12");
        assertThat(report.monthly().get(1).revenue()).isEqualByComparingTo("0.00");
        assertThat(report.monthly().get(2).cashReceived()).isEqualByComparingTo("185.00");

        // Top products sorted by revenue desc
        assertThat(report.topProducts()).extracting(ReportResponse.ProductPerformance::productName)
                .containsExactly("Brownie", "Brigadeiro");
        assertThat(report.topProducts().get(0).marginPercent()).isEqualByComparingTo("50.00");

        // Top customers sorted by revenue desc
        assertThat(report.topCustomers()).extracting(ReportResponse.CustomerPerformance::customerName)
                .containsExactly("Mercadinho", "Ana");

        // Payment methods include PIX net 90.00 and CARD net 200.00
        var pix = report.paymentMethods().stream()
                .filter(p -> p.method() == PaymentMethod.PIX).findFirst().orElseThrow();
        assertThat(pix.receivedAmount()).isEqualByComparingTo("105.00");
        assertThat(pix.refundedAmount()).isEqualByComparingTo("15.00");
        assertThat(pix.netAmount()).isEqualByComparingTo("90.00");
    }

    @Test
    void emptyPeriodProducesZeroSummaryAndFullMonthRange() {
        ReportResponse report = ReportCalculator.calculate(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                ClockConfig.BUSINESS_ZONE,
                List.of(), List.of(), List.of());

        assertThat(report.summary().deliveredOrdersCount()).isZero();
        assertThat(report.summary().revenue()).isEqualByComparingTo("0.00");
        assertThat(report.summary().marginPercent()).isEqualByComparingTo("0.00");
        assertThat(report.monthly()).hasSize(1);
        assertThat(report.topProducts()).isEmpty();
        assertThat(report.topCustomers()).isEmpty();
    }
}
