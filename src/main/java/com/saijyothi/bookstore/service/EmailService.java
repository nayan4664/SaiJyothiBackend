package com.saijyothi.bookstore.service;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger logger = Logger.getLogger(EmailService.class.getName());

    private final JavaMailSender mailSender;

    @Value("${spring.mail.from:noreply@saijyothi.com}")
    private String fromEmail;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    /**
     * Sends order confirmation email to customer
     */
    public void sendOrderConfirmation(String customerEmail, String customerName, String orderId, 
                                     String totalAmount, String estimatedDelivery) {
        try {
            String subject = "Order Confirmation - Order #" + orderId;
            String body = buildOrderConfirmationEmail(customerName, orderId, totalAmount, estimatedDelivery);
            sendEmail(customerEmail, subject, body);
            logger.info("Order confirmation email sent to: " + customerEmail);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to send order confirmation email to: " + customerEmail, e);
        }
    }

    /**
     * Sends payment receipt email to customer
     */
    public void sendPaymentReceipt(String customerEmail, String customerName, String orderId, 
                                  String amount, String paymentId, String paymentMethod) {
        try {
            String subject = "Payment Receipt - Order #" + orderId;
            String body = buildPaymentReceiptEmail(customerName, orderId, amount, paymentId, paymentMethod);
            sendEmail(customerEmail, subject, body);
            logger.info("Payment receipt email sent to: " + customerEmail);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to send payment receipt email to: " + customerEmail, e);
        }
    }

    /**
     * Sends order shipped notification
     */
    public void sendShippingNotification(String customerEmail, String customerName, String orderId, 
                                        String trackingCode, String carrier) {
        try {
            String subject = "Your Order Has Been Shipped - Order #" + orderId;
            String body = buildShippingNotificationEmail(customerName, orderId, trackingCode, carrier);
            sendEmail(customerEmail, subject, body);
            logger.info("Shipping notification email sent to: " + customerEmail);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to send shipping notification email to: " + customerEmail, e);
        }
    }

    /**
     * Sends order delivery confirmation email
     */
    public void sendDeliveryConfirmation(String customerEmail, String customerName, String orderId) {
        try {
            String subject = "Order Delivered - Order #" + orderId;
            String body = buildDeliveryConfirmationEmail(customerName, orderId);
            sendEmail(customerEmail, subject, body);
            logger.info("Delivery confirmation email sent to: " + customerEmail);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to send delivery confirmation email to: " + customerEmail, e);
        }
    }

    /**
     * Sends refund notification email
     */
    public void sendRefundNotification(String customerEmail, String customerName, String orderId, String refundAmount) {
        try {
            String subject = "Refund Processed - Order #" + orderId;
            String body = buildRefundNotificationEmail(customerName, orderId, refundAmount);
            sendEmail(customerEmail, subject, body);
            logger.info("Refund notification email sent to: " + customerEmail);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to send refund notification email to: " + customerEmail, e);
        }
    }

    // Helper methods to build email content
    private String buildOrderConfirmationEmail(String name, String orderId, String amount, String deliveryDate) {
        return "Dear " + name + ",\n\n" +
                "Thank you for your order! We're excited to get your books to you.\n\n" +
                "Order Details:\n" +
                "Order ID: " + orderId + "\n" +
                "Total Amount: ₹" + amount + "\n" +
                "Estimated Delivery: " + deliveryDate + "\n\n" +
                "Your order will be processed within 24 hours. You'll receive a shipping notification with tracking details soon.\n\n" +
                "If you have any questions, contact us at support@saijyothi.com or call +91 9923693506\n\n" +
                "Happy Reading!\n" +
                "Sai Jyothi Publication";
    }

    private String buildPaymentReceiptEmail(String name, String orderId, String amount, 
                                           String paymentId, String paymentMethod) {
        return "Dear " + name + ",\n\n" +
                "Your payment has been successfully received!\n\n" +
                "Payment Details:\n" +
                "Order ID: " + orderId + "\n" +
                "Amount: ₹" + amount + "\n" +
                "Payment Method: " + paymentMethod + "\n" +
                "Transaction ID: " + paymentId + "\n\n" +
                "Your books will be shipped soon. You will receive a shipping notification shortly.\n\n" +
                "Thank you for shopping with us!\n" +
                "Sai Jyothi Publication";
    }

    private String buildShippingNotificationEmail(String name, String orderId, String trackingCode, String carrier) {
        return "Dear " + name + ",\n\n" +
                "Great news! Your order has been shipped.\n\n" +
                "Shipping Details:\n" +
                "Order ID: " + orderId + "\n" +
                "Tracking Code: " + trackingCode + "\n" +
                "Carrier: " + carrier + "\n\n" +
                "You can track your shipment using the tracking code above.\n\n" +
                "Thank you for shopping with us!\n" +
                "Sai Jyothi Publication";
    }

    private String buildDeliveryConfirmationEmail(String name, String orderId) {
        return "Dear " + name + ",\n\n" +
                "Your order has been delivered!\n\n" +
                "Order ID: " + orderId + "\n\n" +
                "We hope you enjoy the books. Please let us know your feedback!\n\n" +
                "Happy Reading!\n" +
                "Sai Jyothi Publication";
    }

    private String buildRefundNotificationEmail(String name, String orderId, String refundAmount) {
        return "Dear " + name + ",\n\n" +
                "Your refund has been processed successfully.\n\n" +
                "Refund Details:\n" +
                "Order ID: " + orderId + "\n" +
                "Refund Amount: ₹" + refundAmount + "\n\n" +
                "The refund will be credited to your original payment method within 3-5 business days.\n\n" +
                "Thank you!\n" +
                "Sai Jyothi Publication";
    }

    /**
     * Generic email sender
     */
    private void sendEmail(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }
}
