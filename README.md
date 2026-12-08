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
│   ├── calculator/            # common/, concrete/, rebar/, masonry/, earthworks/, finishing/, roofing/, convert/
│   ├── cost/                  # CostEngine: waste, labour, contingency, tax (BigDecimal)
│   ├── currency/              # Currency, CurrencyCatalog (60+ incl. DJF), CurrencyFormatter
│   ├── model/                 # UserPreferences, CalculatorType, WorkPhase, PreferencesRepository
│   ├── project/               # Project, BoqItem, repository interfaces
│   └── pricebook/             # PriceItem, PackUnit, DefaultPriceBook
├── domain/src/test/…          # JUnit 5 tests
└── app/src/main/
    ├── java/com/metrik/app/
    │   ├── MetrikApplication.kt · MainActivity.kt · MainViewModel.kt
    │   ├── data/db/           # Room entities, DAOs, MetrikDatabase, Migrations
    │   ├── data/repository/   # Local* repositories (swap for a synced implementation later)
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
./gradlew :domain:test :app:testDebugUnitTest   # unit, Robolectric DB and Compose UI tests
./gradlew :app:lintDebug                        # Android lint: any warning fails the build
./gradlew :app:assembleDebug                    # app/build/outputs/apk/debug/
```

CI (`.github/workflows/android.yml`) runs the tests, lint and a debug build on every push and pull request.

## Release

The app is fully offline: the release APK asks for no permission (no internet, no storage).
Release builds are shrunk and obfuscated with R8; keep `app/build/outputs/mapping/release/mapping.txt`
of each published version to read crash stack traces.

### 1. Create the upload key (once)

```bash
mkdir -p ../keys
keytool -genkeypair -v -keystore ../keys/metrik-upload.jks -alias metrik \
  -keyalg RSA -keysize 4096 -validity 10000
```

Keep the `.jks` file and its passwords outside the repository and backed up: without them you
cannot publish updates. With Google Play App Signing, this is only the *upload* key and Google can reset it.

### 2. Point Gradle at it

Either copy `keystore.properties.example` to `keystore.properties` (git-ignored) and fill it in, or set
`METRIK_KEYSTORE_FILE`, `METRIK_KEYSTORE_PASSWORD`, `METRIK_KEY_ALIAS` and `METRIK_KEY_PASSWORD`.
Without either, release builds are produced unsigned.

### 3. Build

```bash
# bump versionCode (+1) and versionName in app/build.gradle.kts first
./gradlew :domain:test :app:testDebugUnitTest :app:lintDebug
./gradlew :app:bundleRelease     # app/build/outputs/bundle/release/app-release.aab  -> Google Play
./gradlew :app:assembleRelease   # app/build/outputs/apk/release/app-release.apk     -> direct install / sideload
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

### 4. Release from CI (optional)

Add the repository secrets `METRIK_KEYSTORE_BASE64` (`base64 -w0 metrik-upload.jks`), `METRIK_KEYSTORE_PASSWORD`,
`METRIK_KEY_ALIAS` and `METRIK_KEY_PASSWORD`, then push a tag such as `v1.0.0`: the workflow builds the signed
APK and App Bundle and attaches them, with the R8 mapping, as build artifacts.

### Before publishing: check on a real device

Robolectric covers the screens and flows, but these use the real Android stack and should be tried once per release
on a phone, with the **release** build:

- Create a project, add a few calculations, set prices, then **Export → Open PDF**, **Share PDF** to WhatsApp, and **Save PDF** to Downloads.
- **Share spreadsheet (CSV)** and open it in Excel or Google Sheets (French: columns split on `;`, decimal commas).
- **Send summary on WhatsApp** (with and without WhatsApp installed).
- Pick a company logo from the gallery and check it on the PDF.
- Switch language EN ↔ FR, the theme (Light / Dark / Sunlight) and units; rotate the phone in a calculator.

## Roadmap

- [x] **Phase 1** — Gradle setup, architecture, Light/Dark/Sunlight theme, currency catalog + formatter, navigation shell, EN/FR switcher, settings
- [x] **Phase 2** — Calculator engine (concrete, rebar, masonry, earthworks, plaster, tiling, paint, roofing, converters, cost engine, material roll-up) + 114 JUnit 5 tests
- [x] **Phase 3** — Room database (projects, BOQ items + materials, price book, custom currencies), exported schema + migration test, repositories behind domain interfaces, project costing, price book seeding; Robolectric DB tests
- [x] **Phase 4** — Calculator screens with live Canvas diagrams, unit badges and inline EN/FR validation; save / edit BOQ lines; projects (active / archived, duplicate, editor); BOQ by phase with custom lines; master material list with packs and prices; cost summary; price book; custom currencies; quick converters and steel table
- [x] **Phase 5** — PDF estimate / take-off (company header and logo, BOQ by phase, material list, cost summary, amount in words, page numbers), CSV for Excel, WhatsApp summary, save to device, company profile, complete EN/FR
- [x] **Phase 6** — QA: lint clean and strict (warnings fail the build), French / dark / large-text tour of every screen, state kept across recreation, accessibility labels; R8 keep rules; signed release (keystore file or CI secrets, v2 + v3 signatures), App Bundle, GitHub Actions CI

## Formulas (Phase 2)

| Module | Formula |
|---|---|
| Concrete | dry = wet × 1.54; ratio c:s:g → cement = dry·c/Σ × 1440 kg/m³; dosage → cement = kg/m³ × wet, sand 0.4 m³ + gravel 0.8 m³ per m³; water = cement × w/c |
| Trapezoidal footing | base block + prismoidal frustum h/6·(A1 + A2 + 4Am) |
| Staircase | n·(R·T/2)·w + n·√(R²+T²)·t·w |
| Rebar | kg/m = d²/162.2; links = 2(b−2c) + 2(h−2c) + 2·max(10d, 75 mm); 12 m bars by cutting pattern, 50d laps beyond 12 m |
| Masonry | blocks/m² = 1/((l+j)(h+j)); mortar = A·t·(1 − l·h/((l+j)(h+j))) × 1.33 |
| Earthworks | loose = bank × (1 + swell); backfill loose = compacted × compaction factor |
| Plaster | dry = A × e × 1.27; cement = dry/(1+n) × 1440 |
| Tiling | tiles = A(1+w)/((l+g)(w+g)); grout kg/m² = (L+W)/(L·W)·T·J·1.6 |
| Paint | L = A × coats / coverage |
| Roofing | slope factor = 1/cos θ; sheets per run = ⌈(D − o)/(S − o)⌉ |
| Costs | line = qty(1+waste)·price; labour flat or %; contingency on subtotal; TVA on subtotal + contingency |

Every default (densities, dry factors, w/c, bag size, waste) is an editable input.
Invalid input returns field-level errors (`CalcResult.Invalid`); calculators never throw.

## Data (Phase 3)

| Table | Holds |
|---|---|
| `projects` | name, client, location, date, notes, currency, archived, labour / contingency / tax settings, `uuid` |
| `boq_items` | phase (lot), calculator type + input JSON (re-editable) or a hand-priced custom line, `uuid` |
| `boq_materials` | materials each calculation produces, in base units (kg, m³, L, m², pcs) |
| `price_items` | unit prices per currency: pack unit + size (bag 50 kg, bucket 20 L, tonne, 12 m bar…) |
| `custom_currencies` | user-defined currencies |

Every record that would sync carries a `uuid` and `updated_at`, so a Supabase
implementation can be bound in `DataBindingsModule` without changing callers.
Schema changes: bump `MetrikDatabase.VERSION`, add a migration to `Migrations.ALL`;
`MigrationTest` checks every exported schema in `app/schemas/` migrates cleanly.

The default price book lists every material with **price 0**: local prices vary too
much to ship defaults, so they are entered once in the Price Book screen.

## Export (Phase 5)

From a project, **Export** offers:

| Output | What it contains |
|---|---|
| PDF (open, share, save) | A4 estimate: company name, logo and contacts; project details; BOQ by phase; material list with packs to buy, unit prices and amounts; cost summary (labour, contingency, tax); amount in words (EN / FR); notes; footer text; "Page x of y" |
| CSV (share, save) | Same content for Excel / Sheets: UTF-8 with BOM, `;` and decimal commas in French, `,` in English, plain numbers, formula injection neutralised |
| WhatsApp / text | Short summary with materials, quantities to buy and totals, using WhatsApp `*bold*` |

Switch **Include prices** off to produce a quantity take-off (no prices or totals), e.g. to ask suppliers for quotes.
The company profile (Settings → Company profile) supplies the header and footer.

Report content is built in the pure `domain` module (`ReportBuilder`, `CsvWriter`, `WhatsAppText`, `AmountInWords`), so it is unit-tested without Android;
the app only lays it out (`PdfReportRenderer`, with `android.graphics.pdf.PdfDocument`) and shares files through a `FileProvider` (no storage permission).
To look at rendered pages while working on the layout:

```bash
./gradlew :app:testDebugUnitTest --tests '*PdfReportTest*' -Pmetrik.shots=/tmp/pdf   # writes PNGs of each page
```

