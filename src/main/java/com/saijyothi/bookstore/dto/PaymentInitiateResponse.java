package com.saijyothi.bookstore.dto;

import java.math.BigDecimal;

public record PaymentInitiateResponse(
        Long orderId,
        String razorpayOrderId,
        String razorpayKeyId,
        BigDecimal amount,
        String currency,
        String customerEmail,
        String customerName,
        String orderNumber) {
}
