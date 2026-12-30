# DairyFarm API walkthrough

Start the service using [README.md](README.md) and open [Swagger UI](http://localhost:8080/swagger-ui/index.html). Expand an operation, choose **Try it out**, supply the body or parameters and click **Execute**. Use the IDs returned by your server. The numbers below are examples. Use today's date in Asia/Kolkata wherever an example says TODAY. Use a date 14 days later for END. Replace those words before sending JSON.

## 1. Accounts and security

1. Check the startup admin with `POST /api/auth/login`. Enter the configured email and password. Expect role `ROLE_ADMIN` and a token. Use the local launcher's `-ShowAdmin` option if you used generated credentials. Restarting the server should leave the same login working.
2. Register a customer at `POST /api/auth/register` without a token.

```json
{
  "fullName": "Riya Sharma",
  "mobileNumber": "9876543210",
  "email": "riya@example.com",
  "password": "DairyExample123!",
  "confirmPassword": "DairyExample123!"
}
```

3. Verify `ROLE_USER` and no password in the response. Repeat the same registration for 409. Change the email and add `"role":"ROLE_ADMIN"` for 400. Try mismatched passwords and a malformed phone number for 400. There is no admin registration operation.
4. Login with `{"email":"riya@example.com","password":"DairyExample123!"}`. Copy the token value. In **Authorize**, paste the token without a Bearer prefix. Log out in the same dialog to switch tokens. Separate private browser sessions also work.
5. With the customer token, `GET /api/users/profile` should return the customer. `GET /api/admin/dashboard` and `POST /api/admin/products` should return 403. With no token the profile returns 401. With the admin token a customer cart should return 403.

### Password reset by email

1. Configure Spring Boot Mail as documented in the README and use a test account with a mailbox you control. These three endpoints do not require a bearer token.
2. Send `POST /api/auth/forgot-password` with `{"email":"YOUR_TEST_EMAIL"}`. Expect 202 for either a registered or unknown address, or 503 when email delivery is disabled. Duplicate requests within one minute are suppressed.
3. In the message, the value following `#token=` is valid for ten minutes. Send `POST /api/auth/verify-reset-link` with `{"token":"YOUR_EMAIL_TOKEN"}`. Expect the verified address. Checking a link does not consume it.
4. Send `POST /api/auth/reset-password` with the following body, replacing the placeholders.

```json
{
  "email": "YOUR_TEST_EMAIL",
  "token": "YOUR_EMAIL_TOKEN",
  "newPassword": "FreshExample456!",
  "confirmPassword": "FreshExample456!"
}
```

5. Expect HTTP 204. Reusing the token or submitting another account's address returns 400. A previous login token returns 401 on protected endpoints. Sign in with the new password.

## 2. Products, stock and batches

1. With no token, use `GET /api/categories` to find Milk. Browse `GET /api/products`, `/api/products/available`, `/api/products/category/{categoryId}` and `/api/products/search?name=milk&minPrice=40&maxPrice=100&page=0&size=10`.
2. With the admin token, create a product using `POST /api/admin/products`. Choose a unique product name and the correct category ID.

```json
{
  "productName": "Farm Fresh Milk",
  "description": "One litre pouch",
  "categoryId": 1,
  "price": 52.00,
  "stockQuantity": 10,
  "unit": "litre",
  "available": true,
  "expiryDate": "END"
}
```

3. Send PATCH requests to `/api/admin/products/{id}/price` with `{"price":55}`, `/stock` with `{"stockQuantity":8}`, then `/availability` with `{"available":false}`. Add stock with `{"addQuantity":3,"expiryDate":"END"}`. Availability should remain false. A negative price or negative stock must fail.
4. With the customer token try `POST /api/cart/add` with `{"productId":1,"quantity":2}` using the disabled product's ID. Expect 400. Re-enable the product as admin.
5. Receive stock with `POST /api/admin/products/{id}/batches` and `{"quantity":2,"manufacturingDate":"TODAY","expiryDate":"END"}`. Use past manufacturing and expiry dates to check rejection. Inspect batches with GET on the same path. To correct an unused batch, PATCH `/api/admin/products/{id}/batches/{batchId}` with both dates. Already expired or allocated batches reject edits. Inspect `/api/admin/products/expired` and `/api/admin/products/low-stock`. The automated expiry test also simulates stored batches aging past expiry.

## 3. Address, cart and order

1. As the customer, use `POST /api/addresses` and save the returned addressId.

```json
{
  "fullName": "Riya Sharma",
  "phoneNumber": "9876543210",
  "houseNumber": "5",
  "street": "Park Road",
  "city": "Pune",
  "state": "Maharashtra",
  "pincode": "411001",
  "defaultAddress": true
}
```

2. Add an available product with `POST /api/cart/add`. Use `GET /api/cart` to read the itemId. Set a quantity using `PUT /api/cart/{itemId}` with `{"quantity":2}`. Verify the total and record the original product stock.
3. Send `POST /api/orders/place` with `{"addressId":1,"paymentMethod":"CASH_ON_DELIVERY","deliverySlot":"MORNING"}`. Include a future `expectedDeliveryDate` if the slot has already started today (Asia/Kolkata). Expect PLACED with PENDING payment, reduced stock, and an empty cart. Check `GET /api/orders/my-orders` and `GET /api/orders/{id}/track`.
4. Update the product price as admin. Verify the order still shows the original price. Register and sign in as a second customer. Opening, cancelling or downloading the first customer's order must return 404.
5. Switch back to the owner. Use `PATCH /api/orders/{id}/cancel`. Confirm the quantity returns to its original value. A repeat cancellation must return 400 without adding stock again. In the automated concurrency test two independent requests compete for a single unit.

## 4. Delivery and cash collection

1. Place another COD order. Use the admin token for `GET /api/admin/orders` and `PATCH /api/admin/orders/{id}/status` with `{"orderStatus":"CONFIRMED"}`, then `{"orderStatus":"PACKED"}`. A direct jump to DELIVERED should fail. Customers cannot cancel after packing.
2. Use `POST /api/admin/deliveries` with `{"orderId":2,"deliveryPersonName":"Dinesh","deliveryPersonPhone":"9876543210"}`. Save the deliveryId. Send `PATCH /api/admin/deliveries/{id}/status` with `{"deliveryStatus":"OUT_FOR_DELIVERY"}`.
3. After collecting cash, call `PATCH /api/admin/orders/{id}/confirm-cod` with the **order** ID. Mark the **delivery** DELIVERED using its status endpoint. Verify order tracking, payment history and the PDF invoice as the owner.
4. Try `POST /api/reviews` with `{"productId":1,"rating":5,"comment":"Fresh milk"}`. Only a delivered purchase qualifies. A duplicate should return 409. View ratings at `GET /api/reviews/product/{productId}` and update or delete the review as its owner.

## Razorpay.me verification

Use an isolated local database and synthetic references for this walkthrough. The public Razorpay.me link accepts real money. Keep the link closed for tests.

1. Call `POST /api/orders/preview` before placing a cart order. Select a future slot and add an ISO `expectedDeliveryDate` to the example. Place a cart order with `{"addressId":1,"paymentMethod":"RAZORPAY_LINK","deliverySlot":"MORNING"}`. Save the numeric order ID, full order number and final amount. Expect `PENDING_PAYMENT` with payment `PENDING`.
2. As the owner, send `POST /api/payments/razorpay-me/{id}/reference` with `{"reference":"612345678901"}`. Check that payment history shows `UNDER_VERIFICATION`, empty paid time and no verified transaction ID. Expect 409 for another submission or reuse on a different order. A second customer gets 404. To include a screenshot, use the multipart `/receipt` route instead of `/reference`. Only an admin can fetch `GET /api/admin/payments/{paymentId}/screenshot`.
3. With the admin token, find the claim in `GET /api/admin/payments`. On live orders, use the captured, unrefunded transaction in the live Razorpay dashboard as the source for every field. For this local test use the saved order number, exact total, a synthetic payment ID and matching UTR. Send `POST /api/admin/orders/{id}/razorpay-me/verify`.

```json
{
  "amount": 52.00,
  "orderNumber": "DF-replace-with-the-full-order-number",
  "transactionId": "pay_AbCdEf12345678",
  "utr": "612345678901",
  "captured": true
}
```

4. Try mismatched amount, order note or UTR first. Expect 400 and no change. A customer receives 403. Correct values give `PAID` and `CONFIRMED`. Replay gets 409. If the original reference was the payment ID, omit `utr` and match that exact ID.
5. On a separate pending claim test `POST /api/admin/orders/{id}/razorpay-me/reject` with `{"reason":"No matching payment found"}`. Expect `REJECTED`, cancellation and a single stock release.
6. Cancel the verified order. Expect `REFUND_PENDING`. For a completed dashboard refund use `POST /api/admin/orders/{id}/razorpay-me/refund` with `{"amount":52,"transactionId":"pay_AbCdEf12345678","refundId":"rfnd_AbCdEf12345678"}`. Expect `REFUNDED`.

## 5. Razorpay Checkout test-mode payments

1. Without keys, try online checkout with `paymentMethod` set to UPI. Expect 503 and an unchanged cart. COD remains available.
2. With test credentials set and automatic capture enabled, add products and check out using UPI, CREDIT_CARD, DEBIT_CARD or NET_BANKING. Expect PENDING_PAYMENT. Use `POST /api/payments/create` with `{"orderId":3}` twice. Both responses should refer to the same gateway order.
3. Complete payment using [Razorpay's test Checkout](https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/integration-steps/). Swagger cannot enter card details or create a valid payment signature. Use the returned public key, gateway order ID and paise amount. Supply the callback fields to `POST /api/payments/verify`.

```json
{
  "orderId": 3,
  "razorpayOrderId": "order_fromCheckout",
  "razorpayPaymentId": "pay_fromCheckout",
  "razorpaySignature": "replace-with-64-hex-characters-from-checkout"
}
```

4. A valid signature plus a matching captured payment should move the order to PLACED. Replaying the same callback should leave one payment. Check `GET /api/payments/history` and `GET /api/admin/payments`. A changed signature must fail. Configure the signed webhook as described in the README.
5. Cancel a paid, unpacked order and inspect REFUND_PENDING. As admin call `POST /api/admin/orders/{id}/refund` to initiate or refresh its refund. Unpaid online orders expire automatically. A late capture must be held for refund. Automated tests use mocked gateway responses for these cases.

## 6. Milk subscriptions

1. With the customer token and an active Milk product, use `POST /api/subscriptions`.

```json
{
  "addressId": 1,
  "productId": 1,
  "quantity": 2,
  "subscriptionType": "DAILY",
  "startDate": "TODAY",
  "endDate": "END",
  "deliverySlot": "EVENING"
}
```

2. Inspect `GET /api/subscriptions/my-subscriptions`. Try ALTERNATE_DAY or WEEKLY, or CUSTOM with `"deliveryDays":["MONDAY","FRIDAY"]`. Omit deliveryDays for the other types.
3. Use PATCH on `/api/subscriptions/{id}/pause`, then `/resume`. Skip an unprocessed date via `/skip` with `{"deliveryDate":"YYYY-MM-DD"}`. Extend via `/renew` with `{"endDate":"YYYY-MM-DD"}` later than the current end. Cancel via `/cancel`. Admins can manage subscriptions at the corresponding `/api/admin/subscriptions` routes.
4. To observe automatic ordering locally, set `SUBSCRIPTION_CRON` to `*/15 * * * * *` and restart. Use a fresh active plan due today. Wait two runs and check order history for exactly one COD order for that plan and date. Reset the cron afterward.

## 7. Coupons, wishlist, notifications and reports

- As admin create `POST /api/admin/coupons` with `{"code":"MILK10","discountType":"PERCENTAGE","discountValue":10,"minimumOrderAmount":50,"expiryDate":"END","usageLimit":1}`. Add `"couponCode":"MILK10"` to a qualifying order. Check the discount and try the same coupon again. FIXED discounts are rupee amounts.
- Customers use POST and DELETE on `/api/wishlist/{productId}` and GET on `/api/wishlist`. View `/api/notifications` and PATCH `/api/notifications/{id}/read`. Inventory alerts have the same operations under `/api/admin/notifications`.
- Record `POST /api/admin/production` with `{"productionDate":"TODAY","cowMilkLitres":20,"buffaloMilkLitres":12,"wastedLitres":1}`. GET the same route with optional start and end dates. Expect 31 net litres.
- Check `/api/admin/dashboard`, `/api/admin/users`, `/api/admin/reports/sales` and `/api/admin/reports/revenue`. The sales endpoint accepts an optional date. Confirm collected cash appears in the totals.
