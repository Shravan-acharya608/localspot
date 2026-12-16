# Food Spot — Database & Firestore Schema

Food Spot runs seamlessly in **Local Demo Mode** (embedded H2 relational database + Spring Data JPA) with **zero external credentials required**, and also includes a modular **Firebase Admin SDK** bridge (`FirebaseConfig` + `FirestoreSyncService`) so verified orders, restaurants, schedules, notifications, and vendor metadata can sync to Cloud Firestore when configured.

## Core Entities & Relationships

1. **`users`** (`UserAccount`)
   - `id` (PK), `uid` (unique external ID / Firebase UID), `fullName`, `email` (unique), `phone`, `passwordHash` (BCrypt), `role` (`CUSTOMER`, `OWNER`, `KITCHEN_STAFF`, `ADMIN`), `active`, `assignedRestaurantId` (for `KITCHEN_STAFF`), `resetToken`, `createdAt`, `updatedAt`.
   - **Rule**: Exclusive single-role account model (`CUSTOMER` OR `OWNER` OR `KITCHEN_STAFF` OR `ADMIN`).

2. **`vendors`** (`VendorProfile`)
   - `id` (PK), `vendorCode` (unique, e.g., `VND-1001`), `ownerUserId` (FK -> `users.id`), `ownerUid`, `businessName`, `phone`, `merchantUpiId`, `accountHolderName`, `maskedBankAccount`, `ifscCode`, `status` (`PENDING`, `APPROVED`, `REJECTED`, `SUSPENDED`), `rejectionReason`, `createdAt`, `updatedAt`.
   - Never stores raw UPI PINs, banking passwords, or CVVs.

3. **`restaurants`** (`Restaurant`)
   - `id` (PK), `restaurantCode` (unique slug/ID embedded in QR codes), `vendorId` (FK -> `vendors.id`), `ownerUid`, `name`, `vendorType`, `cuisines`, `address`, `phone`, `operatingHours`, `description`, `logoBase64` (optional image), `status` (`PENDING`, `APPROVED`, `REJECTED`, `SUSPENDED`), `tablesCsv`, `generalQrPayload`, `universalTableQrPayload`.
   - **1:N** to `menu_items`, `orders`, `kitchen_schedule_tasks`, `feedback_entries`.
   - **1:1** to `whatsapp_sessions`.

4. **`menu_items`** (`MenuItem`)
   - `id` (PK), `restaurantId` (FK -> `restaurants.id`), `vendorId` (denormalized for strict isolation checks), `category`, `name`, `description`, `priceInr`, `prepMinutes`, `veg`, `available`, `todaySpecial`, `imageBase64`, `mediaLabel`.

5. **`orders`** (`OrderRecord`) & **`order_lines`** (`OrderLine`)
   - `orders`: `id` (PK), `orderNumber` (unique, e.g. `FS-1001`), `restaurantId` (FK), `vendorId`, `customerUserId` (nullable for walk-in guest Table QR), `customerUid`, `customerName`, `mode` (`EN_ROUTE_PREORDER`, `TABLE_QR_DINE_IN`, `WHATSAPP_BOT`, `IN_APP_CHATBOT`), `serviceType` (`PICKUP`, `TABLE_SERVICE`), `tableNumber`, `servingTime`, `prepStartTime`, `paymentStatus`, `orderStatus` (`PENDING_PAYMENT`, `PLACED`, `SCHEDULED`, `PREPARING`, `READY`, `SERVED`, `CANCELLED`), `subtotalInr`, `taxInr`, `totalInr`, `kitchenNote`, `createdAt`, `updatedAt`.
   - `order_lines`: `id` (PK), `orderId` (FK -> `orders.id`), `menuItemId`, `dishName`, `quantity`, `unitPriceInr`, `prepMinutes`, `lineTotalInr`.

6. **`payment_records`** (`PaymentRecord`)
   - `id` (PK), `paymentRef` (unique), `idempotencyKey` (unique — prevents duplicate charges!), `orderId` (FK -> `orders.id`), `orderNumber`, `restaurantId`, `vendorId`, `customerUid`, `method` (`GPAY_UPI`, `PHONEPE_UPI`, `PAYTM_UPI`, `UPI_OTHER`, `CARD_NETBANKING`, `PAY_ON_ARRIVAL`), `amountInr`, `status` (`INITIATED`, `VERIFIED_DEMO`, `REFUNDED`, `UNPAID_PAY_ON_ARRIVAL`, `FAILED`), `demoMode` (boolean `true`), `verifiedByServerAt`, `refundReason`, `createdAt`.

7. **`whatsapp_sessions`** (`WhatsAppSession`)
   - `id` (PK), `restaurantId` (unique FK), `vendorId`, `ownerUid`, `whatsappNumberMasked`, `connectionMode` (`SIMULATED_LOCAL`, `BRIDGE_PENDING`), `status` (`DISCONNECTED`, `QR_PENDING`, `SIMULATED_CONNECTED`), `consentAccepted`, `consentTimestamp`, `qrChallengeToken`, `lastActivityAt`.
   - Never stores WhatsApp passwords, OTPs, or unrelated personal chats.

8. **`kitchen_schedule_tasks`** (`KitchenScheduleTask`)
   - `id` (PK), `orderId` (FK), `orderNumber`, `restaurantId`, `vendorId`, `dishName`, `quantity`, `prepMinutes`, `servingTime`, `prepStartTime`, `tableNumber`, `paid`, `taskStatus` (`UPCOMING`, `DUE_NOW`, `NOTIFIED`, `MISSED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`), `notifiedAt`, `createdAt`.

9. **`feedback_entries`**, **`notifications`**, **`audit_logs`**, **`platform_config`**
   - Feedback & complaints linked to `restaurantId` + `customerUid` + `orderNumber`.
   - Notifications linked to `recipientUid` + `restaurantId`.
   - Audit logs record sensitive actions (registration, approvals, suspensions, refunds, cancellations, WhatsApp connect/disconnect, payment verifications).
   - Platform configuration holds GST %, demo mode flag, preorder advance limits, and support contact.
