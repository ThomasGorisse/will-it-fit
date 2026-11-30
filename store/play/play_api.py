"""The Google Play Developer API client publish.py and get_apk.py use, standard library only.

Trimmed from ~/Projects/ar-model-viewer/store/scripts/sync-play.py (PlayApi, _release_body) so the
scripts also run in CI, where that checkout does not exist. Auth is the service-account JWT bearer
flow (RFC 7523), signed RS256 with the `openssl` CLI.

The key is read from the file PLAY_SERVICE_ACCOUNT_JSON names, else from the default path on
Thomas's Mac. Its content is never printed.
"""
import base64, json, os, subprocess, tempfile, time, urllib.error, urllib.parse, urllib.request
from pathlib import Path

ANDROIDPUBLISHER_BASE = "https://androidpublisher.googleapis.com"
OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token"
SCOPE = "https://www.googleapis.com/auth/androidpublisher"
DEFAULT_SA_PATH = "~/Projects/ThomasGorisse/profile-private/credentials/arcamera/play-service-account.json"


def _b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def _service_account() -> dict:
    p = Path(os.path.expanduser(os.environ.get("PLAY_SERVICE_ACCOUNT_JSON") or DEFAULT_SA_PATH))
    if not p.is_file():
        raise SystemExit(f"error: no service-account JSON at {p}; set PLAY_SERVICE_ACCOUNT_JSON")
    return json.loads(p.read_text())


def _rs256(signing_input: bytes, private_key_pem: str) -> bytes:
    fd, key_path = tempfile.mkstemp(suffix=".pem")  # 0600
    try:
        with os.fdopen(fd, "w") as f:
            f.write(private_key_pem)
        return subprocess.run(["openssl", "dgst", "-sha256", "-sign", key_path],
                              input=signing_input, capture_output=True, check=True).stdout
    except subprocess.CalledProcessError as e:
        raise SystemExit(f"error: openssl could not sign the token request: {e.stderr.decode(errors='replace')}")
    finally:
        os.unlink(key_path)


def _access_token(sa: dict) -> str:
    now = int(time.time())
    header = {"alg": "RS256", "typ": "JWT"}
    claims = {"iss": sa["client_email"], "scope": SCOPE, "aud": OAUTH_TOKEN_URL, "iat": now, "exp": now + 3600}
    signing_input = f"{_b64url(json.dumps(header).encode())}.{_b64url(json.dumps(claims).encode())}".encode()
    assertion = f"{signing_input.decode()}.{_b64url(_rs256(signing_input, sa['private_key']))}"
    data = urllib.parse.urlencode({"grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer",
                                   "assertion": assertion}).encode()
    req = urllib.request.Request(OAUTH_TOKEN_URL, data=data, method="POST",
                                 headers={"Content-Type": "application/x-www-form-urlencoded"})
    try:
        with urllib.request.urlopen(req) as r:
            return json.loads(r.read())["access_token"]
    except urllib.error.HTTPError as e:
        raise SystemExit(f"error: token exchange failed: {e.code} {e.read().decode(errors='replace')}")


class PlayApi:
    def __init__(self):
        self.sa = _service_account()
        self._token = None

    @property
    def token(self) -> str:
        if self._token is None:
            self._token = _access_token(self.sa)
        return self._token

    def call(self, method: str, path: str, body: dict | None = None):
        data = json.dumps(body).encode() if body is not None else None
        req = urllib.request.Request(f"{ANDROIDPUBLISHER_BASE}{path}", data=data, method=method)
        req.add_header("Authorization", f"Bearer {self.token}")
        req.add_header("Content-Type", "application/json")
        try:
            with urllib.request.urlopen(req) as r:
                raw = r.read()
                return json.loads(raw) if raw else {}
        except urllib.error.HTTPError as e:
            # Play answers 403 to some validation failures too (an over-long changelog): the
            # body says which.
            raise SystemExit(f"error: {method} {path} -> {e.code}: {e.read().decode(errors='replace')}")


def _release_body(version_codes: list, release_notes: list, rollout: float | None) -> dict:
    """A track release with a status Play accepts: completed at 1.0 (or None), inProgress with
    userFraction below it."""
    release = {"versionCodes": [str(v) for v in version_codes], "releaseNotes": release_notes}
    if rollout is None or rollout >= 1.0:
        release["status"] = "completed"
    elif rollout > 0:
        release["status"] = "inProgress"
        release["userFraction"] = rollout
    else:
        raise SystemExit(f"error: invalid rollout fraction {rollout} (need 0 < f <= 1)")
    return release
