---
name: kidovid-dry-and-named-constants
description: Avoid code duplication and magic numbers in KidoVid code. Use when writing or reviewing Kotlin, Compose, tests, or resources: whenever a literal number, string, or block of logic appears more than once, or a bare number carries meaning (limits, timeouts, sizes, thresholds, durations).
---

# KidoVid: One Source of Truth, No Magic Numbers

A value or rule should live in exactly one place, with a name that explains it. Duplicated logic and bare numbers drift apart and cause bugs (for example a free limit changed in one file but not in another).

## Magic numbers

A **magic number** is a literal whose meaning is not obvious from the line it sits on.

- Give every meaningful number a named `const val` (or a named parameter default) that says what it is *and* its unit: `AUTOSAVE_INTERVAL_MS`, `FREE_VIDEO_LIMIT`, `THUMBNAIL_MAX_WIDTH_PX`, `CLOCK_TOLERANCE_MILLIS`.
- Put the constant next to the code that owns the rule. Rules that several layers share go in one shared file, for example `domain/model/FreeTier.kt` for the free-tier limits.
- Use readable literals: `60_000L`, not `60000`; derive from smaller units instead of pre-multiplying (`5 * 60 * 1000L`, or `MINUTES.toMillis(5)`).
- Comment the *why* only when it is not obvious (a threshold chosen by experiment, a platform limit).
- **Allowed without a name:** `0`, `1`, `-1`, empty or index uses, obvious array math, `100` for percent, and one-off layout values (`dp`, `sp`) that appear once inside a composable and are specific to it. If a `dp` or `sp` value repeats across screens, move it to a shared constant or theme token.
- **User-visible text** goes in `strings.xml` (all four locales), never inline. If the text mentions a limit, pass the constant as a format argument instead of writing the number in the string.
- **Tests use the same constants** as production (`FREE_FAVORITE_LIMIT + 2`), not copies of the numbers, so a rule change updates the tests with it.

## Duplication

- **Rule of three:** the second copy is a warning, the third copy must be extracted. Extract earlier when the duplicate encodes a *rule* (limits, validation, formatting, permission checks).
- Extract the smallest useful unit: a function, a mapper, a small class, or a shared composable. Name it for what it means, not how it is built.
- Prefer branching on the *difference* and sharing the rest. If two branches build the same object from slightly different inputs, compute the inputs per branch and build once.
- Do not over-abstract. Do not add parameters, flags, or generic helpers to merge code that only looks similar by accident. Two things that change for different reasons should stay separate.
- Reuse what exists first: search for an existing helper, constant, string, or composable before writing a new one.
- Keep one implementation of cross-cutting rules (free-tier checks, date handling, clock logic). Callers should not re-implement them.

## Quick checks before finishing

1. Search the diff for bare numbers and strings: `grep -nE "[^A-Za-z_\"][0-9]{2,}"` on changed files, then decide for each: named constant, allowed exception, or resource?
2. Search for a distinctive line or rule you just wrote in other files (`grep`), to find accidental copies.
3. Check tests and docs that mention the same number. Prefer referencing the constant; if a doc must say the number, update it with the code.
4. Run `kidovid-pre-commit-verify`.

Report any duplication or literal you knowingly left, and why.
