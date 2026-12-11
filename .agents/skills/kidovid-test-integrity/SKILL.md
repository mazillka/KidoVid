---
name: kidovid-test-integrity
description: Verify that KidoVid tests can actually fail, and find and remove or rewrite fake tests. Use when adding or reviewing tests, when asked to "cover everything with tests", before trusting a green test run, or when a test file contains helper functions that copy production logic.
---

# KidoVid Test Integrity

A test that cannot fail is worse than no test: it reports coverage that does not exist. Every test must run production code and be able to fail when that code is wrong.

## What a fake test looks like

- **No assertion.** Runs code and proves nothing.
- **Trivial assertion.** `assertTrue(true)`, `assertEquals(x, x)`, `assertNotNull` on a value just created.
- **Tests a copy.** A private helper in the test file re-implements the production logic ("mirrors `FooImpl`") and the test asserts on the helper. The old `AgeSignalsManagerTest` did this.
- **Tests the mock.** Stubs `every { dep.x() } returns y` and then asserts `dep.x() == y`, or mocks the class under test itself.
- **Disabled.** `@Ignore` keeps a name in the report and runs nothing.
- **Wrong target.** Only calls a constructor, or only checks that a flow is not null.

## Verify

1. Run `python scripts/check_fake_tests.py`. It catches the first four mechanically. Silence a deliberate case with `// fake-test-ok: <reason>` above `@Test`.
2. **Mutation check** for any test you write or doubt: break the production code on purpose (flip a comparison, change a constant, drop a branch), run just that test, and confirm it fails. Then restore the file. A test that still passes is fake.

```powershell
.\gradlew.bat :app:testDevDebugUnitTest --tests "*FooTest" -q
```

3. Read the assertion. It should check an observable result (state, return value, a call that matters), not an implementation detail that would stay true if the behavior broke.

## Fix or remove

- Copied logic: delete the copy. Construct the real class and fake only its boundary (`mockkStatic` for Play SDK factories, a fake `SharedPreferences`, a `TestDispatcher`). If the class cannot be constructed in a JVM test, extract the pure logic into a function and test that function directly.
- No/trivial assertion: add a real one, or delete the test if nothing meaningful can be asserted.
- Never delete a fake test and leave its behavior uncovered. Replace it first, then delete.

## When adding coverage

Cover behavior and edge cases (boundaries, empty input, error and cancellation paths), not lines. Run the mutation check on at least one assertion per new test class, and list what you could not cover.

## Measure coverage

```powershell
.\gradlew.bat --init-script scripts/coverage.init.gradle :app:createDevDebugUnitTestCoverageReport -q
python scripts/coverage_summary.py
```

The summary separates logic code (ViewModels, managers, repository, scanner) from Compose screens, Activities, DI and Room, which JVM tests cannot reach and need `androidTest`. Report both numbers honestly; do not claim "everything" is covered when the second group is not.

Fake only the Android edge: `mockkStatic(Log::class)`, `mockkStatic(Uri::class)`, `mockkConstructor(MediaMetadataRetriever::class)`, a `FakeSharedPreferences`, and the real `org.json` test dependency. Use `TemporaryFolder` for real files instead of mocking `File`.

