# Backend Payment Services Documentation

## Overview

The payment infrastructure consists of three main services orchestrating the complete payment lifecycle:
- **RazorpayService**: Handles Razorpay API integration
- **EmailService**: Manages transactional email notifications
- **PaymentService**: Orchestrates business logic and authorization

---

## 1. RazorpayService

**Location:** `backend/src/main/java/com/saijyothi/bookstore/service/RazorpayService.java`

### Purpose
Primary interface with Razorpay payment gateway. Manages order creation, payment verification, and transaction details.

### Key Methods

#### `createOrder(orderId, amount, email, phone)`
Creates a Razorpay order for payment processing.

**Parameters:**
- `orderId` (String): Database order ID
- `amount` (BigDecimal): Total order amount in INR
- `email` (String): Customer email
- `phone` (String): Customer phone

**Returns:** JSONObject with Razorpay order details
```json
{
  "id": "order_xxxxxxxxx",
  "amount": 50000,
  "currency": "INR",
  "status": "created"
}
```

**Example:**
```java
JSONObject order = razorpayService.createOrder("123", BigDecimal.valueOf(500), 
                                               "user@example.com", "9876543210");
String razorpayOrderId = order.getString("id");
```

---

#### `verifyPaymentSignature(razorpayOrderId, paymentId, signature)`
Verifies payment signature using HMAC-SHA256 algorithm.

**Parameters:**
- `razorpayOrderId` (String): Razorpay order ID returned to frontend
- `paymentId` (String): Razorpay payment ID from checkout
- `signature` (String): Razorpay signature from checkout

**Returns:** Boolean (true if valid, false if invalid)

**Security Note:** This is critical for security. Always verify on the backend.

**Example:**
```java
boolean isValid = razorpayService.verifyPaymentSignature(
    "order_xxxxxxxxx",
    "pay_yyyyyyyyy",
    "xxxxxxxxxxxx"
);
if (!isValid) {
    throw new PaymentVerificationException("Invalid signature");
}
```

---

#### `fetchPaymentDetails(paymentId)`
Fetches complete payment details from Razorpay API.

**Parameters:**
- `paymentId` (String): Razorpay payment ID

**Returns:** JSONObject with payment details
```json
{
  "id": "pay_xxxxxxxxx",
  "status": "captured",
  "amount": 50000,
  "currency": "INR",
  "method": "card",
  "email": "user@example.com"
}
```

**Example:**
```java
JSONObject paymentDetails = razorpayService.fetchPaymentDetails("pay_xxxxxxxxx");
String status = paymentDetails.getString("status"); // "captured" = successful
```

---

#### `capturePayment(paymentId, amount)`
Captures a previously authorized payment.

**Parameters:**
- `paymentId` (String): Razorpay payment ID
- `amount` (BigDecimal): Amount to capture (in INR)

**Returns:** JSONObject with capture confirmation

**Example:**
```java
JSONObject captured = razorpayService.capturePayment("pay_xxxxxxxxx", 
                                                      BigDecimal.valueOf(500));
```

---

#### `refundPayment(paymentId, amount)`
Issues a refund for a payment (full or partial).

**Parameters:**
- `paymentId` (String): Razorpay payment ID to refund
- `amount` (BigDecimal): Refund amount (null = full refund, specific amount = partial)

**Returns:** JSONObject with refund confirmation

**Example:**
```java
// Full refund
JSONObject refund = razorpayService.refundPayment("pay_xxxxxxxxx", null);

// Partial refund (50% back)
JSONObject partialRefund = razorpayService.refundPayment(
    "pay_xxxxxxxxx", 
    BigDecimal.valueOf(250)
);
```

---

### Configuration

**Properties Required:**
```properties
razorpay.key.id=rzp_test_YOUR_KEY_ID
razorpay.key.secret=YOUR_KEY_SECRET
```

**Dependency:** `razorpay-java:1.4.5`

---

## 2. EmailService

**Location:** `backend/src/main/java/com/saijyothi/bookstore/service/EmailService.java`

### Purpose
Sends transactional emails for order and payment notifications. Errors don't block payment flow (graceful failure).

### Key Methods

#### `sendOrderConfirmation(order, customer)`
Sends order confirmation email.

**Example:**
```java
emailService.sendOrderConfirmation(order, appUser);
```

**Email Template:**
```
Subject: Order Confirmation - Order #ORD-123456
Body:
- Order number and date
- Items list with quantities and prices
- Subtotal, shipping, tax, total
- Delivery address
- Order tracking link
```

---

#### `sendPaymentReceipt(order, paymentId)`
Sends payment receipt after successful payment.

**Example:**
```java
emailService.sendPaymentReceipt(order, "pay_xxxxxxxxx");
```

**Email Template:**
```
Subject: Payment Receipt - Order #ORD-123456
Body:
- Order number
- Payment method used
- Transaction ID (Razorpay payment ID)
- Amount paid
- Date and time
- Invoice link
```

---

#### `sendShippingNotification(order, trackingCode, carrier)`
Sends shipping notification with tracking details.

**Example:**
```java
emailService.sendShippingNotification(order, "TRACK123456", "DHL");
```

**Email Template:**
```
Subject: Your order is on the way! - Tracking #TRACK123456
Body:
- Tracking number and link
- Carrier name with tracking website
- Expected delivery date
- Items being shipped
```

---

#### `sendDeliveryConfirmation(order)`
Sends delivery confirmation email.

**Example:**
```java
emailService.sendDeliveryConfirmation(order);
```

**Email Template:**
```
Subject: Order Delivered - Order #ORD-123456
Body:
- Delivery date and time
- Delivery address
- Signature confirmation (if applicable)
- Return policy link
```

---

#### `sendRefundNotification(order, refundAmount)`
Sends refund notification email.

**Example:**
```java
emailService.sendRefundNotification(order, BigDecimal.valueOf(500));
```

**Email Template:**
```
Subject: Refund Processed - Order #ORD-123456
Body:
- Refund amount
- Reason for refund
- Original payment method
- Processing timeline (2-5 business days)
- Support contact if issues
```

---

### Configuration

**Properties Required:**
```properties
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=your-email@gmail.com
spring.mail.password=app-specific-password
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true
spring.mail.from=noreply@saijyothi.com
```

**Dependency:** `spring-boot-starter-mail`

**Error Handling:**
- Email failures are logged but don't block payment flow
- Users still get order success even if email fails
- Logs show email status for debugging

---

## 3. PaymentService

**Location:** `backend/src/main/java/com/saijyothi/bookstore/service/PaymentService.java`

### Purpose
Orchestrates complete payment flow. Coordinates with Razorpay and Email services, manages order status, and enforces authorization.

### Key Methods

#### `initiatePayment(userId, request)`
Initiates payment by creating Razorpay order.

**Request Parameters:**
```java
public record PaymentInitiateRequest(
    @NotNull Long orderId,
    @NotBlank String orderNumber
) {}
```

**Response Parameters:**
```java
public record PaymentInitiateResponse(
    Long orderId,
    String razorpayOrderId,
    String razorpayKeyId,
    BigDecimal amount,
    String currency,
    String customerEmail,
    String customerName,
    String orderNumber
) {}
```

**Flow:**
1. Verify user owns the order
2. Create Razorpay order for the amount
3. Update Order entity with Razorpay order ID
4. Set order payment status to INITIATED
5. Return response for frontend checkout

**Example:**
```java
PaymentInitiateRequest req = new PaymentInitiateRequest(123L, "ORD-123456");
PaymentInitiateResponse response = paymentService.initiatePayment(userId, req);
// Response contains razorpayOrderId for checkout modal
```

**Error Scenarios:**
- Order not found → OrderNotFoundException
- User doesn't own order → PaymentVerificationException
- Razorpay API error → PaymentFailedException

---

#### `verifyPayment(userId, request)`
Verifies payment and updates order status.

**Request Parameters:**
```java
public record PaymentVerifyRequest(
    @NotNull Long orderId,
    @NotBlank String razorpayOrderId,
    @NotBlank String razorpayPaymentId,
    @NotBlank String razorpaySignature
) {}
```

**Response Parameters:**
```java
public record PaymentVerifyResponse(
    boolean success,
    String message,
    String paymentId,
    String orderNumber,
    String paymentStatus
) {}
```

**Flow:**
1. Verify user owns the order
2. Verify Razorpay signature using HMAC-SHA256
3. Fetch payment details from Razorpay to confirm capture
4. Update Order entity:
   - Set payment status to COMPLETED
   - Store Razorpay payment ID
   - Store Razorpay signature
   - Set paymentVerifiedAt timestamp
5. Send payment receipt email
6. Send order confirmation email
7. Return success response

**Example:**
```java
PaymentVerifyRequest req = new PaymentVerifyRequest(
    123L,
    "order_xxxxx",
    "pay_yyyyy",
    "signature_zzzzz"
);
PaymentVerifyResponse response = paymentService.verifyPayment(userId, req);
if (response.success()) {
    // Payment verified, order is paid
}
```

**Error Scenarios:**
- Invalid signature → PaymentVerificationException (400)
- Payment not captured → PaymentVerificationException (400)
- Order not found → OrderNotFoundException (404)
- User doesn't own order → PaymentVerificationException (403)

---

#### `handlePaymentFailure(userId, orderId)`
Handles payment failure scenarios.

**Flow:**
1. Verify user owns the order
2. Update Order payment status to FAILED
3. Log failure for debugging

**Example:**
```java
paymentService.handlePaymentFailure(userId, orderId);
// User can retry checkout
```

---

### Order Status Mapping

Payment flow updates Order.paymentStatus:

| Status | Meaning | Next Action |
|--------|---------|----|
| `PENDING` | Order created, not started payment | User selects payment method |
| `INITIATED` | Razorpay order created, modal open | User completes payment in checkout |
| `COMPLETED` | Payment verified successfully | Send receipt, prepare shipment |
| `FAILED` | Payment failed or invalid signature | Retry from checkout |
| `CANCELLED` | User closed checkout modal | Retry from checkout |

---

### Security Considerations

1. **User Verification:** All endpoints verify `userId` matches `Order.userId`
2. **Signature Verification:** HMAC-SHA256 prevents tampering
3. **Backend Verification:** Never trust frontend payment status
4. **Timestamp Tracking:** `paymentVerifiedAt` records exact verification time

---

### Database Updates

Payment process updates the `orders` table:

```sql
UPDATE orders SET
    payment_status = 'COMPLETED',
    razorpay_order_id = 'order_xxxxx',
    razorpay_payment_id = 'pay_yyyyy',
    razorpay_signature = 'sig_zzzzz',
    payment_verified_at = NOW(),
    updated_at = NOW()
WHERE id = ?;
```

---

## 4. Exception Handling

### PaymentFailedException
**Use Case:** Payment processing failed at Razorpay
**HTTP Status:** 402 PAYMENT_REQUIRED
**Example:**
```java
throw new PaymentFailedException("Payment creation failed");
```

### PaymentVerificationException
**Use Case:** Signature verification failed or security check failed
**HTTP Status:** 400 BAD_REQUEST
**Example:**
```java
throw new PaymentVerificationException("Invalid payment signature");
```

---

## 5. Controller Integration

### PaymentController
**Location:** `backend/src/main/java/com/saijyothi/bookstore/controller/PaymentController.java`

#### Endpoints

**POST /api/payments/initiate**
- Requires: JWT token, Order ID, Order Number
- Returns: Razorpay checkout details
- Status: 200 OK or 402 PAYMENT_REQUIRED

**POST /api/payments/verify**
- Requires: JWT token, Razorpay payment details
- Returns: Payment verification confirmation
- Status: 200 OK or 400 BAD_REQUEST

---

## 6. Testing

### Unit Tests

Test payment signature verification:
```java
@Test
public void testPaymentSignatureVerification() {
    boolean result = razorpayService.verifyPaymentSignature(
        "order_test",
        "pay_test", 
        "valid_signature"
    );
    assertTrue(result);
}
```

### Integration Tests

Test complete payment flow:
```java
@Test
@Transactional
public void testCompletePaymentFlow() {
    // 1. Create order
    // 2. Initiate payment
    PageResponse<PaymentInitiateResponse> response = 
        paymentService.initiatePayment(userId, request);
    
    // 3. Verify payment
    PaymentVerifyResponse verifyResponse = 
        paymentService.verifyPayment(userId, verifyRequest);
    
    assertTrue(verifyResponse.success());
}
```

### Manual Testing

See [PAYMENT_SETUP.md](./PAYMENT_SETUP.md) for test cards and scenarios.

---

## 7. Monitoring & Debugging

### Logs to Watch

```
INFO: Payment initiated for order: 123 with Razorpay order ID: order_xxxxx
INFO: Payment verified successfully for order: 123
WARNING: Invalid payment signature for order: 123
ERROR: Payment creation failed for order: 123
```

### Database Queries

Check order payment status:
```sql
SELECT id, order_number, payment_status, razorpay_payment_id, 
       payment_verified_at, updated_at
FROM orders
WHERE payment_status IN ('INITIATED', 'COMPLETED', 'FAILED')
ORDER BY updated_at DESC;
```

---

## 8. Deployment Checklist

- [ ] Set production Razorpay keys
- [ ] Configure production SMTP credentials
- [ ] Enable HTTPS for all payment endpoints
- [ ] Set up monitoring for payment failures
- [ ] Configure alerts for signature verification failures
- [ ] Test refund flow
- [ ] Document rollback procedures
- [ ] Set up payment audit logging
- [ ] Configure notification recipients for payment alerts

---

## 9. Future Enhancements

- Partial refunds UI
- Subscription/recurring payments
- Multiple payment methods (UPI, Net Banking)
- Payment webhooks from Razorpay
- Payment analytics dashboard
- Fraud detection integration
