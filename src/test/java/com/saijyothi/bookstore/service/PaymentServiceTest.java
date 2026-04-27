package com.saijyothi.bookstore.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.saijyothi.bookstore.dto.PaymentVerifyRequest;
import com.saijyothi.bookstore.dto.PaymentVerifyResponse;
import com.saijyothi.bookstore.entity.AppUser;
import com.saijyothi.bookstore.entity.Order;
import com.saijyothi.bookstore.exception.PaymentVerificationException;
import com.saijyothi.bookstore.repository.OrderRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RazorpayService razorpayService;

    @Mock
    private OrderService orderService;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(orderRepository, razorpayService, orderService);
        // Provide non-placeholder keys for unit tests so the service exercises the real verification path
        ReflectionTestUtils.setField(paymentService, "razorpayKeyId", "rzp_test_key_for_tests");
        ReflectionTestUtils.setField(paymentService, "razorpayKeySecret", "rzp_test_secret_for_tests");
    }

    @Test
    void verifyPaymentFinalizesOrderWhenGatewayResponseMatchesExpectedAmount() {
        Order order = buildOrder();
        JSONObject paymentDetails = new JSONObject()
                .put("order_id", "razor_order_123")
                .put("currency", "INR")
                .put("amount", 25000)
                .put("status", "captured");

        when(orderRepository.findById(11L)).thenReturn(Optional.of(order));
        when(razorpayService.verifyPaymentSignature("razor_order_123", "pay_123", "sig_123")).thenReturn(true);
        when(razorpayService.fetchPaymentDetails("pay_123")).thenReturn(paymentDetails);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderService.finalizeOrderAfterSuccessfulPayment(1L, 11L)).thenReturn(order);

        PaymentVerifyResponse response = paymentService.verifyPayment(
            1L,
            new PaymentVerifyRequest(11L, "razor_order_123", "pay_123", "sig_123"),
            false);

        verify(orderService).finalizeOrderAfterSuccessfulPayment(1L, 11L);
        assertTrue(response.success());
        assertEquals("ORD-11", response.orderNumber());
        assertEquals("COMPLETED", response.paymentStatus());
    }

    @Test
    void verifyPaymentRejectsGatewayAmountMismatchAndMarksOrderFailed() {
        Order order = buildOrder();
        JSONObject paymentDetails = new JSONObject()
                .put("order_id", "razor_order_123")
                .put("currency", "INR")
                .put("amount", 5000)
                .put("status", "captured");

        when(orderRepository.findById(11L)).thenReturn(Optional.of(order));
        when(razorpayService.verifyPaymentSignature("razor_order_123", "pay_123", "sig_123")).thenReturn(true);
        when(razorpayService.fetchPaymentDetails("pay_123")).thenReturn(paymentDetails);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThrows(
                PaymentVerificationException.class,
                () -> paymentService.verifyPayment(
                    1L,
                    new PaymentVerifyRequest(11L, "razor_order_123", "pay_123", "sig_123"),
                    false));

        assertEquals("FAILED", order.getPaymentStatus().name());
    }

    private Order buildOrder() {
        AppUser user = new AppUser();
        user.setId(1L);
        user.setEmail("nayan@example.com");
        user.setName("Nayan Dakhole");

        Order order = new Order();
        order.setId(11L);
        order.setOrderNumber("ORD-11");
        order.setUser(user);
        order.setEmail(user.getEmail());
        order.setFullName(user.getName());
        order.setPhone("9876543210");
        order.setTotal(BigDecimal.valueOf(250));
        return order;
    }
}
