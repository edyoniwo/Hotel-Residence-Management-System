# YONIWO RESIDENCE SYSTEM #

**Universal All-in-One Hotel & Residence Management System**  
**Founder & Lead Engineer:** **EDWARD TSEMI YONIWO**  
**Version:** `2.0.0-Enterprise` · **Platform:** Android (Kotlin & Jetpack Compose, Adaptive Phones / Tablets / Foldables / Chromebooks)

---

## Overview

**YONIWO RESIDENCE SYSTEM** is an offline-first, adaptive Android hospitality and serviced-residence operations platform built to manage short-term hotel stays and long-term residential leases from a unified command center. It pairs hardware-backed authentication and two-step verification with local SQLite resilience, real-time Cloud Firestore multi-device synchronization, pluggable global payment adapters, and Gemini-powered multilingual guest concierge tools.

---

## Core Capabilities

### 1. Adaptive Multi-Device Hospitality Operations
- **Responsive Navigation & Grids:** Automatically adapts between mobile `NavigationBar` and wide-screen `NavigationRail` + adaptive multi-column grids (`Compact`, `Medium`, and `Expanded` window layouts) for phones, tablets, foldables, and Chromebooks.
- **Dual-Mode Portfolio (`HOTEL` & `RESIDENCE`):** Manage standard rooms, suites, studio apartments, and penthouses with housekeeping status cycling (`CLEAN`, `INSPECTED`, `DIRTY`, `OUT_OF_ORDER`), occupancy tracking (`VACANT`, `OCCUPIED`, `RESERVED`), and short-term vs. long-lease check-in/check-out flows.
- **Smart IoT & Digital Keys:** Adjust unit HVAC targets (`16°C–30°C` with automatic `24°C` Eco-Mode on checkout) and issue cryptographic digital lock tokens (`VSKEY-...`) for BLE/Matter smart locks.

### 2. Advanced Security & Two-Step Authentication (2FA)
- **Google Sign-In (Credential Manager):** Passwordless authentication gated via Android Jetpack Credential Manager and Firebase Auth.
- **RFC-6238 TOTP 2FA:** Built-in TOTP secret generation, scannable QR code rendering via ZXing (`otpauth://`), 6-digit verification, and 8 single-use SHA-256 hashed backup recovery codes.
- **Hardware-Backed Encryption:** Sensitive TOTP secrets and payment gateway credentials are encrypted on-device using `AES-256-GCM` with keys managed by `AndroidKeyStore`.
- **Zero-Trust Firestore Security Rules:** Strict owner-only rules (`users/{userId}/...`) enforcing schema validation, immutable `createdAt`/`userId` fields, server timestamp checks, and terminal state locks.

### 3. Open Global Payment Adapter Hub
Pluggable `PaymentGatewayAdapter` architecture with encrypted per-provider credential storage in Jetpack DataStore and zero vendor lock-in:
- **Stripe** (Global Cards & PaymentIntents)
- **Paystack** (Africa / NGN, GHS, ZAR, KES)
- **M-Pesa Daraja** (East Africa / KES STK Push)
- **Razorpay** (India / INR)
- **Adyen Checkout** (Europe & Global)
- **Offline Cash / POS Fallback** (Always available offline; queued for reconciliation on reconnect)

### 4. Online & Offline Parity
- **Offline-First Room Database:** `LocalUnitEntity` caches portfolio state on-device for uninterrupted operations without network connectivity.
- **Mutation Outbox & Conflict Detection:** `SyncOutboxEntity` queues offline housekeeping, HVAC, check-in, check-out, AI pricing, and payment mutations and replays them against Cloud Firestore with optimistic version checks to prevent double-booking conflicts.

### 5. Hybrid Multi-Language Translator & Gemini AI Concierge
- **6-Language Full UI Localization:** Instant switching across English (`en`), French (`fr`), Spanish (`es`), Arabic (`ar` with automatic RTL layout direction), Japanese (`ja`), and Swahili (`sw`).
- **Offline Phrasebook + Live Gemini Translation:** Pre-bundled hospitality phrases work completely offline, while custom guest messages stream real-time translations via **Firebase AI Logic (`Firebase.ai`)**.
- **AI Dynamic Yield Pricing:** On-demand Gemini revenue rate recommendations synced directly to unit pricing.

---

## Project Structure

```text
├── app/src/main/java/com/example/
│   ├── MainActivity.kt                  # Edge-to-edge host, App Check init, DI wiring
│   ├── core/
│   │   ├── AppCheckInit.kt              # Firebase App Check provider configuration
│   │   ├── FounderManifest.kt           # Product metadata & founder attribution
│   │   ├── LocalizationStrings.kt       # 6-language UI strings & RTL support
│   │   └── SecurityCrypto.kt            # AndroidKeyStore AES-256-GCM, TOTP, SHA-256
│   ├── data/
│   │   ├── ai/GeminiHospitalityService.kt
│   │   ├── local/LocalDatabase.kt       # Room database (units + sync outbox)
│   │   ├── model/HospitalityModels.kt
│   │   ├── payments/PaymentGatewayHub.kt
│   │   ├── remote/FirestoreErrorHandler.kt
│   │   └── repository/
│   │       ├── AuthAndSecurityRepository.kt
│   │       └── VanguardRepository.kt
│   └── ui/
│       ├── VanguardViewModel.kt
│       ├── theme/                       # Material 3 color schemes, typography, theme
│       └── screens/                     # Auth/2FA, Operations, Payments, Translator, Security
├── firebase-blueprint.json              # Firestore data model blueprint
├── firestore.rules                      # Zero-trust Firestore security rules
├── firestore.test.js                    # Rules unit tests for Firebase Emulator
└── gradle/libs.versions.toml            # Version catalog
```

---

## Build, Configuration & Testing

### Prerequisites
- Android Studio / JDK 11+ (`compileSdk 37`, `minSdk 24`, `targetSdk 37`)
- Configured Firebase project (`app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`) with Firebase Authentication (Google Sign-In), Cloud Firestore, and Firebase AI Logic enabled.
- Optional payment gateway API keys are entered securely inside the app's **Payments** tab and stored encrypted on-device—never hardcoded in source control.

### Commands
- **Build Debug APK:**
  ```bash
  ./gradlew :app:assembleDebug
  ```
- **Run Unit & Robolectric Tests:**
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- **Verify Firestore Security Rules (Emulator):**
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```

---

## Attribution

Designed, architected, and engineered by **EDWARD TSEMI YONIWO**.
