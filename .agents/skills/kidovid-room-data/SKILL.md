---
name: kidovid-room-data
description: Change KidoVid Room entities, DAOs, database queries, repositories, mappers, progress, favorites, hidden-video data, or usage statistics. Use for persistence features, query behavior, transactional updates, schema evolution, and data-flow work that is not primarily an app-launch failure. Use kidovid-startup-crash when an existing installation crashes during database open or migration.
---

# KidoVid Room Data

Keep persistence contracts consistent from Room schema through repository models and ViewModel consumers.

## Trace the data contract

1. Inspect the worktree and read `AGENTS.md`.
2. Find the entity, DAO method, repository contract and implementation, then identify all consumers (call-graph tooling if available, otherwise grep) before changing a signature or semantic.
3. Check both directions of every mapper between Room entities and `VideoItem` or other domain models.
4. Identify whether the change affects fresh installs, upgraded databases, existing rows, sorting, filtering, or reactive `Flow` consumers.

## Implement persistence changes

- Keep DAO work suspendable or reactive and off the main thread according to existing Room patterns.
- Make query ordering and filtering explicit when UI behavior depends on it.
- Preserve atomicity for multi-step state changes such as limits, counters, or related records.
- Keep free-tier favorite limits and hidden-content rules in their existing repository or manager boundary rather than duplicating them in SQL or UI.
- Update repository interfaces, implementations, mappers, Hilt providers, callers, and test doubles together when a contract changes.
- Avoid returning mutable persistence objects as UI state.

## Evolve the schema without data loss

1. Treat every entity column, default, nullability, primary-key, table-name, or index change as a schema change.
2. Increment the Room database version and add an explicit migration from every supported predecessor.
3. Make migration SQL reproduce Room's expected schema exactly, including index names and default expressions.
4. Preserve compatible rows and supply deterministic values for new fields. Do not use destructive migration or clearing app data as an implementation shortcut.
5. Route malformed historical schemas, upgrade-only startup failures, or launch-time Room exceptions through the `kidovid-startup-crash` skill.

## Verify

1. Add focused tests for mapper round trips, repository limits, query-dependent state, and migration transformations where the current test environment supports them.
2. Run:

   ```powershell
   .\gradlew.bat :app:testDevDebugUnitTest
   .\gradlew.bat :app:assembleDevDebug
   ```

3. For schema changes, verify both a fresh database and at least one realistic upgrade path without clearing data.
4. Report schema version and migration paths changed, data preserved, tests run, and upgrade paths not exercised.
