# P.A.U.L.A. (Plan, Act, Uplift: Life Achieved)

[![Platform](https://img.shields.io/badge/Platform-Android-green.svg)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Language-Kotlin%202.0-purple.svg)](https://kotlinlang.org)
[![Architecture](https://img.shields.io/badge/Architecture-MVVM%20%7C%20Clean%20MAD-blue.svg)](https://developer.android.com/topic/architecture)
[![Database](https://img.shields.io/badge/Database-Room%20ORM%20(SQLite)-orange.svg)](https://developer.android.com/training/data-storage/room)

## Summary

**P.A.U.L.A.** is a **multi-user**, offline-first Android task manager, daily habit companion, and uplifting lifestyle organizer engineered exclusively in **Kotlin**. Developed in loving memory of Paula Elizabeth Kleczka—who championed an organized living space, folded blankets, and caring for family—the application bridges structured productivity with genuine personal connection for **any user**.

The app combines customizable to-do lists and recurring habit checklists with an interactive 2D companion avatar that provides real voice encouragement throughout the day. Engineered with **multi-user architecture**, individuals, roommates, or family members can each maintain their own private chores, routines, and habit streaks on a shared device. Users check off daily routines—like tidying rooms, folding blankets, or personal to-dos—and receive spoken affirmations, visual milestone celebrations, and accessible subtitles as goals are achieved. It is designed to be an encouraging, grounded organizer that makes staying on top of daily life feel empowering and uplifting.

## Key Features

- **Multi-User Profile Segregation:** Secure account support isolating tasks, routines, and streak history by authenticated user.
- **Unified Profile & Family Settings:** Manage active profiles, switch family members, and configure security from a single Material 3 bottom sheet.
- **Role-Aware Onboarding & Starter Packs:** Tailored empty states for Primary, Standard, and Kid profiles, with 1-tap Starter Packs (Parent-PIN gated in Child Mode).
- **100% Idiomatic Kotlin:** Built with Kotlin Coroutines, reactive `StateFlow` / `Flow`, Room ORM via KSP, and Hilt dependency injection.
- **Daily Habit Streaks & Chores:** Customizable recurring routines and categorized to-do lists with swipe-to-complete gestures.
- **Paula's Spoken Voice Encouragement:** Authentic, restored audio affirmations and cheerful reminders paired with live on-screen subtitles.
- **Paula's Tutorial Vault:** Step-by-step guides with Parent-PIN-gated custom YouTube tutorial links in Child Mode.
- **Camera Proof of Completion:** Capture photo verification of clean spaces and completed chores directly to your habit history.
- **100% Offline-First Privacy:** All personal data is securely preserved on-device in a relational SQLite database (3NF).

## Family Safety & Security Architecture

- **Role Separation (`Primary`, `Standard`, `Kid Profile`):** Only the Primary profile can add family members, transfer primary ownership, or reset app data.
- **Shared-Device Cold Launch Picker:** Automatically opens to `"Who's using P.A.U.L.A.?"` on cold launch whenever multiple profiles or a PIN-protected profile exist.
- **Hardened PIN Protection:** `PBKDF2WithHmacSHA256` PIN hashing with per-profile 5-attempt / 30-second lockout persisted across restarts, complete with a live 1-second countdown timer and security recovery questions.
- **Child Mode Guardrails:** Open YouTube search is hidden in Child Mode; parents can verify their PIN directly inside **Paula's Tutorial Vault** or **Starter Packs** to add safe content on the spot.

## Architecture & Tech Stack

- **Platform:** Android (`minSdk 30`, `targetSdk 36`)
- **UI:** Material 3, ViewBinding, `BottomSheetDialogFragment`, Navigation Component
- **Architecture:** MVVM (`ViewModel` + `StateFlow` / `Flow`)
- **Persistence:** Room ORM (SQLite via KSP)
- **Dependency Injection:** Hilt
- **Auth (Optional):** Google Sign-In alongside offline-first local profiles

## Build & Test

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
```

## Documents & Specifications

* [**P.A.U.L.A. Master Implementation Plan & Academic Audit (PDF)**](docs/pdf/PAULA_Master_Plan.pdf)
* [**Multi-User Database ERD Specification (PDF)**](docs/pdf/PAULA_ERD_Specification.pdf)
* [**Consumer Guide & App Flow Overview (PDF)**](docs/pdf/PAULA_Simple_Guide.pdf)
* [**Project Overview & Web Documentation (GitHub Pages)**](docs/index.md)

## Credits, Copyrights, and License

&copy; 2026 by Roman Tissera.  
All rights reserved. Dedicated to the enduring memory and loving spirit of Paula Elizabeth Kleczka.
