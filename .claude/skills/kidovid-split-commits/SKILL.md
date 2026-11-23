---
name: kidovid-split-commits
description: Split a pile of uncommitted KidoVid changes into small, logical commits that each build and tell one story. Use before committing whenever the working tree touches more than one concern (feature, refactor, fix, docs, tooling), when the user says "commit" after a large piece of work, or when asked to split, clean up, or organize commits.
---

# KidoVid: Split Work into Logical Commits

One commit = one reason to exist. A reviewer (or a future `git bisect`) should be able to read each commit on its own, and each commit should leave the project in a working state.

## Never commit or push without being asked

Plan the split and show it. Create commits only when the user has asked to commit. Never push unless asked.

## Steps

1. **Look at everything first.** Run `git status --short` and `git diff --stat`. Read the changes; do not group by file name alone. Note untracked files too.
2. **Group by purpose.** Typical groups, usually in this order:
   1. Refactors with no behavior change (rename, extract, move).
   2. Behavior changes (feature or fix), each its own commit if independent.
   3. Tests that belong to a change go **with that change**, not in a separate "tests" commit.
   4. Build, CI, and dependency changes.
   5. Agent skills and project guidance files.
   6. Docs, changelog, store text, screenshots.
3. **Order so every commit builds.** A commit may depend on earlier commits, never later ones. If a refactor and a feature touch the same new symbol, put the shared piece (for example a constants file) in the earlier commit with the **old** behavior, then change the value or behavior in the next commit.
4. **Keep files whole when you can.** Prefer grouping so each file belongs to one commit. If one file mixes two concerns, either put it in the commit it mostly belongs to and say so in the message, or split the hunks (see below).
5. **Stage exactly one group.** Use `git add <paths>` for whole files. Check with `git diff --cached --stat` that only that group is staged. Interactive modes (`git add -p`, `git rebase -i`) are not available in this environment.
6. **Commit with a good message** (see below), then repeat for the next group.
7. **Verify.** After the last commit, `git status` must be clean (or list only files you deliberately left out). Run the full gate (`kidovid-pre-commit-verify`) on the final state. For a risky split, also check that the early commits compile, for example with `git stash` or a worktree and `./gradlew :app:compileDevDebugKotlin`.

## Splitting one file into two commits

Without interactive staging, split hunks with a patch:

1. Save the full diff: `git diff path/to/File.kt > ../full.patch` (keep it outside the repo, for example in the scratchpad).
2. Copy the patch, delete the hunks that belong to the *other* commit, and apply the rest to the index: `git apply --cached part1.patch`.
3. Check `git diff --cached`, commit, then stage the remainder normally.

If this gets complicated, merge the two concerns into one commit and describe both in the message instead.

## Commit messages

- First line: imperative, at most about 72 characters, says what the commit does ("Split VideoScanner into small steps"), not how you felt about it.
- Body (optional but useful): *why* the change was made, anything surprising, and what was verified. Wrap at about 72 characters.
- No mixed topics in one message. If the message needs "and" between unrelated things, split the commit.
- Do not mention ticket numbers or internal chat history.
- End with the attribution trailer the project or agent setup requires.

## Anti-patterns

- A "WIP" or "fixes" commit that mixes everything.
- Reformatting or renaming mixed into a behavior change, which hides the real change.
- A commit that only compiles together with the next one.
- Generated files, build output, local settings (`.claude/settings.local.json`), or secrets in a commit.
- Rewriting commits that were already pushed.

## Report

After committing, list each commit with its hash and subject, say whether anything was left unstaged, and confirm nothing was pushed.
