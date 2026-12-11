---
name: kidovid-ci-checks
description: Run, extend and debug KidoVid's CI checks and local verification scripts. Use when a GitHub Actions run fails, when adding a new repo-wide check, or before pushing to confirm CI will pass.
---

# KidoVid CI Checks

## Workflows (`.github/workflows/`)

| File | Runs | Purpose |
|---|---|---|
| `android.yml` | push/PR to main, staging | unit tests, Android Lint, debug build, unsigned release build |
| `repo-checks.yml` | push/PR to main, staging | the Python scripts below plus a unit test summary |
| `deploy-google-play.yml` | tag `v*` or manual | signed bundle to the internal or closed track only (see `kidovid-play-release`) |
| `release.yml` | tag `v*` | GitHub release |

## Scripts (`scripts/`, Python 3, no dependencies)

| Script | Fails when |
|---|---|
| `check_fake_tests.py` | a test has no assertion, a trivial assertion, is `@Ignore`d, or tests copied logic |
| `check_localization.py` | a translation is missing, extra, has different placeholders or a raw apostrophe |
| `check_store_and_site.py` | listing or release notes exceed limits, or the landing page or privacy page has a broken local link or missing SEO tags |
| `coverage_summary.py` | never fails; prints overall and logic-code coverage from the JaCoCo report (run with `coverage.init.gradle`, see `kidovid-test-integrity`) |
| `summarize_test_results.py` | never fails; prints a Markdown table of JUnit results for the job summary |

## Run everything locally before pushing

```powershell
python scripts/check_fake_tests.py; python scripts/check_localization.py; python scripts/check_store_and_site.py
.\gradlew.bat :app:testDevDebugUnitTest :app:lintDevDebug :app:assembleDevDebug -q
```

## Adding a check

- One script per concern, standard library only, exit 1 with a clear one-line message per problem, and a final summary line.
- Prove it works both ways: it passes on the repo, and it fails on a deliberately broken copy (build the bad input in a temp folder; never commit it).
- Add a step to `repo-checks.yml` and a row to the tables above.

## Debugging a red run

Read the failing step's log first. For Gradle failures download the `reports` artifact (test and lint HTML). Reproduce locally with the same command before changing code, and compare against a clean tree before blaming your change.
