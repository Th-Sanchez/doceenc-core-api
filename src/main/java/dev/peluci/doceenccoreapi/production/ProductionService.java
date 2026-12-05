package dev.peluci.doceenccoreapi.production;

import dev.peluci.doceenccoreapi.order.OrderStatus;
import dev.peluci.doceenccoreapi.production.ProductionPlanCalculator.IngredientComponent;
import dev.peluci.doceenccoreapi.production.ProductionPlanCalculator.OrderLine;
import dev.peluci.doceenccoreapi.production.ProductionRepository.IngredientUsageRow;
import dev.peluci.doceenccoreapi.production.ProductionRepository.OrderLineRow;
import dev.peluci.doceenccoreapi.production.dto.ProductionPlanResponse;
import dev.peluci.doceenccoreapi.shared.error.ApiException;
import dev.peluci.doceenccoreapi.shared.error.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ProductionService {

    private final ProductionRepository repository;
    private final Clock clock;

    public ProductionService(ProductionRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public ProductionPlanResponse plan(LocalDate requestedFrom, LocalDate requestedTo, boolean includePending) {
        LocalDate today = LocalDate.now(clock);
        LocalDate from;
        LocalDate to;
        if (requestedFrom == null && requestedTo == null) {
            from = today;
            to = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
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

        List<OrderStatus> statuses = includePending
                ? List.of(OrderStatus.CONFIRMED, OrderStatus.PENDING)
                : List.of(OrderStatus.CONFIRMED);

        long undatedOrdersCount = repository.countUndatedOrders(statuses);
        List<OrderLineRow> rows = repository.findOrderLines(statuses, from, to);

        if (rows.isEmpty()) {
            return ProductionPlanCalculator.calculate(from, to, includePending, undatedOrdersCount,
                    List.of(), List.of(), List.of());
        }

        Set<UUID> recipeIds = rows.stream().map(OrderLineRow::getRecipeId).collect(Collectors.toSet());
        Set<UUID> productIds = rows.stream().map(OrderLineRow::getProductId).collect(Collectors.toSet());

        List<OrderLine> orderLines = rows.stream().map(ProductionService::toOrderLine).toList();
        List<IngredientComponent> recipeComponents = repository.findRecipeIngredients(recipeIds).stream()
                .map(ProductionService::toComponent)
                .toList();
        List<IngredientComponent> productExtras = repository.findProductExtraIngredients(productIds).stream()
                .map(ProductionService::toComponent)
                .toList();

        return ProductionPlanCalculator.calculate(from, to, includePending, undatedOrdersCount,
                orderLines, recipeComponents, productExtras);
    }

    private static OrderLine toOrderLine(OrderLineRow row) {
        return new OrderLine(
                row.getOrderId(),
                row.getProductId(),
                row.getProductName(),
                row.isProductActive(),
                row.getRecipeQuantity(),
                row.getRecipeQuantityMode(),
                row.getQuantity(),
                row.getRecipeId(),
                row.getRecipeName(),
                row.isRecipeActive(),
                row.getYieldQuantity(),
                row.getYieldUnit(),
                row.getPrepTimeMinutes());
    }

    private static IngredientComponent toComponent(IngredientUsageRow row) {
        return new IngredientComponent(
                row.getOwnerId(),
                row.getIngredientId(),
                row.getIngredientName(),
                row.getBrandSupplier(),
                row.getCategoryName(),
                row.getBaseUnit(),
                row.isActive(),
                row.getPackageQuantity(),
                row.getPackagePrice(),
                row.getUnitPrice(),
                row.getQuantity());
    }
}
