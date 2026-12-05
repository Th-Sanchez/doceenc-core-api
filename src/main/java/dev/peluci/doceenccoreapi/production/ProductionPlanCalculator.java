package dev.peluci.doceenccoreapi.production;

import dev.peluci.doceenccoreapi.ingredient.BaseUnit;
import dev.peluci.doceenccoreapi.product.RecipeQuantityMode;
import dev.peluci.doceenccoreapi.production.dto.ProductionPlanResponse;
import dev.peluci.doceenccoreapi.production.dto.ProductionPlanResponse.ProductDemand;
import dev.peluci.doceenccoreapi.production.dto.ProductionPlanResponse.RecipeDemand;
import dev.peluci.doceenccoreapi.production.dto.ProductionPlanResponse.ShoppingIngredient;
import dev.peluci.doceenccoreapi.production.dto.ProductionPlanResponse.Summary;
import dev.peluci.doceenccoreapi.shared.numeric.Scale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ProductionPlanCalculator {

    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(Scale.MONEY, Scale.ROUNDING);

    public record OrderLine(
            UUID orderId,
            UUID productId,
            String productName,
            boolean productActive,
            BigDecimal recipeQuantity,
            RecipeQuantityMode recipeQuantityMode,
            int quantity,
            UUID recipeId,
            String recipeName,
            boolean recipeActive,
            BigDecimal yieldQuantity,
            BaseUnit yieldUnit,
            Integer prepTimeMinutes) {
    }

    public record IngredientComponent(
            UUID ownerId,
            UUID ingredientId,
            String ingredientName,
            String brandSupplier,
            String categoryName,
            BaseUnit baseUnit,
            boolean active,
            BigDecimal packageQuantity,
            BigDecimal packagePrice,
            BigDecimal unitPrice,
            BigDecimal quantity) {
    }

    private ProductionPlanCalculator() {
    }

    public static ProductionPlanResponse calculate(LocalDate from, LocalDate to, boolean includePending,
                                                   long undatedOrdersCount,
                                                   List<OrderLine> orderLines,
                                                   List<IngredientComponent> recipeComponents,
                                                   List<IngredientComponent> productExtraComponents) {
        if (orderLines.isEmpty()) {
            return new ProductionPlanResponse(
                    from,
                    to,
                    includePending,
                    new Summary(0, undatedOrdersCount, 0, 0, ZERO_MONEY, ZERO_MONEY),
                    List.of(),
                    List.of(),
                    List.of());
        }

        Set<UUID> orderIds = new HashSet<>();
        Map<UUID, ProductAccumulator> productsById = new LinkedHashMap<>();
        Map<UUID, RecipeAccumulator> recipesById = new LinkedHashMap<>();
        int totalUnits = 0;

        for (OrderLine line : orderLines) {
            orderIds.add(line.orderId());
            totalUnits += line.quantity();

            ProductAccumulator productAcc = productsById.computeIfAbsent(
                    line.productId(),
                    ignored -> new ProductAccumulator(line));
            productAcc.add(line.orderId(), line.quantity());

            RecipeAccumulator recipeAcc = recipesById.computeIfAbsent(
                    line.recipeId(),
                    ignored -> new RecipeAccumulator(line));
            BigDecimal yieldNeededForLine = yieldNeededForLine(line);
            recipeAcc.addYield(yieldNeededForLine);
        }

        Map<UUID, List<IngredientComponent>> recipeComponentsByRecipe = groupByOwner(recipeComponents);
        Map<UUID, List<IngredientComponent>> extrasByProduct = groupByOwner(productExtraComponents);
        Map<UUID, IngredientAccumulator> ingredientsById = new LinkedHashMap<>();

        List<RecipeDemand> recipes = new ArrayList<>(recipesById.size());
        int totalPrepMinutes = 0;

        for (RecipeAccumulator recipeAcc : recipesById.values()) {
            BigDecimal rawBatches = Scale.divide(recipeAcc.totalYieldNeeded, recipeAcc.yieldQuantity);
            BigDecimal exactBatches = Scale.percentage(rawBatches);
            int wholeBatches = recipeAcc.totalYieldNeeded
                    .divide(recipeAcc.yieldQuantity, 0, RoundingMode.CEILING)
                    .intValueExact();

            Integer estimatedPrepMinutes = null;
            if (recipeAcc.prepTimeMinutes != null) {
                int minutes = rawBatches.multiply(BigDecimal.valueOf(recipeAcc.prepTimeMinutes))
                        .setScale(0, Scale.ROUNDING)
                        .intValueExact();
                estimatedPrepMinutes = Math.max(1, minutes);
                totalPrepMinutes += estimatedPrepMinutes;
            }

            recipes.add(new RecipeDemand(
                    recipeAcc.recipeId,
                    recipeAcc.recipeName,
                    Scale.quantity(recipeAcc.yieldQuantity),
                    recipeAcc.yieldUnit,
                    Scale.quantity(recipeAcc.totalYieldNeeded),
                    exactBatches,
                    wholeBatches,
                    recipeAcc.prepTimeMinutes,
                    estimatedPrepMinutes,
                    recipeAcc.active));

            for (IngredientComponent component : recipeComponentsByRecipe.getOrDefault(recipeAcc.recipeId, List.of())) {
                BigDecimal needed = rawBatches.multiply(component.quantity());
                ingredientsById.computeIfAbsent(component.ingredientId(), ignored -> new IngredientAccumulator(component))
                        .add(needed);
            }
        }

        List<ProductDemand> products = new ArrayList<>(productsById.size());
        for (ProductAccumulator productAcc : productsById.values()) {
            products.add(new ProductDemand(
                    productAcc.productId,
                    productAcc.productName,
                    productAcc.recipeId,
                    productAcc.recipeName,
                    productAcc.totalQuantity,
                    productAcc.orderIds.size(),
                    productAcc.active));

            BigDecimal productUnits = BigDecimal.valueOf(productAcc.totalQuantity);
            for (IngredientComponent component : extrasByProduct.getOrDefault(productAcc.productId, List.of())) {
                BigDecimal needed = productUnits.multiply(component.quantity());
                ingredientsById.computeIfAbsent(component.ingredientId(), ignored -> new IngredientAccumulator(component))
                        .add(needed);
            }
        }

        List<ShoppingIngredient> ingredients = new ArrayList<>(ingredientsById.size());
        BigDecimal totalUsageCost = ZERO_MONEY;
        BigDecimal totalPurchaseCost = ZERO_MONEY;

        for (IngredientAccumulator ingAcc : ingredientsById.values()) {
            BigDecimal quantityNeeded = Scale.quantity(ingAcc.quantityNeeded);
            int packagesToBuy = quantityNeeded
                    .divide(ingAcc.packageQuantity, 0, RoundingMode.CEILING)
                    .intValueExact();
            BigDecimal usageCost = Scale.money(ingAcc.quantityNeeded.multiply(ingAcc.unitPrice));
            BigDecimal purchaseCost = Scale.money(ingAcc.packagePrice.multiply(BigDecimal.valueOf(packagesToBuy)));

            totalUsageCost = totalUsageCost.add(usageCost);
            totalPurchaseCost = totalPurchaseCost.add(purchaseCost);

            ingredients.add(new ShoppingIngredient(
                    ingAcc.ingredientId,
                    ingAcc.ingredientName,
                    ingAcc.brandSupplier,
                    ingAcc.categoryName,
                    ingAcc.baseUnit,
                    quantityNeeded,
                    Scale.quantity(ingAcc.packageQuantity),
                    Scale.money(ingAcc.packagePrice),
                    packagesToBuy,
                    usageCost,
                    purchaseCost,
                    ingAcc.active));
        }

        products.sort(Comparator.comparingInt(ProductDemand::totalQuantity).reversed()
                .thenComparing(p -> p.productName().toLowerCase(Locale.ROOT)));
        recipes.sort(Comparator.comparing(RecipeDemand::exactBatches).reversed()
                .thenComparing(r -> r.recipeName().toLowerCase(Locale.ROOT)));
        ingredients.sort(Comparator.comparing((ShoppingIngredient i) -> i.categoryName().toLowerCase(Locale.ROOT))
                .thenComparing(i -> i.ingredientName().toLowerCase(Locale.ROOT)));

        Summary summary = new Summary(
                orderIds.size(),
                undatedOrdersCount,
                totalUnits,
                totalPrepMinutes,
                Scale.money(totalUsageCost),
                Scale.money(totalPurchaseCost));

        return new ProductionPlanResponse(from, to, includePending, summary, products, recipes, ingredients);
    }

    private static BigDecimal yieldNeededForLine(OrderLine line) {
        BigDecimal units = BigDecimal.valueOf(line.quantity());
        return switch (line.recipeQuantityMode()) {
            case YIELD_UNIT -> units.multiply(line.recipeQuantity());
            case BATCH -> units.multiply(line.recipeQuantity()).multiply(line.yieldQuantity());
        };
    }

    private static Map<UUID, List<IngredientComponent>> groupByOwner(List<IngredientComponent> components) {
        Map<UUID, List<IngredientComponent>> map = new HashMap<>();
        for (IngredientComponent component : components) {
            map.computeIfAbsent(component.ownerId(), ignored -> new ArrayList<>()).add(component);
        }
        return map;
    }

    private static final class ProductAccumulator {
        final UUID productId;
        final String productName;
        final UUID recipeId;
        final String recipeName;
        final boolean active;
        final Set<UUID> orderIds = new HashSet<>();
        int totalQuantity;

        ProductAccumulator(OrderLine line) {
            this.productId = line.productId();
            this.productName = line.productName();
            this.recipeId = line.recipeId();
            this.recipeName = line.recipeName();
            this.active = line.productActive();
        }

        void add(UUID orderId, int quantity) {
            this.orderIds.add(orderId);
            this.totalQuantity += quantity;
        }
    }

    private static final class RecipeAccumulator {
        final UUID recipeId;
        final String recipeName;
        final BigDecimal yieldQuantity;
        final BaseUnit yieldUnit;
        final Integer prepTimeMinutes;
        final boolean active;
        BigDecimal totalYieldNeeded = BigDecimal.ZERO;

        RecipeAccumulator(OrderLine line) {
            this.recipeId = line.recipeId();
            this.recipeName = line.recipeName();
            this.yieldQuantity = line.yieldQuantity();
            this.yieldUnit = line.yieldUnit();
            this.prepTimeMinutes = line.prepTimeMinutes();
            this.active = line.recipeActive();
        }

        void addYield(BigDecimal yield) {
            this.totalYieldNeeded = this.totalYieldNeeded.add(yield);
        }
    }

    private static final class IngredientAccumulator {
        final UUID ingredientId;
        final String ingredientName;
        final String brandSupplier;
        final String categoryName;
        final BaseUnit baseUnit;
        final boolean active;
        final BigDecimal packageQuantity;
        final BigDecimal packagePrice;
        final BigDecimal unitPrice;
        BigDecimal quantityNeeded = BigDecimal.ZERO;

        IngredientAccumulator(IngredientComponent component) {
            this.ingredientId = component.ingredientId();
            this.ingredientName = component.ingredientName();
            this.brandSupplier = component.brandSupplier();
            this.categoryName = component.categoryName();
            this.baseUnit = component.baseUnit();
            this.active = component.active();
            this.packageQuantity = component.packageQuantity();
            this.packagePrice = component.packagePrice();
            this.unitPrice = component.unitPrice();
        }

        void add(BigDecimal quantity) {
            this.quantityNeeded = this.quantityNeeded.add(quantity);
        }
    }
}
