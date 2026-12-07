# Requirement: Separate inter ads for click / open / back

## Goal
Split inter ads into 3 types: click, open, back. Each has its own on/off switch, its own day-wise interval and its own last-shown timer.

## Requirements
1. Remote Config booleans: `inter_click_enabled`, `inter_open_enabled`, `inter_back_enabled`.
2. Remote Config interval maps (format `"1": 300, ..., "default": 120`): `inter_interval_by_day` (click), `inter_open_interval_by_day` (open), `inter_back_interval_by_day` (back).
3. Each type keeps its own last-shown timer; showing one type does not reset the others.
4. Back inter: system back button and toolbar back arrow, in all screens.
5. Switch false => that type never shows; others unaffected.
6. Keys exist in every paid/normal block (no fallback logic needed, but missing key must not crash: switch default true, interval default 120s).
7. Add the new keys to `ad_config.json` and `ad_config_debug.json`.

## Edge cases
- Missing/empty key must not crash.
- Back pressed and inter not ready: normal back, user is not blocked.
- No double back / crash after back inter closes.

## Out of scope
Native/banner/app-open ads, ads_by_day logic, other improvements.

## Open questions
None.
