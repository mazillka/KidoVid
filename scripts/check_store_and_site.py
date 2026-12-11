#!/usr/bin/env python3
"""Fail on Play listing text over its limits, long release notes, or a broken landing page."""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIMITS = {"Title": 30, "Short description": 80, "Full description": 4000}
WHATSNEW_LIMIT = 500


def check_listing(problems: list) -> None:
    text = (ROOT / "docs/play-listing.md").read_text(encoding="utf-8")
    for field, limit in LIMITS.items():
        blocks = re.findall(rf"\*\*{field}\*\*\s*```\n(.*?)\n```", text, re.S)
        if not blocks:
            problems.append(f"play-listing.md: no '{field}' blocks found")
        for number, block in enumerate(blocks, 1):
            if len(block) > limit:
                problems.append(f"play-listing.md: {field} #{number} is {len(block)} characters (limit {limit})")


def check_whatsnew(problems: list) -> None:
    for path in sorted((ROOT / "distribution/whatsnew").glob("whatsnew-*")):
        length = len(path.read_text(encoding="utf-8").strip())
        if length > WHATSNEW_LIMIT:
            problems.append(f"{path.name}: {length} characters (limit {WHATSNEW_LIMIT})")


def check_site(problems: list) -> None:
    for page in ["docs/index.html", "docs/privacy-policy/index.html"]:
        path = ROOT / page
        if not path.exists():
            problems.append(f"{page} is missing")
            continue
        html = path.read_text(encoding="utf-8")
        for attribute in re.findall(r'(?:src|href)="([^"#?]+)"', html):
            if re.match(r"(https?:|mailto:|data:)", attribute):
                continue
            if not (path.parent / attribute).resolve().exists():
                problems.append(f"{page}: '{attribute}' does not exist")
        for tag in ('rel="canonical"', "<title>", 'name="description"'):
            if tag not in html:
                problems.append(f"{page}: missing {tag}")
    index = (ROOT / "docs/index.html").read_text(encoding="utf-8")
    if "application/ld+json" not in index:
        problems.append("docs/index.html: missing structured data")


def main() -> int:
    problems: list = []
    check_listing(problems)
    check_whatsnew(problems)
    check_site(problems)
    for problem in problems:
        print(f"STORE/SITE: {problem}")
    print(f"{len(problems)} problem(s) found" if problems else "Store text and site look good")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
