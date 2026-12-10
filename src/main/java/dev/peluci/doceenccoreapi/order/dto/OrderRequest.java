package dev.peluci.doceenccoreapi.order.dto;

import dev.peluci.doceenccoreapi.order.FulfillmentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record OrderRequest(
        @NotNull UUID customerId,
        @NotNull FulfillmentType fulfillmentType,
        @Size(max = 255) String deliveryAddress,
        LocalDate deliveryDate,
        @Size(max = 1000) String notes,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal deliveryFee,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal discount,
        @NotNull @Size(max = 200) List<@NotNull @Valid OrderItemRequest> items) {
}
