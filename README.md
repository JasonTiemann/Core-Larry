# Core Larry

Android app (Kotlin, Jetpack Compose) that tracks anything you can log, imports Google Health Connect data,
and finds correlations between everything, including delayed effects. All data stays on the device.

## Open and run

1. Install Android Studio (Ladybug or newer) with JDK 17+ and the Android SDK 35.
2. Open this folder. Android Studio will download Gradle 8.10.2 on sync.
   To use the command line, run `gradle wrapper` once to generate `gradlew` and the wrapper jar.
3. Run the `app` configuration on a device or emulator with Health Connect (built in on Android 14+).
4. Math tests (pure JVM, no device needed): `./gradlew :core:analysis:test`

## Modules

| Module | Purpose |
| --- | --- |
| `app` | Navigation shell, Hilt setup, WorkManager jobs |
| `core:model` | `Tracker`, `Entry`, `CorrelationResult` (pure Kotlin) |
| `core:analysis` | Resampling, statistics, lags, FDR correction (pure Kotlin, no Android) |
| `core:data` | Room database, repositories, backup/export, settings, `AnalysisService` |
| `core:health` | Health Connect permissions, record mapping, incremental sync |
| `feature:log` | Quick-log screen and the one-tap Glance widget |
| `feature:trackers` | Create/edit trackers; Health Connect and backup screen |
| `feature:charts` | Timeline per tracker (Vico) |
| `feature:insights` | Ranked correlations with scatter and lag charts |

## How the analysis works

1. Each tracker becomes one value per calendar day. Missing days stay missing; event-style trackers are 0 only on
   days you logged something.
2. The test depends on the pair of types: Spearman (number/number), point-biserial plus Cohen's d (yes-no/number),
   phi (yes-no/yes-no), and an event-window test with a permutation p-value.
3. Lags 0 to 7 days are tested in both directions.
4. Guards against false positives: minimum 14 shared days, effective sample size for autocorrelated data,
   a permutation veto, optional detrending, and Benjamini-Hochberg FDR correction (q < 0.1).

Tunable settings live in `AnalysisConfig`.

## Health Connect

Enable record types on the Data tab, then grant access. First sync reads 90 days of history; later syncs use the
changes token. Background reads need the extra `READ_HEALTH_DATA_IN_BACKGROUND` permission, so the app also
syncs whenever it opens.
