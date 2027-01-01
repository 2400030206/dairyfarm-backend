# DairyFarm

Java 17 Spring Boot backend for dairy sales and scheduled milk delivery. It runs as a single Maven application on port 8080. The API uses MySQL, JWT bearer tokens, BCrypt, INR and Asia/Kolkata business dates. The project contains no frontend.

## Run on Windows

Use a JDK 17 or 21, a running MySQL 8 server, and PowerShell. The Maven wrapper downloads Maven and libraries on first use.

1. Open the project directory. Create a new schema with `database.sql` in MySQL Workbench or with the command below. For existing tables, follow the [MySQL upgrade steps](#mysql-upgrade).
2. Start DairyFarm. The launcher prompts for your MySQL password if `DB_PASSWORD` is unset.
3. In a second local terminal, display the generated admin login. Keep it private.

```powershell
Set-Location S:\DiaryPluse\dairyfarm
Get-Content .\database.sql | & 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe' -u root -p
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\Start-Local.ps1
# In a second terminal in the same folder
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\Start-Local.ps1 -ShowAdmin
```

The launcher binds to 127.0.0.1. It uses the packaged JAR and builds it when missing. Use `-Rebuild` after edits. Stop the foreground server with Ctrl+C. With `-Background` it prints the Java process ID and writes logs under `target`. Stop that specific process before running a clean build. The launcher generates a random admin password and signing secret in the Git-ignored `.env.development.xml`, encrypted with Windows DPAPI for this Windows user and machine. Retain the file for future sign-ins. It does not save the MySQL password. You can provide your own environment variables before the first start. A later change to the initial password does not reset an existing admin.

- [Swagger UI](http://localhost:8080/swagger-ui/index.html) and [OpenAPI JSON](http://localhost:8080/v3/api-docs)
- [Step-by-step API walkthrough](SWAGGER-TESTS.md)
- [Application settings](src/main/resources/application.properties) and [production overrides](src/main/resources/application-prod.properties)

## Password reset by email

Select **Forgot password?** at sign-in. If the address belongs to an account, the backend emails a link that expires in ten minutes. The link opens the reset form with the verified email, new password and confirmation. A successful reset invalidates every existing login and outstanding reset link for that account. Use at least 12 characters, an uppercase letter, a lowercase letter and a digit. The BCrypt limit is 72 UTF-8 bytes.

To enable delivery, configure these backend environment variables.

| Setting | Value |
| --- | --- |
| `RESET_FRONTEND_URL` | Trusted HTTPS origin of the storefront without a path. The local Windows launcher defaults to `http://localhost:5173`. |
| `RESET_MAIL_FROM` | Verified sender address |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | SMTP host and STARTTLS port, usually 587 |
| `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | SMTP login and provider credential, kept off the frontend |

Set the variables together and restart the backend. Without a configured mail sender, the request endpoint returns HTTP 503. Confirm outbound SMTP is supported on the hosting plan and registered addresses are controlled by their owners. On Railway, check [outbound networking](https://docs.railway.com/networking/outbound-networking) before enabling mail.

No schema migration is required for password resets. The API reuses the existing session version and ignores any legacy nullable columns. Leave those columns in place on existing databases. Never recreate the users table. The launcher's saved bootstrap credentials do not track later web password changes.

See [Swagger tests](SWAGGER-TESTS.md#password-reset-by-email) for the public endpoints.

## Run with Maven on any operating system

From the directory containing `pom.xml`, create the database with `mysql -u root -p < database.sql` in a POSIX shell or run the file in Workbench. Set the following values in the environment of the terminal or IDE. Do not put credentials in source files.

| Variable | Meaning |
| --- | --- |
| DB_USERNAME, DB_PASSWORD | MySQL account. Username defaults to root locally. |
| DB_URL | Defaults to jdbc:mysql://localhost:3306/dairyfarm_db |
| ADMIN_EMAIL, ADMIN_PASSWORD | First admin. Use a unique email and a strong password of 8 or more characters, up to 72 UTF-8 bytes. |
| JWT_SECRET | At least 32 random bytes. For example use the output of `openssl rand -base64 48`. |
| RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET | Optional backend key pair. Test keys work only outside the prod profile. |
| RAZORPAY_WEBHOOK_SECRET | Independent webhook secret required with live keys. |
| CORS_ORIGINS | Comma-separated origins. Locally permits http://localhost:3000 and http://localhost:5173. |
| SEED_SAMPLES | Defaults to `true` locally and `false` under `prod`. Set to `true` on the backend for a demonstration deployment. |

```sh
./mvnw clean compile
./mvnw test
./mvnw clean package
./mvnw spring-boot:run
# Or start the packaged application
java -jar target/dairyfarm-1.0.0.jar
```

Use `.\mvnw.cmd` in PowerShell or `mvn` with an installed Maven. The automated suite runs on isolated H2 databases in MySQL compatibility mode with local test credentials and a mocked Razorpay gateway. No real charges are made. A live MySQL startup and a Razorpay test-mode transaction are separate checks.

## Project map

All application code lives under `src/main/java/com/dairyfarm`.

| Folder | Responsibility |
| --- | --- |
| controller | HTTP mappings, Swagger summaries, validated inputs and ResponseEntity outputs |
| dto/request and dto/response | API fields and validation. Password and payment DTOs have no generated string representation. |
| service, serviceimpl | Interfaces, transactions, manual mapping and business rules |
| entity, repository, enums | JPA schema, database queries and status types |
| security, config, exception | JWT validation, authorization, bootstrap, CORS, Swagger and safe errors |
| scheduler | Subscription processing, reservation timeout and stock expiry checks |

## Business rules

- Public registration always creates a customer. The initializer creates one admin only when no admin exists and refuses to promote a customer. Email and role cannot be changed in the profile. Changing a password invalidates old JWTs. JWT lifetime defaults to 24 hours.
- Product deletion deactivates the product. Availability is an admin switch. A positive saleable quantity is also required for purchase.
- With `SEED_SAMPLES=true`, startup inserts missing categories and up to ten demo products by case-insensitive name. Their photos use the storefront's `/images/*.webp` files. New products receive a dated batch with 7 to 180 days of demo shelf life. Restarts preserve existing products, prices, availability and batches, including sold-out or expired stock. Use the admin inventory screen to receive fresh stock. Turning seeding off leaves saved data in place.
- Admin stock requests accept exactly one of `stockQuantity` (absolute) and `addQuantity` (increment). New units without an expiry date expire at the end of the current Kolkata day. Use explicit batch dates for real inventory. The expiry date is inclusive. Quantity reductions consume the earliest valid batches first. Admins can correct dates on unused, unexpired batches. A batch that has expired or supplied an order cannot be relabelled. Reports keep expired units separate.
- The cart uses current prices. Checkout locks the customer and products in product ID order and reserves batches valid through the requested delivery day. Order items, customer name, email and delivery address are snapshots. Cancellation releases the original allocations once. Coupon use is reserved at checkout and released on cancellation. Percentage discounts round half up to paise.
- COD and scheduled deliveries are confirmed immediately with COD_PENDING. Online orders start at PENDING_PAYMENT with a 15-minute reservation. Order flow is PLACED → CONFIRMED → PACKED → OUT_FOR_DELIVERY → DELIVERED. Assign a delivery after confirmation and before dispatch. An admin must confirm collected cash while out for delivery. Cancellation is allowed before packing.
- Slots are MORNING (06:00–08:00) and EVENING (17:00–19:00). Bookings close at the start of each window in Asia/Kolkata. Scheduled orders use COD and the current milk price. A subscription copies the delivery address. Its estimate uses current prices and remaining unskipped dates. Each new delivery checks stock again. Only the current date is processed. Pausing does not place missed orders retroactively. Skips and cancellations affect future orders. Cancel an already generated order separately.
- `SUBSCRIPTION_CRON` defaults to every 15 minutes, `EXPIRATION_CRON` to every minute and `INVENTORY_CRON` to midnight in Asia/Kolkata. Spring uses six fields including seconds. Set a cron variable to `-` to disable its job. Inventory is checked at sale time even if the midnight job is disabled. Low-stock threshold defaults to five. Notifications are stored in the app.
- Sales use successful payments by collection time and exclude refunds and pending refunds. Reports show the selected day, Monday through that day, month start through that day, and all-time revenue. Production is a separate daily record in litres. It does not create saleable batches.
- Invoices are generated with PDFBox. The default Helvetica font replaces unsupported glyphs with a question mark. For additional scripts set `APP_INVOICE_FONT` to an accessible TrueType font covering the names and addresses you use.

## React integration

Send JSON with `Content-Type: application/json` and `Authorization: Bearer <token>` on protected endpoints. Use the login role to choose the UI. The server enforces authorization. Product search uses `name`, `categoryId`, `minPrice`, `maxPrice` and `available`. Paginated endpoints take zero-based `page` and `size` (1–100). Lists are in `content`. The `page` object contains number, size, totalElements and totalPages. Dates are ISO yyyy-MM-dd and event times are UTC instants. Error bodies contain `status`, `message` and `timestamp`. Successful deletion and password changes return 204. Invoices return PDF bytes.

## MySQL upgrade

Back up the schema, pause writes and rehearse the migration on a copy. For a new development database the application creates tables on first startup. For an existing MySQL 8+ database, apply only the missing upgrades in order **before** running Hibernate, even for local development.

1. If the payments table lacks submitted_reference, run [December 28](migrations/20261228-razorpay-me.sql).
2. If the receipt archive is missing, run [December 30](src/main/resources/migrations/20261230-checkout.sql).
3. Optionally take an [in-database copy of the affected columns](src/main/resources/migrations/20270101-checkout-snapshot.sql). This keeps the old IDs, gateway order references, methods and statuses available for comparison. A full backup is still recommended.
4. Run [January 1 Standard Checkout](src/main/resources/migrations/20270101-standard-checkout.sql). The script retains historical enum values, unique keys, receipt associations and orders. It renames payment_id to id, gateway_order_id to razorpay_order_id and status to payment_status, adds payment metadata and snapshots delivery charges. Do not rerun the December scripts afterwards.
5. Start with Hibernate validation. Compare order and payment counts, IDs and statuses to the backup, then check order history and invoice download. If deployment fails, keep writes paused and restore the matching schema and application together. An old binary expects the previous column names.

For a host on the December 30 schema using Spring SQL initialization, replace the old schema location with the following settings for the upgrade. Both January scripts can run again. Set SPRING_SQL_INIT_MODE to never after deployment.

```properties
SPRING_SQL_INIT_MODE=always
SPRING_SQL_INIT_SCHEMA_LOCATIONS=classpath:migrations/20270101-checkout-snapshot.sql,classpath:migrations/20270101-standard-checkout.sql
```

Delivery is free by default. Set the INR charge in delivery_rates for id 1. A missing rate means zero. Discounts apply to merchandise before delivery. Existing orders keep the saved fee.

## Standard Checkout and cash

Use JWT for customer APIs. Configure Razorpay in backend environment variables only. Without credentials the storefront offers COD. Production accepts only a live key pair with a separate webhook secret. Set RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET and RAZORPAY_WEBHOOK_SECRET through your host. The public key ID is returned at checkout. Keep both secrets out of client builds, logs and support tickets.

In development, set test credentials in your environment or run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\Start-Local.ps1 -SetRazorpay`. The Windows launcher keeps the test key pair in the ignored DPAPI file .env.razorpay.xml. Set the webhook secret separately for webhook tests.

| Endpoint | Contract |
| --- | --- |
| GET /api/payments/options | Returns online availability for this environment. |
| POST /api/orders/preview | Check address, delivery date and slot, cart, coupon, prices and delivery fee. |
| POST /api/orders/place | Use RAZORPAY with the reviewed cart to reserve stock. Reuse checkoutId on any retransmission. A duplicate returns 409. |
| POST /api/orders/cod | Use CASH_ON_DELIVERY and a UUID checkoutId. Confirms immediately. Collection stays pending until an admin records cash while out for delivery. |
| POST /api/payments/create-order | Supply orderId. Creates one Razorpay order with the Java SDK or reuses its ID after checking existing attempts. Returns keyId, razorpayOrderId, amountPaise and currency. |
| POST /api/payments/verify | Supply orderId, razorpayOrderId, razorpayPaymentId and razorpaySignature from Checkout. |
| GET /api/payments/status/{orderId} | Checks ownership and reconciles attempts. Only retry when retryAllowed is true. |
| POST /api/payments/webhook | Public HTTPS endpoint authenticated by X-Razorpay-Signature over the original bytes. |

For review and placement send addressId, expectedDeliveryDate, deliverySlot, paymentMethod, optional couponCode and a new UUID checkoutId. Include the preview total as expectedTotal and the ordered list of productId, quantity and unitPrice as reviewedItems during placement. The server always computes the amount itself. Stale reviews roll back inventory and coupon use.

Enable automatic capture and supported methods in the Razorpay dashboard. [Standard Checkout](https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/integration-steps/) chooses the available UPI apps, Intent or QR, cards, and net banking. Register the exact HTTPS webhook URL in the same mode as the API key. Subscribe to payment.authorized, payment.captured, payment.failed, order.paid, refund.processed and refund.failed. Follow the [webhook instructions](https://razorpay.com/docs/webhooks/validate-test/). Forward the original bytes with no JSON rewriting.

The callback signature uses the server's stored gateway order ID. A provider lookup must verify the matching order, reference, full amount, INR currency and unrefunded capture. Authorizations remain PROCESSING. An order lock, unique gateway references and a single state transition prevent repeated callbacks from duplicating confirmation, invoices or inventory changes. Confirmation creates the receipt record and dashboard notification. GET /api/orders/{id}/invoice renders the PDF. A capture after stock release goes to REFUND_PENDING. Use the admin refund endpoint for a full refund. Review unresolved or failed refunds in Razorpay.

Legacy payment records, private receipt images and pending orders remain available. The link flow no longer accepts submissions or approvals. Reconcile any open historical claims with the merchant dashboard and customer before resolving them separately. Never ask a customer to pay a second time while an old transfer is unresolved.

## Production preparation

Set `SPRING_PROFILES_ACTIVE=prod`, configure a least-privilege MySQL user, an explicit TLS-verified DB URL, restricted HTTPS origins, and secrets from a secret manager. Provision the schema with reviewed versioned migrations before startup. The production profile validates the schema, disables SQL output and Swagger, and leaves sample data off by default. Set `SPRINGDOC_API_DOCS_ENABLED=true` and `SPRINGDOC_SWAGGER_UI_ENABLED=true` to publish `/v3/api-docs` and `/swagger-ui/index.html`. Authenticated routes still require a bearer token. Local `ddl-auto=update` is for development only. Terminate TLS, limit request sizes and login attempts, protect logs, monitor payment failures, and test backup restoration. Keep online payments in test mode until a separate live gateway review. Rotate any secrets previously shared in chat before deployment.
