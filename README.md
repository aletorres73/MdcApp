# MdcApp

Multi-platform commercial management application built with **Kotlin Multiplatform (KMP)** and **Compose Multiplatform**, designed for multi-factory sales representatives (targeting Android and Desktop).

Companion desktop client: [mdc-desktop](https://github.com/aletorres73/mdc-desktop).

## Key Features
- **Multi-factory sales workflow:** Manage factories, clients, orders, invoices, payment history, and billing data.
- **AI-assisted invoice scanning:** Automated invoice/receipt extraction from photos using Google Gemini / Vertex AI.
- **Real-time synchronization:** Cloud-backed data sync and local session persistence with automatic re-authentication.
- **Commission tracking & document sharing:** Automatic commission calculations and shareable commercial documents.

## Tech Stack
- **Language & UI:** Kotlin, Kotlin Multiplatform (KMP), Compose Multiplatform, Jetpack Compose
- **Architecture & DI:** Repository pattern, Koin, Coroutines, Ktor, BuildKonfig
- **Cloud & AI:** Firebase (Auth, Firestore), Google Gemini AI / Vertex AI

## Build & Run
- **Android:** Open in Android Studio and run the `:composeApp` configuration, or build via `./gradlew :composeApp:assembleDebug`.
- **Desktop (JVM):** Run via `./gradlew :composeApp:run`.
