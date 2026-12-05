package dev.peluci.doceenccoreapi.product.dto;

import dev.peluci.doceenccoreapi.product.RecipeQuantityMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record SimulateProductRequest(
        @NotNull UUID recipeId,
        @NotNull @Positive @Digits(integer = 10, fraction = 4) BigDecimal recipeQuantity,
        RecipeQuantityMode recipeQuantityMode,
        @Positive @Digits(integer = 10, fraction = 2) BigDecimal retailPrice,
        @Positive @Digits(integer = 10, fraction = 2) BigDecimal wholesalePrice,
        @NotNull @Valid List<ProductItemRequest> items) {
}
