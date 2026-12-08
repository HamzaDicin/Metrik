# Metrik — Construction Quantity Estimator · Métré & Estimation

Offline-first Android app for construction quantity take-off, Bills of Quantities
(BOQ / DQE), cost estimation and site reports. Kotlin, Jetpack Compose, Material 3,
Clean Architecture + MVVM, Hilt, Room, DataStore. English and French.

![Metrik](docs/metrik-logo.jpg)

## Modules

| Module    | Kind              | Contents |
|-----------|-------------------|----------|
| `:domain` | Pure Kotlin / JVM | Engineering formulas (`calculator`), currency catalog and formatter (`currency`), models and repository interfaces (`model`). No Android dependency, enforced by the module type. |
| `:app`    | Android app       | Compose UI, navigation, theme, Room + DataStore data layer, Hilt DI, export engine. |

```
Metrik/
├── build.gradle.kts · settings.gradle.kts · gradle/libs.versions.toml
├── domain/src/main/kotlin/com/metrik/domain/
│   ├── calculator/            # Phase 2: concrete, rebar, masonry, earthworks, finishes, converters
│   ├── currency/              # Currency, CurrencyCatalog (60+ incl. DJF), CurrencyFormatter
│   └── model/                 # UserPreferences, CalculatorType, WorkPhase, PreferencesRepository
├── domain/src/test/…          # JUnit 5 tests
└── app/src/main/
    ├── java/com/metrik/app/
    │   ├── MetrikApplication.kt · MainActivity.kt · MainViewModel.kt
    │   ├── data/preferences/  # DataStore settings, in-app LanguageManager
    │   ├── di/                # Hilt modules (interfaces bound here → Supabase-ready)
    │   ├── navigation/        # Type-safe routes, bottom bar, NavHost
    │   └── ui/                # theme/, components/, home/, calculators/, projects/, settings/
    └── res/                   # values/ (EN), values-fr/ (FR), launcher icon, splash
```

## Build

Requirements: JDK 17+ and the Android SDK (platform 35, build-tools 35).

```bash
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew :domain:test :app:testDebugUnitTest   # unit tests (JUnit 5)
./gradlew :app:assembleDebug                    # app/build/outputs/apk/debug/
```

## Roadmap

- [x] **Phase 1** — Gradle setup, architecture, Light/Dark/Sunlight theme, currency catalog + formatter, navigation shell, EN/FR switcher, settings
- [ ] **Phase 2** — Calculator engine + unit tests
- [ ] **Phase 3** — Room database, price book seed, repositories
- [ ] **Phase 4** — Calculator screens with Canvas diagrams, projects / BOQ, master material list, price book
- [ ] **Phase 5** — PDF / CSV / WhatsApp export, full translations
- [ ] **Phase 6** — QA, lint, signed release
