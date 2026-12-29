# Usage — Screen Time widget

Smallest possible Android app with one job: an Apple-style Screen Time
home-screen widget (today's total, stacked rank-colour bar, top 3 apps).

- Pure Java, zero dependencies, no AndroidX, no Compose, no network.
- Visuals after the HyperOS calendar widget: deep indigo frosted panel,
  diagonal light band, warm wallpaper bleed, hairline rim. RemoteViews
  cannot do real backdrop blur, so the light is baked into the drawable.
- Two responsive layouts (wide + square) because Xiaomi's launcher
  stretches a 2x2 widget wider than tall.
- Data: UsageStatsManager, today since midnight. Needs usage-access grant.

Build: GitHub Actions (`assembleRelease` + `assembleDebug`).
