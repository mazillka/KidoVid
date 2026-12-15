---
name: kidovid-android-testing
description: Add, repair, or run focused tests for KidoVid Android behavior using JUnit, MockK, and kotlinx-coroutines-test. Use for ViewModel state, managers, repositories, scanners, age-signal mapping, playback initialization, regression coverage, flaky coroutine tests, or choosing the correct Gradle test task. Use alongside a feature skill when implementation needs targeted verification.
---

# KidoVid Android Testing

Write small deterministic tests around observable behavior and the regression boundary.

## Choose the test seam

1. Inspect the changed behavior and existing tests under `app/src/test`.
2. Locate the production symbol and its current tests (symbol search if available, otherwise grep), then trace dependencies before designing mocks.
3. Prefer the narrowest stable seam:
   - pure mapping or policy test
   - manager or repository test with mocked boundary dependencies
   - ViewModel state test
   - scanner test around filesystem or metadata abstractions
4. Use device or instrumentation checks only for behavior that genuinely depends on Android framework rendering, lifecycle, storage grants, Media3, or Room integration.

## Write deterministic tests

- Name tests as observable behavior, not implementation steps.
- Arrange explicit initial state, perform one meaningful action, and assert the resulting state or collaborator effect.
- Use the coroutine test scheduler consistently. Advance queued work only when the production behavior is asynchronous.
- Mock external boundaries, not the unit's internal methods. Verify important writes or limit enforcement without over-specifying incidental call order.
- Cover both success and the highest-risk edge case, especially missing `SavedStateHandle` values, hidden content, the daily time limit, inaccessible videos, and age-signal fallbacks.
- Keep test fixtures minimal and avoid real credentials, device-specific paths, wall-clock dependence, network access, and shared mutable state.
- Reproduce a reported bug with a failing regression test when feasible, then confirm the test passes because of the implementation fix.

## Run the right scope

1. Run the affected class first:

   ```powershell
   .\gradlew.bat :app:testDevDebugUnitTest --tests "fully.qualified.TestClass"
   ```

2. Then run the complete local suite:

   ```powershell
   .\gradlew.bat :app:testDevDebugUnitTest
   ```

3. Build `:app:assembleDevDebug` when production Kotlin, resources, manifest, Hilt, Room, or Compose code changed.
4. Do not claim JVM tests validate real rendering, SAF permissions, database upgrades, ExoPlayer lifecycle, casting, or release signing. List the required device or workflow check explicitly.
5. Report tests added or changed, commands and results, and any untested platform boundary.
