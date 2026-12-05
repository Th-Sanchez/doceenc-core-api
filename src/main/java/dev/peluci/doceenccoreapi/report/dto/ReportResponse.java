package dev.peluci.doceenccoreapi.report.dto;

import dev.peluci.doceenccoreapi.order.PriceChannel;
import dev.peluci.doceenccoreapi.payment.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record ReportResponse(
        @Schema(requiredMode = REQUIRED) LocalDate from,
        @Schema(requiredMode = REQUIRED) LocalDate to,
        @Schema(requiredMode = REQUIRED) ReportSummary summary,
        @Schema(requiredMode = REQUIRED) List<MonthlyPoint> monthly,
        @Schema(requiredMode = REQUIRED) List<ChannelBreakdown> channels,
        @Schema(requiredMode = REQUIRED) List<PaymentMethodBreakdown> paymentMethods,
        @Schema(requiredMode = REQUIRED) List<ProductPerformance> topProducts,
        @Schema(requiredMode = REQUIRED) List<CustomerPerformance> topCustomers) {

    public record ReportSummary(
            @Schema(requiredMode = REQUIRED) long deliveredOrdersCount,
            @Schema(requiredMode = REQUIRED) int totalUnitsSold,
            @Schema(requiredMode = REQUIRED) BigDecimal revenue,
            @Schema(requiredMode = REQUIRED) BigDecimal estimatedCost,
            @Schema(requiredMode = REQUIRED) BigDecimal grossProfit,
            @Schema(requiredMode = REQUIRED) BigDecimal marginPercent,
            @Schema(requiredMode = REQUIRED) BigDecimal averageTicket,
            @Schema(requiredMode = REQUIRED) BigDecimal deliveryFees,
            @Schema(requiredMode = REQUIRED) BigDecimal discounts,
            @Schema(requiredMode = REQUIRED) BigDecimal cashReceived) {
    }

    public record MonthlyPoint(
            @Schema(requiredMode = REQUIRED) String month,
            @Schema(requiredMode = REQUIRED) long ordersCount,
            @Schema(requiredMode = REQUIRED) BigDecimal revenue,
            @Schema(requiredMode = REQUIRED) BigDecimal estimatedCost,
            @Schema(requiredMode = REQUIRED) BigDecimal grossProfit,
            @Schema(requiredMode = REQUIRED) BigDecimal cashReceived) {
    }

    public record ChannelBreakdown(
            @Schema(requiredMode = REQUIRED) PriceChannel channel,
            @Schema(requiredMode = REQUIRED) long ordersCount,
            @Schema(requiredMode = REQUIRED) BigDecimal revenue,
            @Schema(requiredMode = REQUIRED) BigDecimal grossProfit,
            @Schema(requiredMode = REQUIRED) BigDecimal revenueSharePercent) {
    }

    public record PaymentMethodBreakdown(
            @Schema(requiredMode = REQUIRED) PaymentMethod method,
            @Schema(requiredMode = REQUIRED) long paymentsCount,
            @Schema(requiredMode = REQUIRED) BigDecimal receivedAmount,
            @Schema(requiredMode = REQUIRED) BigDecimal refundedAmount,
            @Schema(requiredMode = REQUIRED) BigDecimal netAmount) {
    }

    public record ProductPerformance(
            @Schema(requiredMode = REQUIRED) UUID productId,
            @Schema(requiredMode = REQUIRED) String productName,
            @Schema(requiredMode = REQUIRED) int quantitySold,
            @Schema(requiredMode = REQUIRED) int ordersCount,
            @Schema(requiredMode = REQUIRED) BigDecimal revenue,
            @Schema(requiredMode = REQUIRED) BigDecimal estimatedCost,
            @Schema(requiredMode = REQUIRED) BigDecimal grossProfit,
            @Schema(requiredMode = REQUIRED) BigDecimal marginPercent) {
    }

    public record CustomerPerformance(
            @Schema(requiredMode = REQUIRED) UUID customerId,
            @Schema(requiredMode = REQUIRED) String customerName,
            @Schema(requiredMode = REQUIRED, nullable = true) String storeName,
            @Schema(requiredMode = REQUIRED) int ordersCount,
            @Schema(requiredMode = REQUIRED) BigDecimal revenue,
            @Schema(requiredMode = REQUIRED) BigDecimal averageTicket) {
    }
}
