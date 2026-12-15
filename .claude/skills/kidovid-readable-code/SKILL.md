---
name: kidovid-readable-code
description: Keep KidoVid code easy for a human to read, review, and maintain. Use whenever writing or changing Kotlin, Compose, or tests in this repo, and when reviewing a diff or cleaning up code you just wrote. Applies to every change, not only refactors.
---

# KidoVid Readable Code

Write for the next human who opens the file, not for the compiler. A change is not done until a teammate can understand it without asking you.

## Principles

1. **One job per unit.** A function, class, or composable does one thing you can name in a short phrase. If the name needs "and", split it.
2. **Name the intent.** Prefer `takeWatchedMs()` over `calc()`. Booleans read as questions (`isTrusted`, `hasReachedLimit`). Name magic numbers (`CLOCK_TOLERANCE_MILLIS`, `FREE_VIDEO_LIMIT`) instead of repeating literals.
3. **Keep logic out of Compose bodies.** State machines, time math, and rules belong in a plain Kotlin class or ViewModel that a JVM test can drive. A composable should read state and emit UI.
4. **Short and flat.** Prefer early returns over nesting. If a function does not fit on one screen, extract named steps. Avoid long parameter lists and boolean flag parameters that change behavior in surprising ways.
5. **Comment the why, not the what.** Explain non-obvious constraints, trade-offs, and platform quirks (clock tampering, SAF permissions, Coil cache keys). Delete comments that restate the code, and never leave commented-out code.
6. **No duplication of rules.** One source of truth per constant or rule (for example the daily time-limit step). Reuse what exists before writing a second copy.
7. **Explicit over clever.** Skip tricks that need a second read. Prefer clear `if`/`when` over dense chains of scope functions.
8. **Small, honest diffs.** Do not mix refactors with behavior changes unless the refactor is what makes the change readable. Do not leave dead code, unused parameters, or stale imports.
9. **Tests document behavior.** Name each test as the behavior it proves (`moving the clock backwards does not reset usage`). One scenario per test.

## Self-review before finishing

- Can I explain each new function in one sentence?
- Would a new teammate understand each constant, flag, and condition without the chat history?
- Is any logic hiding inside a composable or callback that could be a tested class?
- Did I remove unused code, imports, and parameters I introduced?
- Does the code follow the rest of the file's naming and structure?

Then run `kidovid-pre-commit-verify`. Report any readability trade-off you knowingly left (for example, a long legacy function you did not touch).
