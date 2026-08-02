---
name: kidovid-startup-crash
description: Diagnose and fix KidoVid crashes or immediate exits during app launch, especially Room schema validation, upgrade migrations, Hilt or Application initialization, manifest startup, and first-frame ViewModel state. Use when the app crashes on open, only upgraded installs fail, logcat reports a migration mismatch, or an Activity finishes before rendering. Prefer data-preserving repairs and never clear user data without explicit approval.
---

# KidoVid Startup Crash

Find the earliest failing startup boundary and implement a reproducible, data-safe repair.

## Capture evidence

1. Inspect the worktree and preserve unrelated changes.
2. Obtain the exact exception and its first application-owned stack frame from existing logs or a connected device. Determine whether the failure affects fresh installs, upgrades, or both. Do not infer a cause from the last visible screen alone.
3. Use `search_graph` to locate the failing class or method, `trace_path` to follow initialization, and `get_code_snippet` for targeted source. Use text search for exception strings, manifest entries, Gradle config, and SQL.
4. Classify the earliest failing boundary:
   - `Application`, manifest, Hilt, WorkManager, or content-provider initialization
   - Room open, schema validation, or migration
   - Activity or ViewModel construction
   - first Compose frame or an intentional `finish()` guard

## Repair Room failures safely

1. Compare the current `@Database` version, entity definitions, indices, defaults, nullability, and primary keys with every registered migration path in `VideoDatabase.getDatabase()`.
2. Model the schema an upgraded device actually has. Account for historical tables that may be valid for an older release but differ from a fresh-install schema.
3. Add a version bump and explicit migration for every schema change. Make migration SQL produce exactly the schema Room expects, including index names and default expressions.
4. When altering or rebuilding a table, copy all compatible rows, provide deterministic values for new columns, recreate indices, and drop the old table only after the replacement succeeds inside the transaction.
5. Do not use destructive fallback, uninstall the app, clear storage, or delete the database as the fix. Those actions are allowed only when the user explicitly accepts data loss for a diagnostic experiment.

## Repair initialization failures

- Seed state needed by the first frame synchronously from `SavedStateHandle`.
- Verify Hilt bindings and constructor dependencies before changing lifecycle order.
- Keep WorkManager's manifest initializer behavior consistent with `App.kt` and the existing manifest override.
- Avoid broad exception swallowing. If degraded startup is safe, log the failure and keep child-safety controls closed by default.

## Verify the fix

1. Add a regression test that represents the failing state or migration shape whenever feasible.
2. Run the focused test, followed by:

   ```powershell
   .\gradlew.bat :app:testDevDebugUnitTest
   .\gradlew.bat :app:assembleDevDebug
   ```

3. If a device is connected, install without clearing data, launch the app, and confirm the original exception no longer appears in filtered logcat. Test both an upgrade path and a clean install when the bug depends on stored state.
4. Report the proven root cause, preserved data, validation results, and any upgrade path not exercised. Do not claim the crash is fixed solely because compilation succeeds.
