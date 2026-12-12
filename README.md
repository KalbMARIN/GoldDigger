# Gold Digger

An Android app for tracking a personal portfolio of precious metals — gold, silver and platinum —
bought in Belarusian roubles. It records each purchase, values the holdings at the National Bank of
the Republic of Belarus (NBRB) rate or at your bank's buyback rate, and shows how the market price
moved against what you paid.

<p align="center">
  <img src="screenshots/03_portfolio.png" width="19%" alt="Portfolio" />
  <img src="screenshots/05_chart.png" width="19%" alt="Price chart" />
  <img src="screenshots/02_add_purchase.png" width="19%" alt="New purchase" />
  <img src="screenshots/04_buyback_rate.png" width="19%" alt="Bank buyback rate" />
  <img src="screenshots/01_empty.png" width="19%" alt="Empty state" />
</p>

## Features

- **Three metals.** A separate portfolio for gold, silver and platinum, switched at the top of the screen.
- **Portfolio summary.** Total weight, current value, profit or loss in BYN and percent, total spent
  and the weighted average price per gram — the break-even price.
- **Two valuation rates.** The official NBRB rate is loaded from the
  [NBRB public API](https://api.nbrb.by/); the bank buyback rate is entered by hand. When a buyback
  rate is set, the portfolio is valued at it, since that is what a bank would actually pay.
- **Price chart.** NBRB price history for 1M, 6M, 1Y or all time, with each purchase plotted as a
  point and the average price drawn as a dashed line.
- **Purchases.** Add a purchase with date, weight and price per gram; tap to edit, or swipe it away with undo.
- **Backup and restore.** Export all purchases to a JSON file and import them back; purchases
  already in the app are skipped, so importing the same file twice adds nothing.
- **Local data.** Purchases and the buyback rate are stored on the device; only the NBRB rates
  come from the network.
- **English and Russian** interface.

## Tech stack

| Area | Libraries |
|---|---|
| UI | Jetpack Compose, Material 3 |
| Architecture | Clean Architecture, MVVM, unidirectional data flow |
| DI | Hilt |
| Async | Kotlin Coroutines, Flow |
| Storage | Room, DataStore |
| Network | Retrofit, OkHttp, kotlinx.serialization |
| Tests | JUnit 4, kotlinx-coroutines-test, Turbine, Robolectric, MockWebServer, Compose UI tests |
| Build | Gradle version catalog, convention plugins in `build-logic`, R8 for release builds |

Minimum SDK 24 (Android 7.0), target SDK 35. `java.time` is used on older devices through core
library desugaring.

## Architecture

The project is split into three Gradle modules with dependencies pointing inwards:

```
app  ──▶  data  ──▶  domain
 └───────────────────▲
```

- **`:domain`** — pure Kotlin, no Android dependencies. Models, repository interfaces, use cases
  and `PortfolioCalculator`, which does all the money math in `BigDecimal`.
- **`:data`** — repository implementations: Room for purchases, DataStore for the buyback rate,
  Retrofit for the NBRB API, and mappers between storage, network and domain models.
- **`:app`** — Compose UI, `ViewModel` with a single UI state and one-off events, chart model
  building and number and date formatting.

Shared build configuration lives in convention plugins under `build-logic/`.

## Tests

About 220 unit tests across the layers — domain calculations and use cases, repositories against
an in-memory database and a mock server, the `ViewModel`, chart building and formatting — plus
instrumented Compose UI tests.

```bash
./gradlew test
```

```bash
./gradlew connectedAndroidTest
```

## Building

Requires JDK 21 and the Android SDK.

```bash
./gradlew :app:installDebug
```
