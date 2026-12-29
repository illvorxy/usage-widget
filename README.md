# usage-widget

A tiny, single-purpose Android app: an Apple Screen Time-style home-screen
widget. Square card, dark iOS-gray with a gradient edge highlight, hourly
stacked bar chart on Apple's 60m grid, top-3 apps in Apple rank colours.

The companion app shows the full breakdown: total, top 3, everything else,
yesterday delta, pickups, an hourly activity graph, and every app used
today with icons and proportional bars.

## Why it's tiny

- Pure Java, zero dependencies — no AndroidX, no Compose, no network.
- The widget is one square bitmap rendered with Canvas and shown
  `fitCenter`, so it stays perfectly square and never stretches, whatever
  cell shape the launcher gives it (some launchers stretch 2x2 wider
  than tall; the card just centres).
- APK is ~29 KB.

## Data

`UsageStatsManager`: today's foreground time since midnight (launcher and
SystemUI excluded), hourly split from resume/pause events, yesterday's
total from events (daily buckets overlap into today, so buckets lie).
Requires the usage-access grant; the app walks you to the right settings
screen. Nothing leaves the device.

## Build

GitHub Actions builds a signed release APK on every push to `main`
(signing key lives only in CI secrets). Locally: JDK 17 + Gradle 8.9,
`gradle assembleRelease` (unsigned without the keystore env vars).

## License

MIT
