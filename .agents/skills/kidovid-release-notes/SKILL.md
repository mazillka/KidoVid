---
name: kidovid-release-notes
description: Write human-friendly release notes and comments for KidoVid releases. Use when preparing a version tag, writing Google Play "What's new" text, a GitHub Release description, a tag message, or summarizing what changed since the last release for parents and non-technical readers.
---

# KidoVid Release Notes

Explain what changed for the people who use the app (parents and kids), not for the people who built it.

## Gather the facts

1. Find the previous release tag (`git tag --sort=-creatordate`) and list changes since it: `git log <prev>..HEAD --format="%s%n%b"` and the diff of user-visible files (screens, strings, settings).
2. Keep only changes a user can notice. Skip refactors, dependency bumps, CI, tests, and skills unless they changed behavior (for example a new Android version requirement).
3. Never invent features. If a change is unclear, read the code or ask.

## Write for humans

- Lead with the biggest benefit. Use plain words: "Pick a picture for each category", not "category image mapping".
- One short sentence per change, starting with a verb. Group as **New**, **Improved**, **Fixed** when there are more than three items.
- Mention parental-control and safety changes clearly, because parents care most about them (time limits, hidden folders, the parent gate).
- No jargon, ticket numbers, class names, commit hashes, or internal terms.
- Be honest about fixes ("Fixed watch time counting paused videos") and never promise things not shipped.
- Friendly but calm tone. No hype, no excessive emojis (one or none).

## Outputs

- **Google Play "What's new":** at most 500 characters per language. Provide every language the app ships: `en-US`, `es-419`, `uk`, `ru-RU`. Translate naturally, do not transliterate. Check the character count before finalizing.
- **GitHub Release body:** short intro sentence plus the grouped list. The release workflow currently auto-generates notes; paste the human version over them when you want better wording.
- **`CHANGELOG.md`:** the same human text, newest first, under a heading per release (`## 22 - 2026-12-11`) with **New / Improved / Fixed** groups. Keep a `## Coming next` section for unreleased work and rename it when tagging. Leave out tests, CI, skills and refactors.
- **Existing GitHub Releases:** the workflow only generates a "Full Changelog" link. After a release is published, paste the matching changelog section over it with `gh release edit v<number> --notes-file <file>`, keeping the compare link at the end. Do this only when the user asks.
- **Tag message / commit:** one summary line, then a blank line, then bullets if needed.

## Example (Play, en-US)

```
New: choose a picture for each category.
Improved: the watch-time report now counts only time a video is actually playing.
Fixed: removed folders now disappear from your library right away.
Fixed: the daily time limit can no longer be reset by changing the phone's clock.
```

## Before finishing

- Does each line describe something a parent would notice?
- Are all four languages present and under 500 characters?
- Is anything promised that is not in this version?
- Report the final text and where it should be pasted (Play Console release notes or the GitHub Release). Publishing is the user's call; do not push tags or edit live releases unless asked.
