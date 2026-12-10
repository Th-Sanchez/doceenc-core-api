package dev.peluci.doceenccoreapi.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record OrderSimulationRequest(
        @NotNull UUID customerId,
        @NotNull @Size(max = 200) List<@NotNull @Valid OrderItemRequest> items,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal deliveryFee,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal discount) {
}
