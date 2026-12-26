"""A successful Gradle task can still have run zero tests."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

passed = 0
for report in Path(sys.argv[1]).rglob("TEST-*.xml"):
    for case in ET.parse(report).iter("testcase"):
        if case.find("failure") is not None or case.find("error") is not None:
            sys.exit(f"Failed test in {report}: {case.get('name')}")
        if case.find("skipped") is None and case.get("status") not in ("notrun", "disabled", "skipped"):
            passed += 1
if not passed:
    sys.exit(f"No tests ran in {sys.argv[1]}")
print(f"{passed} tests passed")
