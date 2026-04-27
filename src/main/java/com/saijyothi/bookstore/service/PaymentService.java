package com.saijyothi.bookstore.service;

import com.saijyothi.bookstore.dto.PaymentInitiateRequest;
import com.saijyothi.bookstore.dto.PaymentInitiateResponse;
import com.saijyothi.bookstore.dto.PaymentVerifyRequest;
import com.saijyothi.bookstore.dto.PaymentVerifyResponse;
import com.saijyothi.bookstore.entity.Order;
import com.saijyothi.bookstore.entity.PaymentStatus;
import com.saijyothi.bookstore.exception.OrderNotFoundException;
import com.saijyothi.bookstore.exception.PaymentFailedException;
import com.saijyothi.bookstore.exception.PaymentVerificationException;
import com.saijyothi.bookstore.repository.OrderRepository;
import java.time.Instant;
import java.math.BigDecimal;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PaymentService {

    private final OrderRepository orderRepository;
    private final RazorpayService razorpayService;
    private final OrderService orderService;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    public PaymentService(OrderRepository orderRepository, RazorpayService razorpayService, OrderService orderService) {
        this.orderRepository = orderRepository;
        this.razorpayService = razorpayService;
        this.orderService = orderService;
    }

    /**
     * Initiates a payment by creating a Razorpay order
     * @param userId User ID from authentication principal
     * @param request Payment initiation request containing order ID
     * @return PaymentInitiateResponse with Razorpay order details
     */
    public PaymentInitiateResponse initiatePayment(Long userId, PaymentInitiateRequest request, boolean demoMode) {
        // Fetch the order from database
        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new OrderNotFoundException(request.orderId()));

        // Verify that the order belongs to the authenticated user
        if (!order.getUser().getId().equals(userId)) {
            throw new PaymentFailedException("Unauthorized: You cannot initiate payment for someone else's order");
        }

        // Verify order hasn't already been paid
        if (order.getPaymentStatus() == PaymentStatus.COMPLETED) {
            throw new PaymentFailedException("This order has already been paid");
        }

        try {
            // If demoMode requested or Razorpay keys are not configured (development/demo), return a synthetic
            // response so frontend can proceed with a demo checkout flow.
            if (demoMode || razorpayKeyId == null || razorpayKeySecret == null
                || razorpayKeyId.contains("placeholder") || razorpayKeySecret.contains("placeholder")) {
                String demoRazorpayOrderId = "demo_order_" + Instant.now().toEpochMilli();
                order.setRazorpayOrderId(demoRazorpayOrderId);
                order.setPaymentStatus(PaymentStatus.INITIATED);
                order.setUpdatedAt(Instant.now());
                orderRepository.save(order);

                return new PaymentInitiateResponse(
                        order.getId(),
                        demoRazorpayOrderId,
                        razorpayKeyId == null ? "rzp_test_demo" : razorpayKeyId,
                        order.getTotal(),
                        "INR",
                        order.getEmail(),
                        order.getFullName(),
                        order.getOrderNumber()
                );
            }

            // Create Razorpay order
            JSONObject razorpayOrderJson = razorpayService.createOrder(
                order.getId(),
                order.getTotal(),
                order.getEmail(),
                order.getPhone()
            );

            // Extract order ID from response
            String razorpayOrderId = razorpayOrderJson.getString("id");

            // Update order with Razorpay order ID and mark as initiated
            order.setRazorpayOrderId(razorpayOrderId);
            order.setPaymentStatus(PaymentStatus.INITIATED);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);

            // Return response with Razorpay checkout details
            return new PaymentInitiateResponse(
                order.getId(),
                razorpayOrderId,
                razorpayKeyId,
                order.getTotal(),
                "INR",
                order.getEmail(),
                order.getFullName(),
                order.getOrderNumber()
            );

        } catch (Exception e) {
            order.setPaymentStatus(PaymentStatus.FAILED);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
            throw new PaymentFailedException("Failed to initiate payment: " + e.getMessage(), e);
        }
    }

    /**
     * Verifies a payment after Razorpay checkout completes
     * @param userId User ID from authentication principal
     * @param request Verification request containing Razorpay response data
     * @return PaymentVerifyResponse with verification status
     */
    public PaymentVerifyResponse verifyPayment(Long userId, PaymentVerifyRequest request, boolean demoMode) {
        // Fetch the order from database
        Order order = orderRepository.findById(request.orderId())
                .orElseThrow(() -> new OrderNotFoundException(request.orderId()));

        // Verify that the order belongs to the authenticated user
        if (!order.getUser().getId().equals(userId)) {
            throw new PaymentFailedException("Unauthorized: You cannot verify payment for someone else's order");
        }

        try {
            // If running in demo mode (no Razorpay keys), accept a demo verification
                if (demoMode || razorpayKeyId == null || razorpayKeySecret == null
                    || razorpayKeyId.contains("placeholder") || razorpayKeySecret.contains("placeholder")) {
                // Mark payment as completed and finalize order (demo path)
                Instant verifiedAt = Instant.now();
                order.setRazorpayPaymentId(request.razorpayPaymentId());
                order.setRazorpaySignature(request.razorpaySignature());
                order.setPaymentVerifiedAt(verifiedAt);
                order.setUpdatedAt(Instant.now());
                orderRepository.save(order);

                Order finalizedOrder = orderService.finalizeOrderAfterSuccessfulPayment(userId, order.getId());
                finalizedOrder.setRazorpayPaymentId(request.razorpayPaymentId());
                finalizedOrder.setRazorpaySignature(request.razorpaySignature());
                finalizedOrder.setPaymentVerifiedAt(verifiedAt);
                finalizedOrder.setUpdatedAt(Instant.now());
                orderRepository.save(finalizedOrder);

                return new PaymentVerifyResponse(
                    true,
                    "Payment verified (demo)",
                    request.razorpayPaymentId(),
                    finalizedOrder.getOrderNumber(),
                    PaymentStatus.COMPLETED.name()
                );
                }

            // Verify the payment signature
            boolean isValid = razorpayService.verifyPaymentSignature(
                    request.razorpayOrderId(),
                    request.razorpayPaymentId(),
                    request.razorpaySignature()
            );

            if (!isValid) {
                throw new PaymentVerificationException("Payment signature verification failed");
            }

            JSONObject paymentDetails = razorpayService.fetchPaymentDetails(request.razorpayPaymentId());
            validateVerifiedPayment(order, request, paymentDetails);

            String paymentStatus = paymentDetails.optString("status", "").toLowerCase();
            if ("authorized".equals(paymentStatus)) {
                razorpayService.capturePayment(request.razorpayPaymentId(), toPaise(order.getTotal()));
                paymentStatus = "captured";
            }

            if (!"captured".equals(paymentStatus)) {
                throw new PaymentVerificationException("Payment was not captured successfully");
            }

            Instant verifiedAt = Instant.now();
            order.setRazorpayPaymentId(request.razorpayPaymentId());
            order.setRazorpaySignature(request.razorpaySignature());
            order.setPaymentVerifiedAt(verifiedAt);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);

            Order finalizedOrder = orderService.finalizeOrderAfterSuccessfulPayment(userId, order.getId());
            finalizedOrder.setRazorpayPaymentId(request.razorpayPaymentId());
            finalizedOrder.setRazorpaySignature(request.razorpaySignature());
            finalizedOrder.setPaymentVerifiedAt(verifiedAt);
            finalizedOrder.setUpdatedAt(Instant.now());
            orderRepository.save(finalizedOrder);

            return new PaymentVerifyResponse(
                    true,
                    "Payment verified successfully",
                    request.razorpayPaymentId(),
                    finalizedOrder.getOrderNumber(),
                    PaymentStatus.COMPLETED.name()
            );

        } catch (PaymentVerificationException e) {
            order.setPaymentStatus(PaymentStatus.FAILED);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
            throw e;
        } catch (Exception e) {
            order.setPaymentStatus(PaymentStatus.FAILED);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
            throw new PaymentFailedException("Payment verification failed: " + e.getMessage(), e);
        }
    }

    /**
     * Records payment failure (called by frontend when user cancels or payment fails)
     * @param userId User ID from authentication principal
     * @param orderId Order ID
     */
    public void handlePaymentFailure(Long userId, Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        if (!order.getUser().getId().equals(userId)) {
            throw new PaymentFailedException("Unauthorized: Cannot handle payment failure for someone else's order");
        }

        order.setPaymentStatus(PaymentStatus.FAILED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
    }

    private void validateVerifiedPayment(Order order, PaymentVerifyRequest request, JSONObject paymentDetails) {
        String razorpayOrderId = paymentDetails.optString("order_id", "");
        if (!request.razorpayOrderId().equals(razorpayOrderId)) {
            throw new PaymentVerificationException("Payment order mismatch detected");
        }

        String currency = paymentDetails.optString("currency", "");
        if (!"INR".equalsIgnoreCase(currency)) {
            throw new PaymentVerificationException("Unsupported payment currency returned by gateway");
        }

        long paidAmount = paymentDetails.optLong("amount", -1L);
        long expectedAmount = toPaise(order.getTotal());
        if (paidAmount != expectedAmount) {
            throw new PaymentVerificationException("Payment amount mismatch detected");
        }
    }

    private long toPaise(BigDecimal amount) {
        return amount.multiply(BigDecimal.valueOf(100)).longValue();
    }
}
