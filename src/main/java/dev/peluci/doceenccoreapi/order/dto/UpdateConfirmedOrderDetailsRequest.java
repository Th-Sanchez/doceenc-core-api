package dev.peluci.doceenccoreapi.order.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateConfirmedOrderDetailsRequest(
        @NotNull LocalDate deliveryDate,
        @Size(max = 255) String deliveryAddress,
        @Size(max = 1000) String notes) {
}
