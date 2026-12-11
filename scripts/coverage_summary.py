#!/usr/bin/env python3
"""Summarize JaCoCo unit test coverage: overall, and for logic code (no Compose, Activities, DI, Room)."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

REPORT = Path(__file__).resolve().parent.parent / "app/build/reports/coverage/test/dev/debug/report.xml"
GENERATED = ("Dagger", "Hilt_", "_Factory", "ComposableSingletons", "_Impl", "hilt_aggregated",
             "_GeneratedInjector", "MembersInjector", "BuildConfig", "HiltComponents", "ComponentTreeDeps")
NEEDS_DEVICE = ("Screen", "Activity", "Overlay", "ParentalLockDialog", "TopBar", "VideoCard", "Theme",
                "Color", "Type", "UiExtensions", "AppModule", "DatabaseModule", "VideoDatabase", "CastOptions")
PREFIX = "com/kidovid/offlinevideoplayer/"
TOP_LIMIT = 12


def percent(covered: int, missed: int) -> float:
    return 100 * covered / (covered + missed) if covered + missed else 0.0


def main() -> int:
    if not REPORT.exists():
        print(f"No report at {REPORT}. Run the coverage task first (see kidovid-test-integrity).")
        return 1
    classes = {}
    for cls in ET.parse(REPORT).getroot().iter("class"):
        name = cls.get("name")
        if any(marker in name for marker in GENERATED):
            continue
        counter = next((c for c in cls.findall("counter") if c.get("type") == "INSTRUCTION"), None)
        if counter is None:
            continue
        top = name.replace(PREFIX, "").split("$")[0]
        missed, covered = classes.setdefault(top, [0, 0])
        classes[top] = [missed + int(counter.get("missed")), covered + int(counter.get("covered"))]

    logic = {k: v for k, v in classes.items() if not any(marker in k for marker in NEEDS_DEVICE) and k != "App"}
    print("Overall: {:.1f}%".format(percent(sum(v[1] for v in classes.values()), sum(v[0] for v in classes.values()))))
    print("Logic code (JVM-testable): {:.1f}%".format(percent(sum(v[1] for v in logic.values()), sum(v[0] for v in logic.values()))))
    print("\nLargest gaps in logic code:")
    for name, (missed, covered) in sorted(logic.items(), key=lambda item: -item[1][0])[:TOP_LIMIT]:
        print(f"  {percent(covered, missed):5.1f}%  missed {missed:5d}  {name}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
