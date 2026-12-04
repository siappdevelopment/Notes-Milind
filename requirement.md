# Daily app open ad limit (`app_open_count`)

## Goal
Control how many times per day the app open ad (`open_resume`) shows, from Remote Config.

## Requirements
1. Ads JSON gets a top-level `"app_open_count": 3` (one value for every day).
2. An "app open" = app comes from background to foreground. Cold start / splash is NOT counted and shows no app open ad (as today).
3. At most `app_open_count` ads per local calendar day, at least 24h / `app_open_count` apart (3 -> 8h). An open inside the gap shows nothing.
4. Only an allowed open (the ad may show) counts; skipped opens do not use up the day's count.
5. The count is saved on the device (survives app kill) and resets when the calendar day changes (midnight).
6. Key missing: no limit (today's behaviour). `0`: app open ad off.
7. The ad's own `isEnable`, `ads_enabled` and `ads_by_day` still apply. When those turn the ad off, the count does not go up.
8. Bundled assets get `app_open_count`.

## Edge cases
- Bad value (negative, non-number): no limit.
- Clock set back within the same stored day: count is not reset; only a different calendar date resets it.
- Premium users: no ad, no count.

## Out of scope
- Cold start / splash app open.
- Day-wise count (`app_open_count_by_day`).
- Inter, native, banner ads.

## Open questions
- None.
