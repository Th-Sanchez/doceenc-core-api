package dev.peluci.doceenccoreapi.ingredient;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IngredientPriceHistoryRepository extends JpaRepository<IngredientPriceHistory, UUID> {

    @Query("SELECT MAX(h.purchasedOn) FROM IngredientPriceHistory h WHERE h.ingredientId = :ingredientId")
    Optional<LocalDate> findLatestPurchaseDate(@Param("ingredientId") UUID ingredientId);

    List<IngredientPriceHistory> findByIngredientIdOrderByPurchasedOnDescCreatedAtDesc(UUID ingredientId);

    @Query(value = """
            SELECT id, ingredient_id, package_price, package_quantity, unit_price, purchased_on, created_at
            FROM (
                SELECT h.id,
                       h.ingredient_id,
                       h.package_price,
                       h.package_quantity,
                       h.unit_price,
                       h.purchased_on,
                       h.created_at,
                       ROW_NUMBER() OVER (
                           PARTITION BY h.ingredient_id
                           ORDER BY h.purchased_on DESC, h.created_at DESC, h.id DESC
                       ) AS rn
                FROM ingredient_price_history h
                WHERE h.ingredient_id IN (:ids)
            ) ranked
            WHERE ranked.rn <= 2""", nativeQuery = true)
    List<IngredientPriceHistory> findLatestTwoPerIngredient(@Param("ids") Collection<UUID> ids);

}
