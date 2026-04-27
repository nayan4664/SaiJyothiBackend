package com.saijyothi.bookstore.entity;

public enum PaymentStatus {
    PENDING("Payment pending"),
    INITIATED("Payment initiated"),
    COMPLETED("Payment completed"),
    FAILED("Payment failed"),
    CANCELLED("Payment cancelled");

    private final String displayName;

    PaymentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
