package dev.peluci.doceenccoreapi.recipe.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record SimulateRecipeRequest(
        @NotNull @Positive @Digits(integer = 10, fraction = 4) BigDecimal yieldQuantity,
        @NotNull @Size(max = 200) List<@NotNull @Valid RecipeItemRequest> items) {
}
