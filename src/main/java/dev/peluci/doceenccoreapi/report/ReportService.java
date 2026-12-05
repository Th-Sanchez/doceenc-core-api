package dev.peluci.doceenccoreapi.report;

import dev.peluci.doceenccoreapi.order.OrderStatus;
import dev.peluci.doceenccoreapi.report.ReportCalculator.DeliveredItem;
import dev.peluci.doceenccoreapi.report.ReportCalculator.DeliveredOrder;
import dev.peluci.doceenccoreapi.report.ReportCalculator.PaymentEntry;
import dev.peluci.doceenccoreapi.report.ReportRepository.DeliveredItemRow;
import dev.peluci.doceenccoreapi.report.ReportRepository.DeliveredOrderRow;
import dev.peluci.doceenccoreapi.report.ReportRepository.PaymentRow;
import dev.peluci.doceenccoreapi.report.dto.ReportResponse;
import dev.peluci.doceenccoreapi.shared.error.ApiException;
import dev.peluci.doceenccoreapi.shared.error.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository repository;
    private final Clock clock;

    public ReportService(ReportRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public ReportResponse get(LocalDate requestedFrom, LocalDate requestedTo) {
        ZoneId zone = clock.getZone();
        LocalDate today = LocalDate.now(clock);
        LocalDate from;
        LocalDate to;
        if (requestedFrom == null && requestedTo == null) {
            from = today.withDayOfMonth(1);
            to = today.with(TemporalAdjusters.lastDayOfMonth());
        } else if (requestedFrom != null && requestedTo == null) {
            from = requestedFrom;
            to = requestedFrom;
        } else if (requestedFrom == null) {
            from = requestedTo;
            to = requestedTo;
        } else {
            from = requestedFrom;
            to = requestedTo;
        }

        if (from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                    "Start date must not be after end date.");
        }

        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();

        List<DeliveredOrderRow> orderRows = repository.findDeliveredOrders(OrderStatus.DELIVERED, start, end);
        List<DeliveredOrder> orders = orderRows.stream().map(ReportService::toOrder).toList();

        List<DeliveredItem> items = List.of();
        if (!orders.isEmpty()) {
            List<UUID> orderIds = orders.stream().map(DeliveredOrder::id).toList();
            items = repository.findDeliveredOrderItems(orderIds).stream()
                    .map(ReportService::toItem)
                    .toList();
        }

        List<PaymentEntry> payments = repository.findPaymentsInPeriod(from, to).stream()
                .map(ReportService::toPayment)
                .toList();

        return ReportCalculator.calculate(from, to, zone, orders, items, payments);
    }

    private static DeliveredOrder toOrder(DeliveredOrderRow row) {
        return new DeliveredOrder(
                row.getId(),
                row.getDeliveredAt(),
                row.getPriceChannel(),
                row.getTotalAmount(),
                row.getDeliveryFee(),
                row.getDiscount(),
                row.getCustomerId(),
                row.getCustomerName(),
                row.getCustomerStoreName());
    }

    private static DeliveredItem toItem(DeliveredItemRow row) {
        return new DeliveredItem(
                row.getOrderId(),
                row.getProductId(),
                row.getProductName(),
                row.getQuantity(),
                row.getUnitPrice(),
                row.getUnitCost());
    }

    private static PaymentEntry toPayment(PaymentRow row) {
        return new PaymentEntry(row.getPaidOn(), row.getMethod(), row.getType(), row.getAmount());
    }
}
