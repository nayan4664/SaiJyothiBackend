package com.saijyothi.bookstore.dto;

public record PaymentVerifyResponse(
        boolean success,
        String message,
        String paymentId,
        String orderNumber,
        String paymentStatus) {
}
