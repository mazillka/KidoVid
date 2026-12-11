---
name: kidovid-pre-commit-verify
description: Run the full local verification gate (unit tests, Android Lint, dev debug build) before committing or releasing KidoVid changes, and fix the lint failures this codebase commonly hits. Use before any commit or PR, when `assemble*Release` fails on lintVital, or after adding strings, Compose code, or Room entities.
---

# KidoVid Pre-Commit Verify

Release builds run `lintVital` and fail on lint *errors*, so check lint locally before it breaks `assembleProdRelease` or the Play deploy workflow.

## Gate

Run in one Gradle invocation from the repo root:

```powershell
.\gradlew.bat :app:detekt :app:testDevDebugUnitTest :app:lintDevDebug :app:assembleDevDebug -q
```

Then run the repo checks (the same ones CI runs in `repo-checks.yml`):

```powershell
python scripts/check_fake_tests.py; python scripts/check_localization.py; python scripts/check_store_and_site.py
```

Read failures from `app/build/intermediates/lint_intermediate_text_report/devDebug/lintReportDevDebug/lint-results-devDebug.txt`. If lint fails, compare against a clean tree (`git stash`) before assuming the change caused it.

## Known pitfalls

- **`LocalContextGetResourceValueCall` (error):** in a composable, never call `LocalContext.current.getString(...)`. Use `stringResource(...)`, or `LocalResources.current.getString(...)` inside callbacks and `remember` blocks.
- **Missing translations (error):** every new string goes in all four files: `res/values`, `values-es`, `values-uk`, `values-ru`. Escape apostrophes as `\'`.
- **Room schema drift:** a changed `@Entity`/`@Index` needs a version bump and an explicit `Migration` in `VideoDatabase.getDatabase()` (see `kidovid-room-data`).
- **Mocked `SettingsManager` is not relaxed** in `MainViewModelTest`/`SettingsViewModelTest`: stub every new getter you add (for example `getCategoryImages()`), or the constructor-time read throws.
- **Interface default args and MockK:** adding a defaulted parameter to `VideoRepository` is fine, but update `every { ... }` matchers that need to distinguish the new value.

## Report

State the three results (tests, lint, build), any pre-existing failures proven by the clean-tree comparison, and what only a device can verify (SAF grants, thumbnails rendering, playback).
