#!/usr/bin/env python3
"""Fail when a test cannot fail: no assertions, trivial assertions, disabled tests, or copied logic.

Silence one test with `// fake-test-ok: <reason>` on the line above its @Test.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEST_DIRS = [ROOT / "app/src/test", ROOT / "app/src/androidTest"]

TEST_FUN = re.compile(r"((?:[ \t]*//[^\n]*\n)*)[ \t]*@Test[^\n]*\n(?:[ \t]*@\w+[^\n]*\n)*[ \t]*fun\s+`?([^`(\n]+)`?\s*\(", re.M)
ASSERTION = re.compile(r"\b(assert\w*|verify\w*|coVerify\w*|confirmVerified|check\(|fail\(|assertThat|expect\w*)\b|\.assert\w+\(")
TRIVIAL = [
    (re.compile(r"assertTrue\(\s*true\s*\)|assertFalse\(\s*false\s*\)"), "asserts a constant"),
    (re.compile(r"assertEquals\(\s*([\w.\"]+)\s*,\s*\1\s*\)"), "compares a value with itself"),
]
COPIED_LOGIC = re.compile(
    r"//[^\n]*(mirrors?\s+\w*(impl|production)|copy of (the )?(production|impl)"
    r"|same (logic )?as (the )?(production|impl)|helper to test)",
    re.I,
)
IGNORED = re.compile(r"@Ignore\b")


def main() -> int:
    problems = []
    for base in TEST_DIRS:
        for path in sorted(base.rglob("*.kt")):
            text = path.read_text(encoding="utf-8")
            matches = list(TEST_FUN.finditer(text))
            for index, match in enumerate(matches):
                end = matches[index + 1].start() if index + 1 < len(matches) else len(text)
                preceding, name = match.group(1), match.group(2).strip()
                body = text[match.end():end]
                where = f"{path.relative_to(ROOT)}: `{name}`"
                if "fake-test-ok" in preceding:
                    continue
                if IGNORED.search(text[max(0, match.start() - 80):match.end()]):
                    problems.append(f"{where} is @Ignore'd, so it covers nothing")
                if not ASSERTION.search(body):
                    problems.append(f"{where} has no assertion")
                for pattern, reason in TRIVIAL:
                    if pattern.search(body):
                        problems.append(f"{where} {reason}")
            if COPIED_LOGIC.search(text):
                problems.append(f"{path.relative_to(ROOT)} looks like it tests a copy of production logic")
    for problem in problems:
        print(f"FAKE TEST: {problem}")
    print(f"{len(problems)} problem(s) found" if problems else "No fake tests found")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
