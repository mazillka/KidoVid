#!/usr/bin/env python3
"""Print a Markdown table of JUnit results (per class) for the GitHub job summary."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

RESULTS = Path(__file__).resolve().parent.parent / "app/build/test-results/testDevDebugUnitTest"


def main() -> int:
    rows, totals = [], [0, 0, 0, 0]
    for path in sorted(RESULTS.glob("*.xml")):
        suite = ET.parse(path).getroot()
        counts = [int(suite.get(key, 0)) for key in ("tests", "failures", "errors", "skipped")]
        totals = [a + b for a, b in zip(totals, counts)]
        rows.append((suite.get("name", path.stem).rsplit(".", 1)[-1], *counts))
    if not rows:
        print("No unit test results found.")
        return 0
    print("## Unit test results\n")
    print("| Class | Tests | Failures | Errors | Skipped |\n|---|---:|---:|---:|---:|")
    for row in rows:
        print("| {} | {} | {} | {} | {} |".format(*row))
    print("| **Total** | **{}** | **{}** | **{}** | **{}** |".format(*totals))
    return 0


if __name__ == "__main__":
    sys.exit(main())
