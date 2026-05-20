# AI Semantic Logger

**AI Semantic Logger** is a high-performance Android utility designed to visualize and analyze
large-scale log data. It leverages modern Android development practices to provide a seamless
experience for developers and SREs to parse through thousands of log entries, with specialized
support for identifying AI-generated content.

## 🚀 Key Features

- **Semantic Log Analysis**: Advanced filtering by severity (`DEBUG`, `INFO`, `WARN`, `ERROR`,
  `FATAL`) and context-specific tags.
- **AI Origin Detection**: Dedicated semantic layer to differentiate between system-generated and
  AI-model-generated logs, allowing for isolated debugging of LLM outputs.
- **Real-time Analytics**: Dynamic severity distribution mapping that updates instantly as filters
  are applied.
- **Optimized Search**: High-performance, debounced text search (300ms) across messages, tags, and
  severity levels.
- **Deep Metadata Inspection**: Bottom-sheet detail views exposing technical metadata, including
  latency metrics and execution origin.
- **Reactive UI**: Built entirely with Jetpack Compose, featuring a robust MVI (Model-View-Intent)
  architecture for predictable state management.

## 🏗 Architecture & Design

The project follows **Clean Architecture** principles and is modularized by layer and feature to
ensure high maintainability and testability:

- **`:app`**: Application entry point, Hilt dependency graphs, and navigation hosting.
- **`:feature:logs`**: Feature module containing the log viewer UI, MVI components (`LogsViewModel`,
  `LogsContract`), and Compose layouts.
- **`:core:domain`**: Core business logic, featuring platform-independent Use Cases and Domain
  Models.
- **`:core:network`**: Data acquisition layer utilizing Retrofit for fetching remote log datasets (
  JSON) with Kotlinx Serialization.

## 🛠 Tech Stack

- **Language**: 100% Kotlin
- **UI Framework**: Jetpack Compose
- **Concurrency**: Kotlin Coroutines & Flow
- **Dependency Injection**: Hilt
- **Networking**: Retrofit & OkHttp
- **Serialization**: Kotlinx Serialization
- **Date/Time**: Kotlinx Datetime
- **Architecture Pattern**: MVI (Model-View-Intent)

## 🚦 Getting Started

### Prerequisites

- Android Studio Ladybug | 2024.2.1 or newer
- JDK 17
- Android SDK 34 (Target)

### Installation

1. Clone the repository:
   ```bash
   git clone https://github.com/your-username/AISemanticLogger.git
   ```
2. Open in Android Studio.
3. Allow Gradle to sync and download dependencies.
4. Run the `:app` configuration on your device or emulator.

## 🧪 Quality Assurance

The project maintains a focus on business logic reliability. Use cases like log filtering and
distribution calculations are covered by unit tests.

To run the tests:

```bash
./gradlew :core:domain:test
```

---
*Built with precision for the modern Android ecosystem.*
