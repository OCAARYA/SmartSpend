<p align="center">
  <img src="app/src/main/res/drawable-nodpi/smartspend_app_icon.png" alt="SmartSpend app icon" width="120" />
</p>

<h1 align="center">SmartSpend</h1>

<p align="center"><strong>Your friendly money buddy!</strong></p>
<p align="center">Mobile Application Development - Final Project</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Language-Java%2011-ED8B00" alt="Java 11" />
  <img src="https://img.shields.io/badge/UI-XML-blue" alt="XML" />
  <img src="https://img.shields.io/badge/Backend-Firebase%20Auth%20%26%20Firestore-FFCA28?logo=firebase" alt="Firebase" />
  <img src="https://img.shields.io/badge/Min%20SDK-24-brightgreen" alt="Minimum SDK 24" />
</p>

## About the Project

SmartSpend is a native Android personal finance management application designed to help university students manage their allowances and daily expenses. It allows users to record income and expenses, organize monthly budgets, calculate a recommended daily spending limit, and review their financial activities.

The application is developed using **Java** and **XML** in **Android Studio**. **Firebase Authentication** manages user accounts, while **Cloud Firestore** stores user profiles and financial data.

## Main Features

| Feature | Description |
| --- | --- |
| User Authentication | Register, log in, log out, and request a password reset using email and password authentication. |
| Dashboard | View available balance, total income, total expenses, budget progress, Safe-to-Spend information, and recent transactions. |
| Income and Expense Management | Add, edit, and delete income or expense records, including amount, category, date, and note. |
| Transaction History | Review, search, and filter previously recorded transactions. |
| Monthly Budget | Create, edit, and delete monthly spending limits by category and monitor budget usage. |
| Safe-to-Spend | Calculate a recommended daily spending limit using available balance, reserved essential expenses, and the days remaining until the next allowance. |
| Spending Simulator | Explore how a planned expense may affect the estimated daily spending limit. |
| Financial Analytics | Review financial summaries, spending by category, and spending trends through charts. |
| Profile and Personalization | View account information and switch between Light Mode and Dark Mode. |
| Onboarding | Introduce first-time users to the main purpose and features of the application. |

## Safe-to-Spend Calculation

The application uses the following formula:

```text
Daily Spending Limit =
(Available Balance - Reserved Essential Expenses) / Remaining Days
```

For example, if the available balance is **Rp2.625.000**, reserved essential expenses are **Rp500.000**, and there are **29 days** remaining until the next allowance:

```text
(Rp2.625.000 - Rp500.000) / 29 = approximately Rp73.276 per day
```

The result is an estimate to help users plan their daily spending. It is not financial advice.

## Technology Stack

| Component | Technology |
| --- | --- |
| Development Environment | Android Studio |
| Platform | Native Android application |
| Programming Language | Java (Java 11 source and target compatibility) |
| User Interface | XML layouts, AndroidX, and Material Components |
| Authentication | Firebase Authentication (Email/Password) |
| Cloud Database | Cloud Firestore |
| Build System | Gradle Wrapper with Kotlin DSL build files |
| Unit Testing | JUnit |
| Instrumented Testing Support | AndroidX Test and Espresso |
| Minimum Android Version | Android 7.0 (API 24) |
| Compile SDK | API 37 |
| Target SDK | API 37 |

## Application Workflow

1. The application opens with the Splash Screen.
2. First-time users view the onboarding screens and continue to the Welcome screen.
3. Users can register a new account or log in with an existing account.
4. After successful authentication, users enter the Dashboard.
5. Users can access the main features: Add Transaction, Budget, Safe-to-Spend, Analytics, Transaction History, and Profile & Settings.
6. Users can log out from Profile & Settings.
7. Returning users with an active authenticated session are directed to the Dashboard; users who have logged out are directed to the Login screen.

## Firestore Data Structure

The application's financial data is organized under each authenticated user's UID:

```text
users/{uid}
├── name
├── email
├── transactions/{transactionId}
│   ├── type
│   ├── amount
│   ├── category
│   ├── date
│   ├── note
│   ├── priority       (expense records)
│   └── essential      (expense records)
├── budgets/{period_category}
│   ├── category
│   ├── limitAmount
│   └── period
└── settings
    ├── finance
    │   ├── reservedExpenses
    │   └── nextAllowanceDate
    └── budgetMeta
        └── carriedPeriod
```

Dashboard summaries, analytics, and notifications are derived from the existing user, transaction, budget, and settings data; they do not require separate collections for each screen.

## Project Structure

```text
SmartSpend/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/example/smartspend/  # Java activities and helper classes
│   │   │   ├── res/                          # XML layouts, drawables, fonts, and values
│   │   │   └── AndroidManifest.xml
│   │   ├── test/                             # Local unit tests
│   │   └── androidTest/                      # Instrumented test source
│   ├── build.gradle.kts
│   └── google-services.json                  # Firebase Android configuration
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
└── README.md
```

## Getting Started

### Prerequisites

- Android Studio with support for the Android Gradle Plugin and Gradle version used by this project.
- Android SDK Platform API 37 installed.
- A compatible Gradle JDK configured in Android Studio.
- An Android emulator or physical device running Android 7.0 (API 24) or later.
- Internet access for Firebase Authentication and Cloud Firestore.

### Clone the Repository

```bash
git clone https://github.com/OCAARYA/SmartSpend.git
cd SmartSpend
```

Open the cloned project folder in Android Studio, allow Gradle Sync to finish, and install any SDK components requested by Android Studio.

### Firebase Configuration

The app uses Firebase Authentication and Cloud Firestore. To connect the application to a Firebase project:

1. In the Firebase Console, create or select a Firebase project.
2. Register an Android app using the package name `com.example.smartspend`.
3. Enable **Email/Password** under Firebase Authentication sign-in providers.
4. Create a Cloud Firestore database.
5. Download the matching `google-services.json` file and place it in the project's `app/` directory, replacing the existing file only when configuring a different Firebase project.
6. Configure Firestore Security Rules so authenticated users can access only their own data under `users/{uid}` and its subcollections.

Do not use unrestricted test-mode Firestore rules for real user data. Never commit Firebase service-account private keys, Admin SDK credentials, passwords, or signing keystores. The client configuration file `google-services.json` is specific to the Firebase project; database access must be protected by Firestore Security Rules.

### Run the Application

1. Open the project in Android Studio.
2. Wait for Gradle Sync to complete.
3. Select an emulator or connect an Android device (Android 7.0 / API 24 or later).
4. Click **Run** to build and launch the app.

## Build and Tests

Run these commands from the project root.

**Windows (PowerShell):**

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

**macOS / Linux:**

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

To run instrumented tests, start an emulator or connect a device first, then run:

**Windows (PowerShell):**

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

**macOS / Linux:**

```bash
./gradlew connectedDebugAndroidTest
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The project contains local unit tests for currency formatting/parsing and Safe-to-Spend calculations. Instrumented test sources are also included under `app/src/androidTest/`.

## Project Team

| Name | Role |
| --- | --- |
| Fina Maulida | Project Member |
| Oca Arya Darma | Project Member |

**Course:** Mobile Application Development  
**Study Program:** Informatics  
**University:** President University  

## Academic Project

This application was developed as a Mobile Application Development final project. It demonstrates the implementation of native Android development, Activity navigation, form components, Firebase integration, user interface design, and application testing in a practical student finance management application.

---

<p align="center"><strong>SmartSpend - Your friendly money buddy!</strong></p>
