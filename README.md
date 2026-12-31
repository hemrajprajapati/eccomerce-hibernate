# ShopEase – Java E-commerce Web App

Maven, Hibernate 6, Jakarta Servlets and JSP on PostgreSQL. No Spring.
Responsive, mobile-first UI with Bootstrap 5.3.9 and Bootstrap Icons 1.13.2.

## Front-end assets
- No inline CSS or JavaScript in any JSP. Custom code lives in `src/main/webapp/css/` and `src/main/webapp/js/`.
- **RequireJS** (CDN) is the only script tag, at the end of the layout (`common/footer.jsp`).
  `js/main.js` then loads Bootstrap CSS/JS and Bootstrap Icons from the CDN, followed by
  `css/style.css` and `js/app.js` (an AMD module).
- `css/preload.css` hides the page until the stylesheets arrive (no flash of unstyled content);
  `css/noscript.css` shows it anyway when JavaScript is disabled.
- After editing `css/style.css` or `js/*.js`, raise `assetVersion` in `WEB-INF/web.xml` so browsers reload them.

## Requirements
- JDK 17+ (built for Java 21 here; change `maven.compiler.release` in `pom.xml` to use 17)
- Maven 3.6+
- PostgreSQL running on `localhost:5432`

## 1. Create the database
```sql
CREATE DATABASE ecommerce_db;
```
(or run `psql -U postgres -f schema.sql`). Tables are created by Hibernate on first start.

## 2. Set your database credentials
Copy `sample.env` to `.env` (git-ignored) and set at least `DB_PASSWORD` (`DB_HOST`, `DB_PORT` and `DB_NAME` are already filled in); the file lists every setting.
Or pass them as environment variables:
```bash
export DB_HOST=localhost DB_PORT=5432 DB_NAME=ecommerce_db
export DB_USER=postgres
export DB_PASSWORD=yourpassword
# or, instead of DB_HOST, DB_PORT and DB_NAME: export DB_URL=jdbc:postgresql://localhost:5432/ecommerce_db
```

## 3. User types, staff and the admin account
`users.user_type` holds one of five types:

| User type | Back office access |
|---|---|
| `ADMIN` | Everything, including Staff (create any staff type, change user types, assign supervisors) |
| `SALES_MANAGER` | Dashboard, Order Report (can change status), User Report, **My Team**: creates Employees only and supervises them |
| `TECHNICAL_ARCHITECT` | Dashboard, Order Report and User Report (view only) |
| `EMPLOYEE` | Dashboard and Order Report (view only); `users.supervisor_id` points to their Sales Manager |
| `END_USER` | None; customers who register on the site |

These are the defaults. An Admin can change what each staff type may do on **Admin → Permissions**
(`/admin/permissions`); the choices are stored in the `user_type_permissions` table and apply immediately.
Admin always keeps every permission, and "Manage all staff & user types" cannot be granted to staff. `users.active = false` blocks sign-in (deactivated staff);
the back office re-reads the user on every request, so changes take effect immediately.
Set these before starting to create (or promote) an admin at startup:
```bash
export ADMIN_NAME=Admin
export ADMIN_EMAIL=admin@example.com
export ADMIN_PASSWORD=change-me      # only used when the account doesn't exist yet
```
Admins can also switch other users' type from the User Report.

## 4. Google & Facebook login (optional)
"Continue with Google" and "Continue with Facebook" appear on the Login and Register pages.
Both use the OAuth 2.0 authorization-code flow with a single-use CSRF `state`; Google also uses PKCE.

**Google:** Google Cloud Console → APIs & Services → Credentials → *Create OAuth client ID* (type *Web application*).
Under *Authorized redirect URIs* add `http://localhost:8081/google-callback`.

**Facebook:** Meta for Developers → your app → *Facebook Login → Settings*.
Under *Valid OAuth Redirect URIs* add `http://localhost:8081/facebook-callback`.

Set the credentials as environment variables (or in `.env`, which is git-ignored):
```bash
export GOOGLE_CLIENT_ID=xxxx.apps.googleusercontent.com
export GOOGLE_CLIENT_SECRET=...
export FACEBOOK_APP_ID=...
export FACEBOOK_APP_SECRET=...
# optional; otherwise built from the request as http://<host>:<port><context>/<provider>-callback
export GOOGLE_REDIRECT_URI=http://localhost:8081/google-callback
export FACEBOOK_REDIRECT_URI=http://localhost:8081/facebook-callback
```
Use your real host and context path in production; both providers require HTTPS there.

How accounts are matched: by provider ID (`users.google_id` / `users.facebook_id`) first, then by
verified email. A matching email links the provider ID to that existing account; otherwise a new
End User is created with `auth_provider = GOOGLE` or `FACEBOOK` and no password. Administrator
accounts are never linked by email; admins sign in with their password.

## 5. Build and run
```bash
mvn clean package   # builds target/ecommerce-app.war
mvn jetty:run       # starts Jetty 11 at http://localhost:8081/
mvn jetty:run -Djetty.port=8082   # use another port if 8081 is taken (8080 is used by the system Tomcat)
```

## Pages
| URL | Description |
|---|---|
| `/` | Home: navbar, hero banner, product grid |
| `/register` | Sign up (BCrypt-hashed passwords, duplicate-email check) |
| `/login` | Log in (user stored in `HttpSession`) |
| `/forgot-password` | Verify a registered email, then set a new password |
| `/about` | About Us |
| `/logout` | Log out |
| `/google-login`, `/facebook-login` | Start "Continue with Google / Facebook" |
| `/google-callback`, `/facebook-callback` | The provider redirects back here; signs the user in or shows an error on `/login` |
| `/cart` | Cart for guests and logged-in users: add, +/- quantity, remove, price summary |
| `/checkout-summary` | **Login required.** Order summary: contact (name, OTP-verified mobile, email), delivery address, payment method (Cash on Delivery / Pay Online); places the order |
| `/otp/send`, `/otp/verify` | Mobile OTP for checkout (called by `js/app.js`, JSON) |
| `/webhooks/razorpay` | Razorpay webhook (signature-checked, no login / CSRF token) |
| `/payment?id=N` | Pay an online order with Razorpay Checkout; or switch it to Cash on Delivery |
| `/order-confirmation?id=N` | Confirmation of the user's own order (payment + delivery details) |
| `/my-orders` | The customer's orders and payments: totals paid / due on delivery, links to receipts |
| `/receipt?id=N` | Printable payment receipt (also linked from the receipt email) |
| `/admin` | Dashboard with filters (Today / Yesterday / 7 / 30 days / month / all / custom dates, payment method): order value, orders, payments received (online / COD), COD to collect, status counts, latest orders |
| `/admin/reports/orders` | Order report, **today by default**: date presets or custom dates, quick views *All / Payment successful / Cash on Delivery / Cancelled* with counts, status filter, totals, change status, CSV, print |
| `/admin/reports/payments` | Payments report, today's successful payments by default: method & payment-status filters, received online / COD cash / COD to collect, CSV, print |
| `/admin/reports/users` | User report: search, user type & date filters, orders/spend per user, CSV export (Admin changes user types here) |
| `/admin/permissions` | **Admin only.** Tick which permissions each staff user type has; "Reset to defaults" |
| `/admin/pricing` | **Admin only.** Edit GST, delivery fee, free-delivery threshold, Cash on Delivery limit and maximum quantity per product |
| `/admin/staff` | **Staff** (Admin: all staff) or **My Team** (Sales Manager: their Employees): create, change type/supervisor, deactivate |

After login, admins land on `/admin`; end users land on the product list.

## Cart & checkout
- **Guests** can add to cart without an account: the cart is tied to an HttpOnly `cart_token` cookie (30 days).
- **Logged-in users** have one cart stored against their account. On login, the guest cart is merged into it
  (quantities are combined, capped at stock) and the cookie is cleared.
- Checkout (`/checkout-summary`) requires login; a guest is sent to `/login` and then returned to the summary.
- Prices are always read from the product at display/checkout time. Placing an order locks each product row,
  re-checks stock, decrements it, saves the order as `PENDING` and empties the cart, all in one transaction.
- Pricing (BigDecimal, `util/PricingConfig`): GST 18% added on top of the subtotal; delivery ₹40, free when the
  subtotal is above ₹500; max 99 per item. These are the defaults: an Admin edits them on
  **Admin → Pricing**, stored in the `pricing_settings` table. `GST_RATE`, `FREE_DELIVERY_ABOVE`, `DELIVERY_FEE`,
  `COD_MAX_AMOUNT` and `MAX_QTY_PER_ITEM` (env vars or `.env`) are only used to fill that table on first start.

## Payments, OTP and emails
**Checkout** asks for the receiver's name, mobile number, email (for the receipt) and address, then the payment method.
The mobile number must be verified with a 6-digit **OTP** (5 min validity, 5 tries, resend after 30 s, max 5 per session);
a verified number is saved on the account (`users.verified_phone`) so later orders with it skip the OTP.

| Method | Flow |
|---|---|
| **Cash on Delivery** | Order is placed with payment *pending*; receipt emailed. When an admin marks it **DELIVERED** the cash is recorded as received (`PAID`) and a "payment received" email goes out. Offered for orders up to ₹50,000 (editable on Admin → Pricing). |
| **Pay Online (Razorpay)** | Order is placed (stock reserved), then `/payment` opens Razorpay Checkout. On success the server verifies Razorpay's HMAC-SHA256 signature before marking it paid, then emails the receipt. The customer can retry or switch to COD. |

**No lost online payments.** A payment is recorded (once, with the order row locked) from whichever arrives first:
1. the customer's browser returning from Razorpay;
2. the **webhook** `POST /webhooks/razorpay` (server-to-server, works even if the browser was closed). Razorpay dashboard →
   Account & Settings → Webhooks: URL `https://<your-site>/webhooks/razorpay`, events `payment.captured` and `order.paid`,
   and a secret = `RAZORPAY_WEBHOOK_SECRET`. The signature and amount are checked; duplicates are ignored. It needs a
   public URL, so for local tests use a tunnel (e.g. `ngrok http 8081`);
3. a **status check** with Razorpay whenever a still-unpaid online order is opened (payment page, confirmation page,
   "switch to COD"), which also covers localhost without a webhook.

A payment that arrives for an order already cancelled is recorded and logged as **needing a refund** (refund it from the Razorpay dashboard).

**Cancelling an order** (admin, Order Report) asks for confirmation, returns all its items to stock and is final:
a cancelled order can't be reopened. Cancelling an order that was already paid shows a refund reminder.

Every payment event also emails all active admins (plus `ADMIN_NOTIFY_EMAIL`).

**Settings** (environment variables, or `.env`, which is git-ignored):

| Feature | Settings | When not set |
|---|---|---|
| Razorpay (developer/test account) | `RAZORPAY_KEY_ID` (`rzp_test_…`), `RAZORPAY_KEY_SECRET` from dashboard.razorpay.com → Test Mode → API Keys | "Pay Online" is disabled |
| Razorpay webhook | `RAZORPAY_WEBHOOK_SECRET` (the secret you set on the webhook) | Webhook calls are refused (503); the status check still catches missed payments |
| SMS for OTP (Twilio) | `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER` | **Dev mode:** OTP shown on the page and in the server log |
| Email (SMTP) | `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM`, `SMTP_SSL` | Emails are written to the server log |
| Links in emails | `APP_BASE_URL` (e.g. `https://shop.example.com`) | Built from the request |

```bash
export RAZORPAY_KEY_ID=rzp_test_xxxxxxxx RAZORPAY_KEY_SECRET=xxxxxxxx
export SMTP_HOST=sandbox.smtp.mailtrap.io SMTP_PORT=2525 SMTP_USERNAME=... SMTP_PASSWORD=...
mvn jetty:run -Djetty.port=8081
```
Razorpay test mode: card `4111 1111 1111 1111` (any future expiry / CVV), or UPI `success@razorpay`. No real money moves.

## Project layout
```
src/main/java/com/ecommerce/
  models/      JPA entities and enums
    auth/      User, UserType, AuthProvider, Permission, PermissionMatrix, UserTypePermission
    product/   Product, PricingSettings
    order/     Cart, CartItem, CustomerOrder, OrderItem, OrderStatus, DeliveryAddress, CartOwner
    payment/   PaymentMethod, PaymentStatus
    common/    BaseEntity (created_at, updated_at)
  dto/         What controllers receive (*RequestDto) and send (*ResponseDto); entities never reach a controller.
               DAOs build the response DTOs; UserCredentialsDto (password hash) stays inside UserService
    auth/ product/ order/ payment/ common/
  util/        HibernateUtil (singleton SessionFactory), Transactions, ParallelQueries, CsvUtil, DateParams, OAuthSettings, GoogleConfig, FacebookConfig, OAuthProfile, PricingConfig, CartCookie,
               RazorpayClient, MailService, SmsService, ReportRange
  services/    All business rules. One interface per service in serviceInterfaces/, each with its class in services/:
               UserServiceInterface -> UserService and so on
    serviceInterfaces/  one <name>Interface each for UserService, ProductService, OrderService (status changes, report filters), PricingService,
               PermissionService, DashboardService, CartService (cart + order placement), PaymentService (Razorpay payments),
               OtpService (checkout OTP), OrderNotifier (receipt / admin emails)
               Helpers in services/: CartSummary, OrderView (report filters), PhoneOtp, CartException, ValidationException,
               AccountDisabledException
  repositories/ ProductRepository, UserRepository, OrderRepository, CartRepository, PermissionRepository, PricingRepository
                (each implements its
                interface in interfaces/: ProductRepositoryInterface and so on)
  dao/         ProductDao, UserDao, OrderDao, CartDao, PermissionDao, PricingDao (each implements its interface in
                interfaces/: ProductDaoInterface and so on; Hibernate queries only); database failures become a DataAccessException
  controllers/
    auth/      Login, logout, register, forgot password, Google / Facebook login, OTP
    home/      Home (product list), About
    product/   Pricing
    order/     Cart, checkout, my orders, order confirmation, order report, CartCountFilter
    payment/   Razorpay payment, webhook, payments report
    admin/     Dashboard, staff, permissions, user report, AdminFilter (guards /admin/*)
    common/    RequestReader (fills request DTOs), Responses (JSON or page), ErrorFilter (safety net: logs and answers 500), CsrfFilter, AppContextListener
src/main/webapp/WEB-INF/views/   JSPs (common/ shared header & footer, admin/ dashboard & reports)
```

Each layer calls only the next one: controller -> service -> repository -> DAO, for example
`HomeController -> ProductService -> ProductRepository -> ProductDao`. Business rules and transactions
(`Transactions.run`) belong in services, Hibernate queries in DAOs. Controllers only read the request, call a service
and choose the page or JSON to send.

Services get their repositories (and other services) through the constructor; the constructor without arguments
fills in the real ones. A service that needs several independent queries runs them in parallel with
`CompletableFuture` on `ParallelQueries.executor()`: the dashboard, the staff page, the checkout page and the order
emails. Never do that inside `Transactions.run`: a transaction belongs to one thread.

## Request / response DTOs and JSON
- `RequestReader.read(request, XRequestDto.class)` fills a DTO from a JSON body (`Content-Type: application/json`)
  or from form fields. Only the DTO's own fields are read, so anything else a client sends (an ID, `userType` on
  sign-up, a price) is ignored.
- DAO reads return response DTOs (made with `fromEntity` while the session is open), and repositories and services
  pass them on. A DAO returns an entity only when the caller will change or link it: the `...ForUpdate` methods, the
  cart being edited, `ProductDao.findById`, `UserDao.getReference`, and the pricing and permission rows.
- Services take request DTOs, check them (`ValidationException`) and return response DTOs. The user in the session (`user`) is a `UserResponseDto` too.
- A client sending `Accept: application/json` gets JSON from the same URLs that show pages to a browser. Errors are
  `{"ok": false, "message": "...", "errors": {field: problem}}` with a 4xx/5xx status.
- JSON POSTs need the CSRF token in the `X-CSRF-Token` header. Any JSON GET returns it in a header of that name.

```bash
TOKEN=$(curl -s -c jar -H 'Accept: application/json' -D - -o /dev/null localhost:8081/ | tr -d '\r' | awk 'tolower($1)=="x-csrf-token:"{print $2}')
curl -b jar -c jar -H 'Content-Type: application/json' -H "X-CSRF-Token: $TOKEN" -d '{"action":"add","productId":1}' localhost:8081/cart
```

## Security note
**CSRF protection:** `CsrfFilter` (registered first in `web.xml`) gives each session a random token. Every POST form
must include `<input type="hidden" name="_csrf" value="${csrfToken}">`; a POST with a missing or wrong token is
rejected (nothing changes, the user is sent home with "Your session expired…"). Logout is POST-only.
Remember to add the hidden `_csrf` field to any new form.

The forgot-password flow resets a password for anyone who knows a registered email,
as the requirements specify. Before going to production, replace it with an emailed,
single-use, expiring reset token.
