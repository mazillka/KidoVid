# Contributing

Thanks for helping improve Kids Friendly Video Player! This is a children's app, so safety and simplicity come first.

## Set up

1. Install the latest stable Android Studio and JDK 17 or newer.
2. Clone the repo and open it. Use the `devDebug` variant for local work.
3. Read [AGENTS.md](AGENTS.md) for the architecture and the known gotchas (Room migrations, `SavedStateHandle`, time-limit tracking).

## Before you open a pull request

Run the full local check. CI runs the same commands:

```bash
./gradlew testDevDebugUnitTest lintDevDebug assembleDevDebug
```

- Add or update unit tests for behavior you change (JUnit, MockK, coroutines-test).
- Add every new user-facing string to **all eighteen** locales: `values` plus `values-es`, `-uk`, `-ru`, `-fr`, `-de`, `-pt`, `-it`, `-pl`, `-tr`, `-nl`, `-cs`, `-ro`, `-sv`, `-id`, `-ja`, `-ko`, `-zh`. A missing translation fails release lint.
- Changing a Room entity or index needs a database version bump **and** an explicit migration.
- In composables, use `stringResource(...)` or `LocalResources.current`, not `LocalContext.current.getString(...)`.

## Code style

Write code a human can read and maintain: small focused functions, intention-revealing names, named constants instead of magic numbers, logic out of composables, comments that explain *why*, and no duplicated rules. The `kidovid-readable-code` skill in [.agents/skills](.agents/skills) spells this out.

## Commits and pull requests

- Make small logical commits: one reason per commit, each one building (the `kidovid-split-commits` skill describes how).
- Keep each change focused, with a short imperative subject (for example, "Fix removed folders staying in the library").
- Describe what changed and how you tested it. Add screenshots for UI changes.
- Branch from `main`. CI must pass before merging.

## AI-assisted work

Project skills for coding agents live in `.agents/skills/` (mirrored in `.claude/skills/`). Keep both copies in sync if you edit one.

## Reporting problems

Open a GitHub issue with the app version, Android version, device, and steps to reproduce. For anything affecting child safety, say so in the title.
