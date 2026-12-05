package dev.peluci.doceenccoreapi.production;

import dev.peluci.doceenccoreapi.ingredient.BaseUnit;
import dev.peluci.doceenccoreapi.order.Order;
import dev.peluci.doceenccoreapi.order.OrderStatus;
import dev.peluci.doceenccoreapi.product.RecipeQuantityMode;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ProductionRepository extends Repository<Order, UUID> {

    interface OrderLineRow {
        UUID getOrderId();
        UUID getProductId();
        String getProductName();
        boolean isProductActive();
        BigDecimal getRecipeQuantity();
        RecipeQuantityMode getRecipeQuantityMode();
        int getQuantity();
        UUID getRecipeId();
        String getRecipeName();
        boolean isRecipeActive();
        BigDecimal getYieldQuantity();
        BaseUnit getYieldUnit();
        Integer getPrepTimeMinutes();
    }

    interface IngredientUsageRow {
        UUID getOwnerId();
        UUID getIngredientId();
        String getIngredientName();
        String getBrandSupplier();
        String getCategoryName();
        BaseUnit getBaseUnit();
        boolean isActive();
        BigDecimal getPackageQuantity();
        BigDecimal getPackagePrice();
        BigDecimal getUnitPrice();
        BigDecimal getQuantity();
    }

    @Query("""
            SELECT o.id AS orderId,
                   p.id AS productId,
                   p.name AS productName,
                   p.active AS productActive,
                   p.recipeQuantity AS recipeQuantity,
                   p.recipeQuantityMode AS recipeQuantityMode,
                   i.quantity AS quantity,
                   r.id AS recipeId,
                   r.name AS recipeName,
                   r.active AS recipeActive,
                   r.yieldQuantity AS yieldQuantity,
                   r.yieldUnit AS yieldUnit,
                   r.prepTimeMinutes AS prepTimeMinutes
            FROM Order o
            JOIN o.items i
            JOIN i.product p
            JOIN p.recipe r
            WHERE o.status IN :statuses
              AND o.deliveryDate >= :from
              AND o.deliveryDate <= :to""")
    List<OrderLineRow> findOrderLines(@Param("statuses") Collection<OrderStatus> statuses,
                                      @Param("from") LocalDate from,
                                      @Param("to") LocalDate to);

    @Query("""
            SELECT COUNT(o) FROM Order o
            WHERE o.status IN :statuses
              AND o.deliveryDate IS NULL""")
    long countUndatedOrders(@Param("statuses") Collection<OrderStatus> statuses);

    @Query("""
            SELECT r.id AS ownerId,
                   ing.id AS ingredientId,
                   ing.name AS ingredientName,
                   ing.brandSupplier AS brandSupplier,
                   c.name AS categoryName,
                   ing.baseUnit AS baseUnit,
                   ing.active AS active,
                   ing.price.packageQuantity AS packageQuantity,
                   ing.price.packagePrice AS packagePrice,
                   ing.price.unitPrice AS unitPrice,
                   ri.quantity AS quantity
            FROM RecipeItem ri
            JOIN ri.recipe r
            JOIN ri.ingredient ing
            JOIN ing.category c
            WHERE r.id IN :recipeIds""")
    List<IngredientUsageRow> findRecipeIngredients(@Param("recipeIds") Collection<UUID> recipeIds);

    @Query("""
            SELECT p.id AS ownerId,
                   ing.id AS ingredientId,
                   ing.name AS ingredientName,
                   ing.brandSupplier AS brandSupplier,
                   c.name AS categoryName,
                   ing.baseUnit AS baseUnit,
                   ing.active AS active,
                   ing.price.packageQuantity AS packageQuantity,
                   ing.price.packagePrice AS packagePrice,
                   ing.price.unitPrice AS unitPrice,
                   pi.quantity AS quantity
            FROM ProductItem pi
            JOIN pi.product p
            JOIN pi.ingredient ing
            JOIN ing.category c
            WHERE p.id IN :productIds""")
    List<IngredientUsageRow> findProductExtraIngredients(@Param("productIds") Collection<UUID> productIds);
}
