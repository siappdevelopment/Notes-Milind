# Day-wise inter ad interval

## Goal
Control the gap between inter ads day-wise from Remote Config.

## Requirements
1. Ads JSON gets a top-level `"inter_interval_by_day": { "1": 300, "2": 240, "3": 180, "default": 120 }` (values in seconds).
2. Day = days since install (install day = 1, midnight rollover), same as `ads_by_day`.
3. Today's day entry is used, else `default`.
4. One shared timer for all inter ads; it starts when any inter is shown.
5. An inter shows only when the timer has elapsed. The `clickCount` logic (inter_bottom_nav, inter_screen_open) is removed, also from the JSON.
6. Cold start resets the timer (first inter shows immediately).
7. `default` is always present in the JSON.
8. Bundled assets get `inter_interval_by_day` too.

## Edge cases
- Key missing, or no entry for today and no `default`: current default 0 (every time).
- Bad value (negative, non-number): skipped, treated as 0.
- `ads_enabled: false` or the unit's own `isEnable: false`: inter never shows.

## Out of scope
- Splash inter and welcome inter are not subject to the interval.
- Native and banner ads.

## Open questions
- None.
