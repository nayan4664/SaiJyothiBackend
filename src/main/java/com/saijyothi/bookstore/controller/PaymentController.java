package com.saijyothi.bookstore.controller;

import com.saijyothi.bookstore.dto.PaymentInitiateRequest;
import com.saijyothi.bookstore.dto.PaymentInitiateResponse;
import com.saijyothi.bookstore.dto.PaymentFailureRequest;
import com.saijyothi.bookstore.dto.PaymentVerifyRequest;
import com.saijyothi.bookstore.dto.PaymentVerifyResponse;

import com.saijyothi.bookstore.security.UserPrincipal;
import com.saijyothi.bookstore.exception.AuthenticationException;
import com.saijyothi.bookstore.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handles payment-related endpoints for order checkout and payment verification.
 * All endpoints require JWT authentication.
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /**
     * Initiates a payment for an order.
     * 
     * Creates a Razorpay order and returns payment initialization details
     * needed for the frontend to open the Razorpay checkout modal.
     * 
     * @param userPrincipal Authenticated user (from JWT token)
     * @param request Payment initiation request (contains order ID and order number)
     * @return PaymentInitiateResponse containing Razorpay checkout details
     * @status 200 OK - Payment initiated successfully
     * @status 401 Unauthorized - JWT token required or invalid
     * @status 400 Bad Request - Invalid request payload or order not found
     * @status 402 Payment Required - Order already paid or cannot be paid
     */
    @PostMapping("/initiate")
    @ResponseStatus(HttpStatus.OK)
    public PaymentInitiateResponse initiatePayment(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody PaymentInitiateRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-Demo-Payment", required = false) Boolean demo
    ) {
        if (userPrincipal == null) throw new AuthenticationException("Authentication required");
        return paymentService.initiatePayment(userPrincipal.getId(), request, Boolean.TRUE.equals(demo));
    }

    /**
     * Verifies a payment after Razorpay checkout completes.
     * 
     * Validates the Razorpay payment signature to ensure the payment
     * is authentic and not tampered. Updates the order with payment details
     * if verification succeeds.
     * 
     * @param userPrincipal Authenticated user (from JWT token)
     * @param request Payment verification request (Razorpay response data)
     * @return PaymentVerifyResponse confirming payment status
     * @status 200 OK - Payment verified successfully
     * @status 401 Unauthorized - JWT token required or invalid
     * @status 400 Bad Request - Invalid request payload or signature mismatch
     * @status 402 Payment Failed - Signature verification failed
     */
    @PostMapping("/verify")
    @ResponseStatus(HttpStatus.OK)
    public PaymentVerifyResponse verifyPayment(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody PaymentVerifyRequest request,
            @org.springframework.web.bind.annotation.RequestHeader(value = "X-Demo-Payment", required = false) Boolean demo
    ) {
        if (userPrincipal == null) throw new AuthenticationException("Authentication required");
        return paymentService.verifyPayment(userPrincipal.getId(), request, Boolean.TRUE.equals(demo));
    }

    @PostMapping("/failure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void handlePaymentFailure(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody PaymentFailureRequest request) {
        if (userPrincipal == null) throw new AuthenticationException("Authentication required");
        paymentService.handlePaymentFailure(userPrincipal.getId(), request.orderId());
    }
}
