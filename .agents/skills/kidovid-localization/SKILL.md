---
name: kidovid-localization
description: Keep KidoVid's eighteen languages (English, Spanish, Ukrainian, Russian, French, German, Portuguese, Italian, Polish, Turkish, Dutch, Czech, Romanian, Swedish, Indonesian, Japanese, Korean, Chinese) in sync. Use when adding, renaming or removing a string, changing placeholders, or when lint reports missing translations.
---

# KidoVid Localization

The app ships `res/values` (English, default), `values-es`, `-uk`, `-ru`, `-fr`, `-de`, `-pt`, `-it`, `-pl`, `-tr`, `-nl`, `-cs`, `-ro`, `-sv`, `-id`, `-ja`, `-ko` and `-zh`. Missing translations are a lint **error** and break release builds.

## Rules

- Every string key lives in all eighteen files, in the same order, so diffs stay readable.
- Keep placeholders identical across languages (`%s`, `%d`, `%1$s`). Reorder with positional placeholders if grammar needs it.
- Escape apostrophes as `\'`.
- Do not translate brand or technical names (KidoVid, Google Cast). The old Premium wording is gone, so do not reintroduce it.
- Strings with a number belong in `plurals` if the wording changes by count.
- Never hardcode user-visible text in Kotlin or Compose. Use `stringResource(...)`.

## Verify

```powershell
python scripts/check_localization.py
```

It reports missing or extra keys, mismatched placeholders and raw apostrophes. CI runs it on every push (`repo-checks.yml`).

When you remove a feature, delete its strings from all eighteen files in the same commit.
