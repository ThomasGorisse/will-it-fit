"""Which Will It Fit version the public Play listing serves: python3 served.py [expected versionName].

The Android Publisher API has no review status: a committed production release reads "inProgress"
while Google still reviews it, and nobody gets it until the submission is Published in Play Console
(Publishing overview > Submission activity). This reads the public listing instead. It is proof for
a release at 100 %; during a staged rollout the listing may still show the previous version to a
visitor outside the rollout, so only the console's "Published" settles it then.
Exit 0 when the expected version is served (or none was given), 1 otherwise."""
import re, sys, urllib.request

URL = "https://play.google.com/store/apps/details?id=com.gorisse.thomas.willitfit&hl=en_US&gl=US"
req = urllib.request.Request(URL, headers={"User-Agent": "Mozilla/5.0 (Macintosh) AppleWebKit/537.36 Chrome/131 Safari/537.36"})
html = urllib.request.urlopen(req, timeout=30).read().decode("utf-8", "replace")
found = re.findall(r'\[\[\["(\d+\.\d+\.\d+)"\]\]', html)
served = found[0] if found else None
print(f"public listing serves {served or 'no readable version'}")
expected = sys.argv[1] if len(sys.argv) > 1 else None
sys.exit(0 if expected is None or served == expected else 1)
