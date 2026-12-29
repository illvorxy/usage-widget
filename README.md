# Usage — Screen Time widget

Smallest possible Android app with one job: a 1:1 Apple Screen Time
home-screen widget. Square card, simple black transparency, avatar +
total, hourly stacked bar chart, top-3 legend in Apple rank colours.

- Pure Java, zero dependencies, no AndroidX, no Compose, no network.
- The widget is one square bitmap (fitCenter), so it stays perfectly
  square and never stretches, whatever cell shape the launcher gives it
  (Xiaomi stretches 2x2 wider than tall; the card just centres).
- Data: UsageStatsManager, today since midnight, hourly from
  resume/pause events. Needs usage-access grant.

Build: GitHub Actions, signed release APK (persistent CI signing secret).
