# Requirement: Reminders, Bookmark & Archive empty-state animations

## Goal
When the Reminders tab has no reminders, show a looping Lottie animation plus a short guide text that explains what the Reminder feature does.

## Requirements
1. Reminders list empty (and no search text) -> show the animation + guide text instead of the old "No upcoming reminders" / "Notes with reminders will appear here" labels.
2. Lottie file `res/raw/reminder_empty_anim.json`, loops, 4.5 s, square 720x720, shown in a 260dp x 260dp view.
3. Same visual language as the onboarding animations: the onboarding phone frame, a real app screenshot inside it, and floating white pills with a purple icon + purple bold text.
4. Beats: note screen fades in -> pill "Set a time" (left) -> purple "Today, 9:00 AM" reminder chip pops onto the note -> pill "Get notified" (right) -> notification card drops onto the note (drawn on the main canvas, not inside the phone-screen precomp, so its shadow and corners are never clipped) -> pill "Never forget" (top) -> hold -> fade out -> loop.
5. Guide text under the animation:
   - title `reminder_empty_title`: "Never forget an important note"
   - desc `reminder_empty_desc`: "Add a reminder to any note and we will notify you on time, so nothing slips away."
6. When a reminder note exists the whole empty state is hidden and the list shows.

## Edge cases
- Search with no result: do NOT show the empty state (list simply empty).
- Must not overlap the bottom nav / ad.

## Bookmark tab (same pattern)
7. `res/raw/bookmark_empty_anim.json`, same square 720x720 / 4.5 s / 260dp view.
8. Beats: note fades in -> pill "Tap to save" -> ripple + purple highlight on the real toolbar bookmark icon -> "Bookmarked" chip -> pill "Saved instantly" -> "Saved to Bookmarks" card drops -> pill "Find it fast" -> fade out -> loop.
9. Guide text: `bookmark_empty_title` "Keep important notes within reach", `bookmark_empty_desc` "Bookmark any note and it lands right here, so you never scroll to find it again."

## Archive tab (same pattern)
10. `res/raw/archive_empty_anim.json`, same square 720x720 / 4.5 s / 260dp view.
11. Beats: note fades in -> pill "Tap the menu" -> the real 3-dot popup opens from the toolbar button with the Archive row highlighted -> menu closes, "Archived" chip pops on the note -> pill "Tidy it away" -> "Moved to Archive" card drops -> pill "Restore anytime" -> fade out -> loop.
12. Guide text: `archive_empty_title` "Clear the clutter, keep the notes", `archive_empty_desc` "Archive a note to move it out of your list. It stays safe here and you can restore it anytime."

## Out of scope
Other tabs' empty screens, editor animations, translations of the two new strings.

## Open questions
None.
