# Consumely 🥫🥶

**Consumely** is a local-first, privacy-focused Android application designed to track food items across your **Pantry**, **Fridge**, **Freezer**, and **Basement**. It features smart age and expiration alerts, multi-device cloud synchronization via **JSONBin.io**, on-device barcode product scanning powered by **Google ML Kit**, automated product name lookup via **Open Food Facts**, and native multi-language support (English & German).

---

## 🌟 Key Features

- **Offline-First Inventory Management**: Powered by Room Database for instantaneous UI performance without loading spinners.
- **Smart Location Rules & Status-Colored Cards**:
  - Pre-populated default locations (*Pantry, Fridge, Freezer, Basement*).
  - Items stored in **Freezer** locations automatically transition to **Yellow Warning** (at 6 months) and **Red Alert** (at 9 months) cards when no explicit expiration date is set.
  - Explicit expiration dates take precedence over freezer age rules.
- **Quantity Steppers & Undo Delete**: Quick `+` and `-` buttons on item cards to adjust stock counts, with an Undo snackbar when removing items.
- **On-Device Barcode Scanner & Product Lookup**:
  - Uses CameraX and **Google ML Kit Barcode Scanning** running 100% on-device (no cloud AI keys required).
  - Queries the **Open Food Facts** database (`world.openfoodfacts.org`) to auto-fill German or English product names.
- **Multi-Device Cloud Synchronization**:
  - Two-way delta sync via **JSONBin.io** using Last-Write-Wins (LWW) timestamp conflict resolution.
  - Automatic in-app sync on app startup and whenever data changes are saved.
- **Single Expiration Push Notifications**:
  - Sends a single system notification per item when approaching expiration or reaching freezer age thresholds (prevents daily notification spam).
- **System Language Localization**:
  - Full native translations for **English** and **German** (`values/strings.xml` and `values-de/strings.xml`).

---

## 🛠️ Architecture & Tech Stack

- **UI Framework**: [Jetpack Compose Material 3](https://developer.android.com/jetpack/compose)
- **Language**: Kotlin 2.x
- **Local Storage**: [Room Database](https://developer.android.com/training/data-storage/room) (with KSP schema export and AutoMigrations)
- **Networking**: Retrofit 3 + OkHttp 5 + `kotlinx.serialization`
- **Camera & ML**: CameraX + [Google ML Kit Barcode Scanning](https://developers.google.com/ml-kit/vision/barcode-scanning)
- **Navigation**: Jetpack Compose Navigation
- **Architecture Pattern**: MVVM with reactive `Flow` data streams

---

## 🚀 Getting Started

1. Clone the repository and open the project in Android Studio.
2. Build and run the app or execute Gradle commands:
   ```bash
   ./gradlew assembleDebug
   ```

---

## ⚙️ Cloud Sync Setup (JSONBin.io)

1. Create a free account on [JSONBin.io](https://jsonbin.io).
2. Generate an **Access Key** or **Master Key** under **API Keys**.
3. Create a new Bin (or let Consumely initialize a new Bin ID).
4. In Consumely, tap the **Settings** gear icon in the top-right corner, enter your **Access Key** and **Bin ID**, and tap **Sync Now**.

---

## 📜 License

Distributed under the **Apache License 2.0**. See [`LICENSE`](LICENSE) for more details.
