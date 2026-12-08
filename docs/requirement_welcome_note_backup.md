# Requirement: Welcome note on new install

## Goal
On a fresh install, create one Welcome note automatically that explains the app's features.

## Requirements
1. Title "Welcome to Notes!". Body lists this app's features: voice notes/recording, note backgrounds (skins), drawing, text styles (bold/italic/underline), reminders, password lock, bookmark/category.
2. Ends with a 2-item checklist (e.g. "Create your first note", "Set a reminder"); one item pre-checked.
3. Own wording (not copied). English only (string resources, English fallback for all languages).
4. No image/illustration.
5. Only on NEW install (not on update), created once.
6. App never deletes/recreates it; if the user deletes it, it stays deleted.
7. Normal note (not pinned/bookmarked).

## Edge cases
- Kill during first launch: no duplicate (flag set only after the note is saved).
- Save failure: no crash; flag stays unset so it retries next launch.

## Out of scope
Illustration, Remote Config control, translations.

## Open questions
None.
