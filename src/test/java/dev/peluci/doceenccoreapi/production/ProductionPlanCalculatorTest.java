package dev.peluci.doceenccoreapi.production;

import dev.peluci.doceenccoreapi.ingredient.BaseUnit;
import dev.peluci.doceenccoreapi.product.RecipeQuantityMode;
import dev.peluci.doceenccoreapi.production.ProductionPlanCalculator.IngredientComponent;
import dev.peluci.doceenccoreapi.production.ProductionPlanCalculator.OrderLine;
import dev.peluci.doceenccoreapi.production.dto.ProductionPlanResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProductionPlanCalculatorTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 2);
    private static final LocalDate TO = LocalDate.of(2026, 12, 6);

    @Test
    void emptyOrdersReturnZeroedSummaryAndPreservesUndatedCount() {
        ProductionPlanResponse plan = ProductionPlanCalculator.calculate(
                FROM, TO, false, 3, List.of(), List.of(), List.of());

        assertThat(plan.summary().ordersCount()).isZero();
        assertThat(plan.summary().undatedOrdersCount()).isEqualTo(3);
        assertThat(plan.summary().totalUnits()).isZero();
        assertThat(plan.summary().estimatedPrepMinutes()).isZero();
        assertThat(plan.summary().estimatedUsageCost()).isEqualByComparingTo("0.00");
        assertThat(plan.summary().estimatedPurchaseCost()).isEqualByComparingTo("0.00");
        assertThat(plan.products()).isEmpty();
        assertThat(plan.recipes()).isEmpty();
        assertThat(plan.ingredients()).isEmpty();
    }

    @Test
    void aggregatesYieldUnitAndBatchProductsAcrossOrdersAndMergesRecipeWithExtraIngredients() {
        UUID order1 = UUID.randomUUID();
        UUID order2 = UUID.randomUUID();
        UUID recipeId = UUID.randomUUID();
        UUID productUnitId = UUID.randomUUID();
        UUID productBatchId = UUID.randomUUID();
        UUID chocolateId = UUID.randomUUID();
        UUID boxId = UUID.randomUUID();

        // Recipe yields 30 units, prep time 40 min
        // Product 1 (YIELD_UNIT): 15 units of recipe per sold unit -> 2 sold units = 30 yield units (1.00 batch)
        // Product 2 (BATCH): 0.50 batch per sold unit -> 1 sold unit = 15 yield units (0.50 batch)
        // Total for recipe = 45 yield units = 1.50 exact batches -> 2 whole batches, 60 min prep
        List<OrderLine> lines = List.of(
                new OrderLine(order1, productUnitId, "Caixa 15 brigadeiros", true,
                        new BigDecimal("15"), RecipeQuantityMode.YIELD_UNIT, 1,
                        recipeId, "Massa Brigadeiro", true, new BigDecimal("30"), BaseUnit.UNIT, 40),
                new OrderLine(order2, productUnitId, "Caixa 15 brigadeiros", true,
                        new BigDecimal("15"), RecipeQuantityMode.YIELD_UNIT, 1,
                        recipeId, "Massa Brigadeiro", true, new BigDecimal("30"), BaseUnit.UNIT, 40),
                new OrderLine(order2, productBatchId, "Meia receita pote", true,
                        new BigDecimal("0.5"), RecipeQuantityMode.BATCH, 1,
                        recipeId, "Massa Brigadeiro", true, new BigDecimal("30"), BaseUnit.UNIT, 40));

        // Recipe uses 400g chocolate per batch -> 1.5 batches = 600g
        // Product 1 also uses 50g chocolate as topping extra per unit -> 2 * 50g = 100g (total chocolate = 700g)
        // Product 1 uses 1 box per unit -> 2 boxes
        List<IngredientComponent> recipeComponents = List.of(
                new IngredientComponent(recipeId, chocolateId, "Chocolate", "Callebaut", "Chocolates",
                        BaseUnit.GRAM, true, new BigDecimal("500"), new BigDecimal("25.00"),
                        new BigDecimal("0.050000"), new BigDecimal("400")));
        List<IngredientComponent> productExtras = List.of(
                new IngredientComponent(productUnitId, chocolateId, "Chocolate", "Callebaut", "Chocolates",
                        BaseUnit.GRAM, true, new BigDecimal("500"), new BigDecimal("25.00"),
                        new BigDecimal("0.050000"), new BigDecimal("50")),
                new IngredientComponent(productUnitId, boxId, "Caixa 15", "Pack", "Embalagens",
                        BaseUnit.UNIT, true, new BigDecimal("10"), new BigDecimal("20.00"),
                        new BigDecimal("2.000000"), new BigDecimal("1")));

        ProductionPlanResponse plan = ProductionPlanCalculator.calculate(
                FROM, TO, true, 1, lines, recipeComponents, productExtras);

        assertThat(plan.summary().ordersCount()).isEqualTo(2);
        assertThat(plan.summary().undatedOrdersCount()).isEqualTo(1);
        assertThat(plan.summary().totalUnits()).isEqualTo(3);
        assertThat(plan.summary().estimatedPrepMinutes()).isEqualTo(60);

        assertThat(plan.products()).hasSize(2);
        assertThat(plan.products().getFirst().productName()).isEqualTo("Caixa 15 brigadeiros");
        assertThat(plan.products().getFirst().totalQuantity()).isEqualTo(2);
        assertThat(plan.products().getFirst().ordersCount()).isEqualTo(2);

        assertThat(plan.recipes()).hasSize(1);
        var recipe = plan.recipes().getFirst();
        assertThat(recipe.totalYieldNeeded()).isEqualByComparingTo("45.0000");
        assertThat(recipe.exactBatches()).isEqualByComparingTo("1.50");
        assertThat(recipe.wholeBatches()).isEqualTo(2);
        assertThat(recipe.estimatedPrepMinutes()).isEqualTo(60);

        // Chocolate: 700g needed, 500g pkg => 2 packages (R$ 50.00), usage = 700 * 0.05 = R$ 35.00
        // Caixa 15: 2 un needed, 10 un pkg => 1 package (R$ 20.00), usage = 2 * 2.00 = R$ 4.00
        assertThat(plan.ingredients()).hasSize(2);
        var choco = plan.ingredients().get(0); // Chocolates before Embalagens
        assertThat(choco.ingredientName()).isEqualTo("Chocolate");
        assertThat(choco.quantityNeeded()).isEqualByComparingTo("700.0000");
        assertThat(choco.packagesToBuy()).isEqualTo(2);
        assertThat(choco.estimatedUsageCost()).isEqualByComparingTo("35.00");
        assertThat(choco.estimatedPurchaseCost()).isEqualByComparingTo("50.00");

        var box = plan.ingredients().get(1);
        assertThat(box.ingredientName()).isEqualTo("Caixa 15");
        assertThat(box.quantityNeeded()).isEqualByComparingTo("2.0000");
        assertThat(box.packagesToBuy()).isEqualTo(1);
        assertThat(box.estimatedUsageCost()).isEqualByComparingTo("4.00");
        assertThat(box.estimatedPurchaseCost()).isEqualByComparingTo("20.00");

        assertThat(plan.summary().estimatedUsageCost()).isEqualByComparingTo("39.00");
        assertThat(plan.summary().estimatedPurchaseCost()).isEqualByComparingTo("70.00");
    }

    @Test
    void exactMultiplesOfYieldAndPackageDoNotRoundUpWholeBatchesOrPackages() {
        UUID orderId = UUID.randomUUID();
        UUID recipeId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID ingId = UUID.randomUUID();

        // 3 orders/items totaling 30 units of a 30-unit recipe -> exact 1.00 batch, wholeBatches = 1
        List<OrderLine> lines = List.of(
                new OrderLine(orderId, productId, "Doce", true,
                        new BigDecimal("10"), RecipeQuantityMode.YIELD_UNIT, 3,
                        recipeId, "Massa", true, new BigDecimal("30"), BaseUnit.UNIT, null));
        List<IngredientComponent> recipeComponents = List.of(
                new IngredientComponent(recipeId, ingId, "Leite Condensado", null, "Laticínios",
                        BaseUnit.GRAM, true, new BigDecimal("395"), new BigDecimal("7.90"),
                        new BigDecimal("0.020000"), new BigDecimal("790")));

        ProductionPlanResponse plan = ProductionPlanCalculator.calculate(
                FROM, TO, false, 0, lines, recipeComponents, List.of());

        assertThat(plan.recipes().getFirst().exactBatches()).isEqualByComparingTo("1.00");
        assertThat(plan.recipes().getFirst().wholeBatches()).isEqualTo(1);
        assertThat(plan.recipes().getFirst().estimatedPrepMinutes()).isNull();
        assertThat(plan.ingredients().getFirst().packagesToBuy()).isEqualTo(2);
    }
}
