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
| RAZORPAY_PAYMENT_LINK | HTTPS profile, defaulting to https://razorpay.me/@akkinenisaisathwik. |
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

Use `.\mvnw.cmd` in PowerShell or `mvn` with an installed Maven. The automated suite runs on isolated H2 databases in MySQL compatibility mode with local test credentials and mocked Razorpay HTTP calls. No real charges are made. A live MySQL startup and a Razorpay test-mode transaction are separate checks.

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
- COD starts at PLACED. Online orders start at PENDING_PAYMENT for 15 minutes. Order flow is PLACED → CONFIRMED → PACKED → OUT_FOR_DELIVERY → DELIVERED. Assign a delivery after confirmation and before dispatch. An admin must confirm collected cash while out for delivery. Cancellation is allowed before packing.
- Slots are MORNING (06:00–08:00) and EVENING (17:00–19:00). Bookings close at the start of each window in Asia/Kolkata. Scheduled orders use COD and the current milk price. A subscription copies the delivery address. Its estimate uses current prices and remaining unskipped dates. Each new delivery checks stock again. Only the current date is processed. Pausing does not place missed orders retroactively. Skips and cancellations affect future orders. Cancel an already generated order separately.
- `SUBSCRIPTION_CRON` defaults to every 15 minutes, `EXPIRATION_CRON` to every minute and `INVENTORY_CRON` to midnight in Asia/Kolkata. Spring uses six fields including seconds. Set a cron variable to `-` to disable its job. Inventory is checked at sale time even if the midnight job is disabled. Low-stock threshold defaults to five. Notifications are stored in the app.
- Sales use successful payments by collection time and exclude refunds and pending refunds. Reports show the selected day, Monday through that day, month start through that day, and all-time revenue. Production is a separate daily record in litres. It does not create saleable batches.
- Invoices are generated with PDFBox. The default Helvetica font replaces unsupported glyphs with a question mark. For additional scripts set `APP_INVOICE_FONT` to an accessible TrueType font covering the names and addresses you use.

## React integration

Send JSON with `Content-Type: application/json` and `Authorization: Bearer <token>` on protected endpoints. Use the login role to choose the UI. The server enforces authorization. Product search uses `name`, `categoryId`, `minPrice`, `maxPrice` and `available`. Paginated endpoints take zero-based `page` and `size` (1–100). Lists are in `content`. The `page` object contains number, size, totalElements and totalPages. Dates are ISO yyyy-MM-dd and event times are UTC instants. Error bodies contain `status`, `message` and `timestamp`. Successful deletion and password changes return 204. Invoices return PDF bytes.

## MySQL upgrade

Back up the database and test the upgrade on a copy first. For existing schemas missing `payments.submitted_reference`, apply [the December 28 migration](migrations/20261228-razorpay-me.sql) first. Then run [the December 30 migration](src/main/resources/migrations/20261230-checkout.sql) on MySQL 8. It appends enum values and creates a private screenshot table. Old payment methods and statuses remain readable. Keep production Hibernate in validate mode.

For a single deployment against the December 28 schema, you can set `SPRING_SQL_INIT_MODE=always` and `SPRING_SQL_INIT_SCHEMA_LOCATIONS=classpath:migrations/20261230-checkout.sql` to run the script before validation. Remove those overrides afterwards.

## Razorpay.me manual verification

Export [.env.example](.env.example) values through your shell or hosting provider. The shop offers cash and a personal payment link. Call `POST /api/orders/preview` with address, method, date, slot, optional coupon and a fresh UUID `checkoutId`. Use its discounted total and item prices in `POST /api/orders/place` as `expectedTotal` and `reviewedItems` (productId, quantity, unitPrice in the returned order). Reuse the checkout ID and the other inputs. Prices, coupon and inventory are checked under locks. Stale reviews roll back and the order note is `DF-<uuid>`.

Select `RAZORPAY_LINK` at checkout. This method is independent of the optional Checkout test credentials. The customer must pay the exact final INR total at [the store’s Razorpay.me page](https://razorpay.me/@akkinenisaisathwik), enter the complete `DF-…` order number in **Add a note** and submit the receipt ID or bank UTR within the 15-minute reservation. A static payment page can accept multiple transfers. DairyConnect can prevent duplicate credits but cannot stop someone paying twice outside the app.

Use Back or My Orders to return to the reserved order. The owner can submit a UTR as JSON or include a private PNG/JPEG screenshot (2 MB and 8 megapixels maximum) using multipart. Only admins can retrieve the image. Submission sets both payment states to `UNDER_VERIFICATION`. Stock stays reserved and the order remains `PENDING_PAYMENT` until review. The normal order, cash and Checkout controls cannot approve a claim. The scheduler continues to release reservations without submitted references.

In **Admin → Payment Management**, select **Under Verification** and **Review payment**. Check the merchant’s live Razorpay dashboard independently. Enter the captured INR amount, exact order note, case-sensitive `pay_…` ID and the bank reference if the customer used one. Check that the payment has no refund. This flow relies on the administrator’s dashboard check. The server compares those fields with the order and submitted reference, records the reviewer and time, and rejects reused payment IDs or references. Approval changes the payment to `PAID`, confirms the order and notifies the customer. When live credentials are configured, the server also checks Razorpay for matching, unrefunded capture details. A screenshot alone cannot establish payment.

Leave uncertain claims pending. Reject a confirmed mismatch with a customer-visible reason to set `REJECTED`, cancel the order and release stock. Reconcile duplicate or late transfers directly with Razorpay. If a verified order is later cancelled, process its full refund in the live dashboard and record the processed refund ID in **Payments**. The Checkout test gateway cannot issue these refunds.

New local databases get the fields at first startup.

## Razorpay Checkout

After account and website approval, configure the live key pair and a separate live webhook secret on the backend. Production rejects test keys. New storefront orders still use cash or Razorpay.me.

For the Windows launcher, run the following command in the backend directory to save or replace a local Razorpay test key pair. The secret prompt hides your input. The launcher stores the secret with Windows DPAPI in the ignored file `.env.razorpay.xml`. Restart the backend to load changes. A complete pair of environment variables takes precedence over the file.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\Start-Local.ps1 -SetRazorpay
```

Set `VITE_ONLINE_PAYMENTS=true` in `dairyfarm-frontend/.env.local` to resume existing integrated orders in development. The backend supplies the public key ID during checkout. Keep both the API secret and the separate webhook secret on the backend.

Without test keys COD and Razorpay.me work and Standard Checkout returns 503 before reserving stock. With keys, enable automatic capture and use [Razorpay Standard Checkout](https://razorpay.com/docs/payments/payment-gateway/web-integration/standard/integration-steps/) with the order ID and paise amount returned by the backend. Never send card details or a PIN to this API. The backend verifies the signature and fetches the payment from Razorpay before accepting a captured INR payment. A failed attempt can be retried on the same payment order until expiry.

Configure a public HTTPS endpoint for `POST /api/payments/webhook` in the corresponding Razorpay mode. Use the [webhook signing instructions](https://razorpay.com/docs/webhooks/validate-test/). Subscribe to `payment.captured`, `payment.failed`, `order.paid`, `refund.processed` and `refund.failed`. The original bytes and X-Razorpay-Signature header must arrive unchanged. No JWT is required. Never expose your full development server publicly just to test webhooks.

A captured payment on a cancelled or expired order enters REFUND_PENDING. Use the admin refund endpoint to request or refresh a full refund. The order number is the [refund idempotency key](https://razorpay.com/docs/api/refunds/create-normal/). Reconcile failed or uncertain refunds against the provider dashboard. A late capture never reopens an order.

## Production preparation

Set `SPRING_PROFILES_ACTIVE=prod`, configure a least-privilege MySQL user, an explicit TLS-verified DB URL, restricted HTTPS origins, and secrets from a secret manager. Provision the schema with reviewed versioned migrations before startup. The production profile validates the schema, disables SQL output and Swagger, and leaves sample data off by default. Set `SPRINGDOC_API_DOCS_ENABLED=true` and `SPRINGDOC_SWAGGER_UI_ENABLED=true` to publish `/v3/api-docs` and `/swagger-ui/index.html`. Authenticated routes still require a bearer token. Local `ddl-auto=update` is for development only. Terminate TLS, limit request sizes and login attempts, protect logs, monitor payment failures, and test backup restoration. Keep online payments in test mode until a separate live gateway review. Rotate any secrets previously shared in chat before deployment.
