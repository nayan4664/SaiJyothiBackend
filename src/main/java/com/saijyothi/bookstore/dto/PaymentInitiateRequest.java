package com.saijyothi.bookstore.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record PaymentInitiateRequest(
        @NotNull(message = "Order ID is required") Long orderId) {
}
