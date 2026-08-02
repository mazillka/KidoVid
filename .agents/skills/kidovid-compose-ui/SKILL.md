---
name: kidovid-compose-ui
description: Build or refine KidoVid Jetpack Compose screens, reusable components, themes, layouts, previews, animations, and user interactions. Use for MainScreen, SettingsScreen, VideoCard, overlays, parental dialogs, Material 3 styling, accessibility, responsive grids, or Compose state wiring. Keep child-facing controls simple and route player-engine changes to kidovid-media-playback.
---

# KidoVid Compose UI

Create clear, responsive UI without moving business rules out of their existing owners.

## Trace UI ownership

1. Inspect the worktree and read `CLAUDE.md`.
2. Find the target composable with `search_graph`, then trace callbacks and state to its Activity or ViewModel. Use `get_code_snippet` only after identifying the exact symbol.
3. Separate rendering concerns from state transitions. Keep durable state and business rules in ViewModels, repositories, or managers; keep ephemeral display state close to the composable.
4. Read the existing theme and neighboring components before introducing new colors, shapes, dimensions, or interaction patterns.

## Implement safely

- Hoist state and callbacks to the narrowest stable owner. Avoid duplicating ViewModel state with unkeyed `remember`.
- Preserve synchronous first-frame state for any value that gates whether a screen renders or an Activity remains open.
- Keep parental settings and destructive or premium actions behind the existing parental and entitlement checks.
- Make child-facing actions visually distinct, easy to hit, and hard to trigger accidentally. Provide meaningful accessibility labels for icon-only controls.
- Preserve system-bar and immersive-player behavior owned by the Activities.
- Keep list and grid keys stable and avoid expensive scanning, bitmap work, database access, or player operations during composition.
- Reuse existing components and theme tokens before adding one-off UI abstractions.
- Add or update a preview when it materially clarifies a reusable visual state. Do not treat a preview as behavioral validation.

## Verify

1. Check loading, empty, error or blocked, free-tier, premium, and large-content states relevant to the change.
2. Add a focused ViewModel test through `$kidovid-android-testing` when UI behavior depends on state transformation.
3. Run:

   ```powershell
   .\gradlew.bat :app:testDevDebugUnitTest
   .\gradlew.bat :app:assembleDevDebug
   ```

4. When a device is available, exercise touch targets, back navigation, rotation or recreation, system bars, and the parental gate affected by the change.
5. Report visual behavior changed, states exercised, and any device-only checks still outstanding.
