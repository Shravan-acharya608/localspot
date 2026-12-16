# Food Spot — Complete Multi-Vendor Food Ordering Platform (Pure Java)

**Food Spot** is a complete multi-vendor food ordering, Dual-QR dining, automated kitchen preparation scheduling, rule-driven chatbot, and vendor management application built **100% in Java** (Spring Boot 3.3.5 backend + native JavaFX 21 desktop application + Gradle).

> **Technology Note**: Because this project strictly forbids HTML, CSS, and JavaScript, the frontend is a native **JavaFX desktop application** with a modern website-like interface, backed by a **Spring Boot REST API** (not a browser website).

---

## 1. Exact JDK & Tool Requirements

- **JDK**: Java **17** (`OpenJDK 17.0.10` or any JDK 17 LTS distribution; `JAVA_HOME` configured)
- **Build Tool**: Gradle **9.3.1** (included via `./gradlew` / `gradlew.bat` wrapper)
- **Database**: Embedded **H2** file-backed database (`./data/foodspot-db`) in Local Demo Mode; optional **Firebase Admin SDK** bridge (`firebase/` templates included)
- **OS Tested**: Windows 11 (works cross-platform with Java 17)

---

## 2. Project Structure

```text
foodspot-java-prototype/
├── build.gradle
├── settings.gradle
├── gradlew.bat / gradlew
├── run-backend.bat          # Starts Spring Boot API server on http://localhost:8080
├── run-desktop.bat          # Starts JavaFX Desktop Application
├── run-foodspot.bat         # Starts Backend, waits for health, then starts Desktop UI
├── backend/                 # Spring Boot 3.3.5 REST API (com.foodspot.*)
│   └── src/main/java/com/foodspot/
│       ├── config/          # FirebaseConfig, DataSeeder
│       ├── common/          # ApiResponse, GlobalExceptionHandler, AuditService, InputSanitizer
│       ├── security/        # SecurityConfig, JwtService, JwtAuthFilter, RateLimitFilter
│       ├── auth/            # Register, Login, Logout, Forgot/Reset Password, Demo Accounts
│       ├── users/           # UserAccount, Role, Profile & Password endpoints
│       ├── vendors/         # VendorProfile, VendorStatus, UPI mobile handle lookup
│       ├── restaurants/     # Multi-vendor Restaurant CRUD, search, table config, kitchen staff
│       ├── menu/            # Dishes with prices, prep duration, availability, photo Base64
│       ├── qr/              # ZXing Two-QR system (General Restaurant QR + Universal Table QR)
│       ├── orders/          # En-route preorder, Table QR dine-in, link-table, cancel, receipts, sales report
│       ├── payments/        # UPI-first DEMO PAYMENT, idempotency, server verification, refunds
│       ├── chatbot/         # Java rule-driven ChatbotEngine shared across Desktop & WhatsApp
│       ├── whatsapp/        # Modular WhatsAppGateway + Honest SimulatedWhatsAppGateway
│       ├── kitchen/         # Auto prep-time calculation, batch consolidation & @Scheduled alerts
│       ├── notifications/   # Real-time user & kitchen notifications
│       └── admin/           # Approvals, suspensions, platform orders/payments, audit logs, config
├── desktop/                 # Native JavaFX 21 Desktop Application (com.foodspot.desktop.*)
├── firebase/                # firestore.rules, storage.rules, firebase.json, FIRESTORE_SCHEMA.md
└── docs/                    # Architecture, Security, WhatsApp & Payment documentation
```

---

## 3. Exact Build & Run Commands (Windows)

### Option A: One-Click Windows Launcher
Double-click **`run-foodspot.bat`** (or run from Command Prompt / PowerShell):
```bat
run-foodspot.bat
```

### Option B: Separate Terminals
1. **Build & Verify Tests**:
   ```bat
   gradlew.bat clean build
   ```
2. **Start Spring Boot Backend** (`http://localhost:8080`):
   ```bat
   run-backend.bat
   ```
   *(Or `gradlew.bat :backend:run`)*
3. **Start JavaFX Desktop Application**:
   ```bat
   run-desktop.bat
   ```
   *(Or `gradlew.bat :desktop:run`)*

---

## 4. Demo Accounts (Pre-Seeded on First Run)

| Role | Name | Email | Password | Notes |
| :--- | :--- | :--- | :--- | :--- |
| **Customer** | Riya Sharma | `riya@foodspot.demo` | `Demo@123` | Has prepaid order `FS-101` (claimable via Table QR) |
| **Customer** | Arjun Nair | `arjun@foodspot.demo` | `Demo@123` | Second customer for order isolation testing |
| **Owner (Vendor A)** | Ramesh Kumar | `ramesh@foodspot.demo` | `Demo@123` | **Spice Garden** (`Masala Dosa ₹40`, `Idli ₹30`, `Veg Meals ₹80`, `Hyderabadi Dum Biryani ₹220`) |
| **Owner (Vendor B)** | Salim Khan | `salim@foodspot.demo` | `Demo@123` | **Coastal Biryani Corner** (`Chicken Biryani ₹120`, `Veg Fried Rice ₹60`, `Parotta ₹20`) |
| **Kitchen Staff** | Karthik Chef | `kitchen@foodspot.demo` | `Demo@123` | Assigned to Spice Garden hands-free prep display |
| **Platform Admin** | Shravan Admin | `admin@foodspot.demo` | `Admin@123` | Approves pending **Chai Street Corner**, manages users & config |

---

## 5. End-to-End Testing Workflow

1. **Automated JUnit + Spring MockMvc Suite**:
   Run `gradlew.bat test` to execute integration tests covering:
   - Exclusive role enforcement (blocking cross-role email registration)
   - ZXing Dual-QR PNG generation & payload resolution
   - En-route preorder -> server-side Demo UPI payment verification -> duplicate payment blocking -> Table QR linking + unauthorized customer hijack prevention
   - Vendor isolation in Chatbot & Simulated WhatsApp (Vendor A never leaks Vendor B's dishes)
   - Vendor ownership enforcement & Admin vendor approval workflow
2. **Manual Interactive Walkthrough**:
   - **Customer Flow**: Click **1-Click Demo Login -> Riya Sharma** -> Browse **Spice Garden** -> Add dishes -> Checkout with **GPay UPI (DEMO PAYMENT)** -> Verify payment -> Switch to **Scan QR** -> Scan `foodspot://table/spice-garden` -> Link existing prepaid order `FS-101` to Table `3`!
   - **Chatbot & WhatsApp Flow**: Open **Food Spot Chatbot** tab (or Owner -> **WhatsApp Bot (Simulated)**) -> Send `Hi` -> `2 Masala Dosa` -> `1 PM` -> `Pickup` -> `Yes` -> `pay` -> `What is my order status?`.
   - **Kitchen Flow**: Sign in as **Karthik Chef** (or Owner -> **Solo Kitchen Display**) -> Adjust the **Prep-Clock Advance Slider** to watch consolidated dish batches and automatic audio/voice prep alerts trigger without manual clicks.
   - **Admin Flow**: Sign in as **Shravan Admin** -> Approve pending **Chai Street Corner** -> Inspect platform orders, verified payments, audit logs, and platform config.

---

## 6. Troubleshooting Guide

- **"Backend Server Offline" in JavaFX Desktop**: Ensure `run-backend.bat` (port `8080`) is running and shows `Started FoodSpotBackendApplication`.
- **Port 8080 Already in Use**: Stop any other service using port `8080` or set `SERVER_PORT=8081` (if changing port, update the client base URL in `FoodSpotDesktopApp.java`).
- **Reset Demo Data**: Stop the backend and delete `./data/foodspot-db*` in the project root; `DataSeeder` automatically recreates clean demo data on next launch.
- **Offline Build / Dependency Issues**: Run `gradlew.bat build --refresh-dependencies` once with internet access so Gradle caches JavaFX 21 (`win`) and Spring Boot 3.3.5 artifacts.
