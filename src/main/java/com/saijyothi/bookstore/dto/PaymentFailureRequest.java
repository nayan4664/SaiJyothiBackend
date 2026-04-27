package com.saijyothi.bookstore.dto;

import jakarta.validation.constraints.NotNull;

public record PaymentFailureRequest(
        @NotNull(message = "Order ID is required") Long orderId) {
}
