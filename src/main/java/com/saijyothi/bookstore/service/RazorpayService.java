package com.saijyothi.bookstore.service;

import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.saijyothi.bookstore.exception.PaymentFailedException;
import com.saijyothi.bookstore.exception.PaymentVerificationException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RazorpayService {

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    private RazorpayClient razorpayClient;

    public void initializeRazorpay() {
        if (razorpayClient == null) {
            try {
                razorpayClient = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
            } catch (RazorpayException e) {
                throw new PaymentFailedException("Failed to initialize Razorpay client", e);
            }
        }
    }

    /**
     * Creates a Razorpay order for the given amount
     * @param orderId Internal order ID
     * @param amount Amount in rupees
     * @param email Customer email
     * @param phone Customer phone
     * @return Razorpay Order JSON response
     */
    public JSONObject createOrder(Long orderId, BigDecimal amount, String email, String phone) {
        try {
            initializeRazorpay();

            // Amount should be in paise (multiply by 100)
            long amountInPaise = amount.multiply(BigDecimal.valueOf(100)).longValue();

            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", String.valueOf(orderId));
            orderRequest.put("notes", new JSONObject()
                    .put("order_id", orderId)
                    .put("email", email)
                    .put("phone", phone));

            com.razorpay.Order order = razorpayClient.orders.create(orderRequest);
            return order.toJson();
        } catch (RazorpayException e) {
            throw new PaymentFailedException("Failed to create Razorpay order: " + e.getMessage(), e);
        }
    }

    /**
     * Verifies the payment signature returned from Razorpay
     * This ensures the payment response is authentic and not tampered
     * @param orderId Razorpay Order ID
     * @param paymentId Razorpay Payment ID
     * @param signature Signature from Razorpay
     * @return true if signature is valid
     */
    public boolean verifyPaymentSignature(String orderId, String paymentId, String signature) {
        try {
            String payload = orderId + "|" + paymentId;
            String expectedSignature = generateSignature(payload, razorpayKeySecret);
            
            if (!expectedSignature.equals(signature)) {
                throw new PaymentVerificationException(
                        "Payment signature verification failed. This payment may be fraudulent.");
            }
            return true;
        } catch (Exception e) {
            throw new PaymentVerificationException("Error verifying payment signature: " + e.getMessage(), e);
        }
    }

    /**
     * Fetches payment details from Razorpay
     * @param paymentId Razorpay Payment ID
     * @return Payment details as JSON
     */
    public JSONObject fetchPaymentDetails(String paymentId) {
        try {
            initializeRazorpay();
            com.razorpay.Payment payment = razorpayClient.payments.fetch(paymentId);
            return payment.toJson();
        } catch (RazorpayException e) {
            throw new PaymentFailedException("Failed to fetch payment details: " + e.getMessage(), e);
        }
    }

    /**
     * Captures a payment (authorized but not captured)
     * @param paymentId Razorpay Payment ID
     * @param amount Amount to capture in paise
     * @return Captured payment details
     */
    public JSONObject capturePayment(String paymentId, long amount) {
        try {
            initializeRazorpay();
            JSONObject captureRequest = new JSONObject();
            captureRequest.put("amount", amount);
            com.razorpay.Payment payment = razorpayClient.payments.capture(paymentId, captureRequest);
            return payment.toJson();
        } catch (RazorpayException e) {
            throw new PaymentFailedException("Failed to capture payment: " + e.getMessage(), e);
        }
    }

    /**
     * Refunds a payment
     * @param paymentId Razorpay Payment ID
     * @param amount Amount to refund in paise (null for full refund)
     * @return Refund details
     */
    public JSONObject refundPayment(String paymentId, Long amount) {
        try {
            initializeRazorpay();
            JSONObject refundRequest = new JSONObject();
            if (amount != null) {
                refundRequest.put("amount", amount);
            }
            com.razorpay.Refund refund = razorpayClient.payments.refund(paymentId, refundRequest);
            return refund.toJson();
        } catch (RazorpayException e) {
            throw new PaymentFailedException("Failed to refund payment: " + e.getMessage(), e);
        }
    }

    /**
     * Generates SHA256 signature for payment verification
     * @param payload Data to sign
     * @param key Secret key
     * @return HEX encoded signature
     */
    private String generateSignature(String payload, String key) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKey = new SecretKeySpec(key.getBytes(), "HmacSHA256");
        mac.init(secretKey);
        byte[] signatureBytes = mac.doFinal(payload.getBytes());
        return bytesToHex(signatureBytes);
    }

    /**
     * Converts bytes to hexadecimal string
     */
    private String bytesToHex(byte[] bytes) {
        StringBuilder hexString = new StringBuilder();
        for (byte b : bytes) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }
}
