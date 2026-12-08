# Requirement: Reminders empty-state animation

## Goal
When the Reminders tab has no reminders, show a looping Lottie animation plus a short guide text that explains what the Reminder feature does.

## Requirements
1. Reminders list empty (and no search text) -> show the animation + guide text instead of the old "No upcoming reminders" / "Notes with reminders will appear here" labels.
2. Lottie file `res/raw/reminder_empty_anim.json`, loops, 4.5 s, 720x675.
3. Same visual language as the onboarding animations: the onboarding phone frame, a real app screenshot inside it, and floating white pills with a purple icon + purple bold text.
4. Beats: note screen fades in -> pill "Set a time" (left) -> purple "Today, 9:00 AM" reminder chip pops onto the note -> pill "Get notified" (right) -> notification card slides down into the phone -> pill "Never forget" (top) -> hold -> fade out -> loop.
5. Guide text under the animation:
   - title `reminder_empty_title`: "Never forget an important note"
   - desc `reminder_empty_desc`: "Add a reminder to any note and we will notify you on time, so nothing slips away."
6. When a reminder note exists the whole empty state is hidden and the list shows.

## Edge cases
- Search with no result: do NOT show the empty state (list simply empty).
- Must not overlap the bottom nav / ad.

## Out of scope
Other tabs' empty screens, editor animations, translations of the two new strings.

## Open questions
None.
