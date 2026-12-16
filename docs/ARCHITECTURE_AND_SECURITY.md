# Food Spot — Architecture, Security, WhatsApp & Payment Design

## 1. Pure Java Architecture Notice
Food Spot uses **Java 17 only** for all application logic:
- **Backend (`:backend`)**: Spring Boot 3.3.5 REST API + Spring Security (JWT + BCrypt + RBAC) + Spring Data JPA + H2 local database + ZXing QR PNG generation + Java Chatbot Engine + Scheduled Kitchen Prep Service + optional Firebase Admin SDK bridge.
- **Desktop Frontend (`:desktop`)**: Native JavaFX 21 desktop application (`FoodSpotDesktopApp`) communicating with the backend over HTTP/JSON using `java.net.http.HttpClient` and Jackson.
- **Zero Forbidden Technologies**: No JavaScript, TypeScript, Node.js, HTML, CSS, React, Angular, Vue, PHP, Python, Flutter, or Dart files anywhere in the project.
- **Honest UI Disclosure**: Food Spot's desktop app is a native JavaFX desktop client (not a browser website), architected over REST APIs so a browser or native Android Java client can connect to the same Spring Boot backend in future phases.

## 2. Two-QR System
Every restaurant has strictly **two** owner-generated QR codes rendered via ZXing:
1. **QR Code 1 — General Restaurant QR** (`foodspot://restaurant/{restaurantCode}`):
   - Shared on posters, social media, WhatsApp, or Google Business Profile.
   - Resolves directly to that restaurant's preorder menu page.
2. **QR Code 2 — Universal Table QR** (`foodspot://table/{restaurantCode}`):
   - **One single QR code** printed on every table (never separate per-table QRs).
   - Customer selects their table number and places an order, OR claims/links an existing prepaid General QR order to that table without paying again.
   - Backend enforces `order.customerUid == authenticatedUser.uid` so unauthorized customers cannot tamper with another customer's order.

## 3. WhatsApp Integration Architecture (Honest Local Simulation Mode)
- Direct WhatsApp Web multi-device QR authentication is **not** natively supported by standard pure Java libraries without either the official **Meta WhatsApp Business Cloud API** or an external transport bridge.
- In compliance with the strict Java-only requirement (no Node.js / Baileys / whatsapp-web.js):
  - `WhatsAppGateway` defines a clean modular transport interface.
  - `SimulatedWhatsAppGateway` implements **LOCAL SIMULATED CHAT MODE** for demonstration.
  - Entering a phone number never fakes real WhatsApp access.
  - Explicit vendor consent (`consentAccepted = true`) is required before generating a pairing QR.
  - Food Spot never collects WhatsApp passwords or OTPs and never stores unrelated personal chats.
  - Both the In-App Desktop Chatbot and the Simulated WhatsApp endpoint route into the exact same Java `ChatbotEngine`, isolated strictly by `restaurantId` / `vendorId`.

## 4. UPI-First Payment System (DEMO PAYMENT Mode)
- Local development uses **DEMO PAYMENT MODE** — no real money is charged and no merchant KYC credentials are needed.
- Supports Google Pay (UPI), PhonePe (UPI), Paytm (UPI), Other UPI Apps, Cards/NetBanking, and Pay After Arriving.
- **Security Guarantees**:
  - Server computes all item prices, GST, and totals from database `MenuItem` prices (never trusting client totals).
  - Duplicate payments are prevented via `idempotencyKey` and paid-status checks.
  - Payment confirmation requires server-side `PaymentRecord` verification (`paymentRef` + `verificationToken`) or webhook verification (`/api/payments/webhook/demo`), never trusting a client boolean alone.
  - Food Spot never stores UPI PINs, CVVs, or banking passwords.
- **Production Merchant Onboarding Checklist** (required for live payments):
  1. Register business / GST / bank settlement details with Razorpay, Cashfree, or PhonePe PG.
  2. Configure production API keys via environment variables (never hardcoded).
  3. Verify cryptographic webhook signatures (`X-Razorpay-Signature` HMAC-SHA256) in `PaymentService`.

## 5. Security Controls Implemented
- BCrypt password hashing (`BCryptPasswordEncoder`)
- Stateless HMAC-SHA256 JWT authentication (`JwtService` + `JwtAuthFilter`)
- Exclusive role model (`CUSTOMER`, `OWNER`, `KITCHEN_STAFF`, `ADMIN`)
- Vendor ownership & isolation assertions across menu, orders, QR, WhatsApp, reports, and kitchen endpoints
- Per-IP sliding-window rate limiting (`RateLimitFilter`)
- Sensitive action audit logging (`audit_logs`)
- Production Firestore security rules template at `firebase/firestore.rules`
