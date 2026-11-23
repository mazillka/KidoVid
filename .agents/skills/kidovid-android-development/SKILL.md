---
name: kidovid-android-development
description: Plan and implement cross-cutting KidoVid Android features, fixes, or refactors spanning multiple app layers. Use for broad Kotlin, Hilt, scanner, settings, billing, age-signal, parental-control, or ViewModel work that is not confined to one specialist workflow. Route focused Compose UI, Room persistence, Media3 playback, testing, startup-crash, and Play release work to their dedicated KidoVid skills.
---

# KidoVid Android Development

Implement Android changes without weakening the app's kid-safety, data, or flavor boundaries.

## Route specialist work

- Use the `kidovid-compose-ui` skill for focused Compose screens, components, themes, layout, accessibility, and interaction work.
- Use the `kidovid-room-data` skill for entities, DAOs, repositories, queries, and planned schema evolution.
- Use the `kidovid-media-playback` skill for Media3, ExoPlayer, playlist, player lifecycle, progress, and casting behavior.
- Use the `kidovid-android-testing` skill for focused test design, coroutine test repair, and regression coverage.
- Use the `kidovid-startup-crash` skill for launch failures, upgrade-only Room errors, and first-frame initialization exits.
- Use the `kidovid-play-release` skill for signing, versioning, GitHub deployment, and Play testing tracks.
- Combine this skill with only the specialist skills needed when a change crosses those boundaries.

## Discover the change

1. Read `AGENTS.md` and inspect the current worktree before editing. Preserve unrelated user changes, including files under `.claude/`.
2. Locate definitions and trace callers/consumers with your code-navigation tools (symbol search, call graph) if available, otherwise `grep`/IDE search. Use text search for string literals and non-code configuration.
3. Trace the affected path through Compose UI, ViewModel, repository or manager, and persistence or platform integration. Read only the relevant files.
4. Default local builds and tests to the `dev` flavor. The `prod` flavor is the Play package and must not be used for routine device iteration.

## Preserve project invariants

- Keep package code under `com.kidovid.offlinevideoplayer` and follow the existing MVVM, StateFlow, coroutine, and Hilt patterns.
- Seed UI-gating state synchronously. If the first Compose frame needs a value from `SavedStateHandle`, place it in the initial `StateFlow` value rather than a later launched coroutine.
- Keep parental lock, hidden-content filtering, daily time limits, premium limits, and age-signal checks fail-safe. Do not bypass them to simplify a feature or test.
- Keep `TimeLimitManager` activity reference counting balanced across lifecycle callbacks.
- Preserve both SAF `content://` folders and supported legacy file paths when changing scanning or playback.
- Treat Room entity or index changes as migration work. Route substantial schema or startup work through the `kidovid-startup-crash` skill.
- Never embed credentials, keystore material, service-account JSON, or local machine paths in tracked files.

## Implement and verify

1. Make the smallest cohesive change and follow nearby naming and test patterns.
2. Add or update a focused unit test for changed state, mapping, limits, repositories, or ViewModels where practical.
3. Run the narrowest relevant test first, then run:

   ```powershell
   .\gradlew.bat :app:testDevDebugUnitTest
   .\gradlew.bat :app:assembleDevDebug
   ```

4. For release-only code paths, also verify the relevant prod release task when signing inputs are available. Do not invent or expose missing signing values.
5. Inspect the final diff and report changed behavior, validation performed, and any device-only checks still needed. Commit or push only when the user asks.
