package dev.peluci.doceenccoreapi.production.dto;

import dev.peluci.doceenccoreapi.ingredient.BaseUnit;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

public record ProductionPlanResponse(
        @Schema(requiredMode = REQUIRED) LocalDate from,
        @Schema(requiredMode = REQUIRED) LocalDate to,
        @Schema(requiredMode = REQUIRED) boolean includePending,
        @Schema(requiredMode = REQUIRED) Summary summary,
        @Schema(requiredMode = REQUIRED) List<ProductDemand> products,
        @Schema(requiredMode = REQUIRED) List<RecipeDemand> recipes,
        @Schema(requiredMode = REQUIRED) List<ShoppingIngredient> ingredients) {

    public record Summary(
            @Schema(requiredMode = REQUIRED) long ordersCount,
            @Schema(requiredMode = REQUIRED) long undatedOrdersCount,
            @Schema(requiredMode = REQUIRED) int totalUnits,
            @Schema(requiredMode = REQUIRED) int estimatedPrepMinutes,
            @Schema(requiredMode = REQUIRED) BigDecimal estimatedUsageCost,
            @Schema(requiredMode = REQUIRED) BigDecimal estimatedPurchaseCost) {
    }

    public record ProductDemand(
            @Schema(requiredMode = REQUIRED) UUID productId,
            @Schema(requiredMode = REQUIRED) String productName,
            @Schema(requiredMode = REQUIRED) UUID recipeId,
            @Schema(requiredMode = REQUIRED) String recipeName,
            @Schema(requiredMode = REQUIRED) int totalQuantity,
            @Schema(requiredMode = REQUIRED) int ordersCount,
            @Schema(requiredMode = REQUIRED) boolean active) {
    }

    public record RecipeDemand(
            @Schema(requiredMode = REQUIRED) UUID recipeId,
            @Schema(requiredMode = REQUIRED) String recipeName,
            @Schema(requiredMode = REQUIRED) BigDecimal yieldQuantity,
            @Schema(requiredMode = REQUIRED) BaseUnit yieldUnit,
            @Schema(requiredMode = REQUIRED) BigDecimal totalYieldNeeded,
            @Schema(requiredMode = REQUIRED) BigDecimal exactBatches,
            @Schema(requiredMode = REQUIRED) int wholeBatches,
            @Schema(requiredMode = REQUIRED, nullable = true) Integer prepTimeMinutes,
            @Schema(requiredMode = REQUIRED, nullable = true) Integer estimatedPrepMinutes,
            @Schema(requiredMode = REQUIRED) boolean active) {
    }

    public record ShoppingIngredient(
            @Schema(requiredMode = REQUIRED) UUID ingredientId,
            @Schema(requiredMode = REQUIRED) String ingredientName,
            @Schema(requiredMode = REQUIRED, nullable = true) String brandSupplier,
            @Schema(requiredMode = REQUIRED) String categoryName,
            @Schema(requiredMode = REQUIRED) BaseUnit baseUnit,
            @Schema(requiredMode = REQUIRED) BigDecimal quantityNeeded,
            @Schema(requiredMode = REQUIRED) BigDecimal packageQuantity,
            @Schema(requiredMode = REQUIRED) BigDecimal packagePrice,
            @Schema(requiredMode = REQUIRED) int packagesToBuy,
            @Schema(requiredMode = REQUIRED) BigDecimal estimatedUsageCost,
            @Schema(requiredMode = REQUIRED) BigDecimal estimatedPurchaseCost,
            @Schema(requiredMode = REQUIRED) boolean active) {
    }
}
