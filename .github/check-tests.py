"""A successful Gradle task can still have run zero tests, and a failed one does not say which test.

With --failed, prints the failing tests as Android's runner takes them, or nothing when the run itself broke off.
"""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

passed = 0
failed = {}
for report in Path(sys.argv[1]).rglob("TEST-*.xml"):
    for case in ET.parse(report).iter("testcase"):
        problem = next((case.find(kind) for kind in ("failure", "error") if case.find(kind) is not None), None)
        if problem is not None:
            why = (problem.text or problem.get("message") or "").splitlines()[:3]
            failed[f"{case.get('classname')}#{case.get('name')}"] = "\n  ".join(why)
        elif case.find("skipped") is None and case.get("status") not in ("notrun", "disabled", "skipped"):
            passed += 1
report = "\n".join(f"FAILED {name}\n  {why}" for name, why in failed.items())
if "--failed" in sys.argv:
    print(report, file=sys.stderr)
    broke_off = any("crashed" in why or "failed to complete" in why for why in failed.values())
    print("" if broke_off else ",".join(failed))
elif failed:
    sys.exit(report)
elif not passed:
    sys.exit(f"No tests ran in {sys.argv[1]}")
else:
    print(f"{passed} tests passed")
