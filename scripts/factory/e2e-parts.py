#!/usr/bin/env python3
"""Splits the Maestro flows over several emulators and joins the results again (e2e.yml).

  e2e-parts.py keep <part> <parts> [flow dir]   deletes the flows of the other parts, so that
                                                `maestro test .maestro` runs only this part
  e2e-parts.py merge <parts> <in dir> <out dir> joins <in dir>/part-<n>/ into one report.xml

Every flow resets the app first (subflows/reset-state.yaml), so flows do not depend on each other.
"""
import shutil
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def flows(directory):
    return sorted(p for p in Path(directory).glob("*.yaml") if p.name != "config.yaml")


def keep(part, parts, directory=".maestro"):
    if not 1 <= part <= parts:
        sys.exit(f"part {part} is not between 1 and {parts}")
    kept = []
    # Every n-th flow of the sorted list: new flows are picked up without a list to maintain.
    for i, flow in enumerate(flows(directory)):
        if i % parts == part - 1:
            kept.append(flow.stem)
        else:
            flow.unlink()
    if not kept:
        sys.exit(f"no flows for part {part}")
    print(f"Part {part} of {parts}, {len(kept)} flows: {', '.join(kept)}")


def merge(parts, source, target):
    source, target = Path(source), Path(target)
    target.mkdir(parents=True, exist_ok=True)
    root = ET.Element("testsuites")
    missing = []
    for n in range(1, parts + 1):
        directory = source / f"part-{n}"
        report = directory / "report.xml"
        try:
            root.extend(ET.parse(report).getroot().iter("testsuite"))
        except (OSError, ET.ParseError):
            missing.append(n)
        if directory.is_dir():
            for item in directory.iterdir():
                if item.is_dir():
                    # Two emulators can start in the same second and use the same folder name.
                    shutil.copytree(item, target / f"part-{n}-{item.name}")
    if len(missing) == parts:
        # No report at all: e2e-report.sh and the Tester treat a missing report.xml as "never ran".
        print("No part has a result file.")
        return
    for n in missing:
        # The flows of this part did not run: that must not look like a pass.
        suite = ET.SubElement(root, "testsuite", name=f"Part {n}", tests="1", failures="1")
        case = ET.SubElement(suite, "testcase", name=f"e2e-part-{n}", status="ERROR")
        text = f"no result file: part {n} of {parts} stopped before its flows finished, read its job log"
        ET.SubElement(case, "failure", message=text)
    ET.ElementTree(root).write(target / "report.xml", encoding="UTF-8", xml_declaration=True)
    cases = list(root.iter("testcase"))
    failed = [c.get("name") for c in cases if c.find("failure") is not None or c.find("error") is not None]
    print(f"{len(cases) - len(failed)} passed, {len(failed)} failed {' '.join(failed)}".strip())


if __name__ == "__main__":
    command, args = (sys.argv[1] if len(sys.argv) > 1 else ""), sys.argv[2:]
    if command == "keep" and len(args) in (2, 3):
        keep(int(args[0]), int(args[1]), *args[2:])
    elif command == "merge" and len(args) == 3:
        merge(int(args[0]), args[1], args[2])
    else:
        sys.exit(__doc__)
