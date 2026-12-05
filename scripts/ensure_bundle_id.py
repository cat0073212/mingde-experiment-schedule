import base64
import hashlib
import json
import os
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request

API = "https://api.appstoreconnect.apple.com"
BUNDLE_ID = os.environ.get("BUNDLE_ID", "net.mdsy.schedule")
BUNDLE_NAME = os.environ.get("BUNDLE_NAME", "MingDe Experiment Schedule")


def b64url(value):
    return base64.urlsafe_b64encode(value).rstrip(b"=").decode("ascii")


def der_integer(data, index):
    if data[index] != 2:
        raise ValueError("Invalid ECDSA signature integer")
    index += 1
    length = data[index]
    index += 1
    if length & 0x80:
        count = length & 0x7F
        length = int.from_bytes(data[index:index + count], "big")
        index += count
    value = data[index:index + length]
    return value, index + length


def es256_signature(der):
    if not der or der[0] != 0x30:
        raise ValueError("Invalid ECDSA signature sequence")
    r, index = der_integer(der, 2 + (der[1] & 0x7F) + 1 if der[1] & 0x80 else 2)
    s, _ = der_integer(der, index)
    r = r.lstrip(b"\x00").rjust(32, b"\x00")
    s = s.lstrip(b"\x00").rjust(32, b"\x00")
    if len(r) != 32 or len(s) != 32:
        raise ValueError("Unexpected ECDSA signature size")
    return r + s


def token():
    key_id = os.environ["ASC_KEY_ID"]
    issuer_id = os.environ["ASC_ISSUER_ID"]
    key_path = os.environ["AUTH_KEY_PATH"]
    now = int(time.time())
    header = b64url(json.dumps({"alg": "ES256", "kid": key_id, "typ": "JWT"}, separators=(",", ":")).encode())
    payload = b64url(json.dumps({"iss": issuer_id, "iat": now, "exp": now + 600, "aud": "appstoreconnect-v1"}, separators=(",", ":")).encode())
    signing_input = f"{header}.{payload}".encode("ascii")
    der = subprocess.run(
        ["openssl", "dgst", "-sha256", "-sign", key_path],
        input=signing_input, capture_output=True, check=True,
    ).stdout
    return f"{header}.{payload}.{b64url(es256_signature(der))}"


def api_request(method, path, payload=None):
    body = json.dumps(payload).encode("utf-8") if payload is not None else None
    req = urllib.request.Request(API + path, data=body, method=method, headers={
        "Authorization": "Bearer " + token(),
        "Accept": "application/json",
        "Content-Type": "application/json",
        "User-Agent": "MingDeSchedule-BundleRegistration",
    })
    try:
        with urllib.request.urlopen(req, timeout=60) as response:
            content = response.read()
            return response.status, json.loads(content) if content else None
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"App Store Connect API {error.code}: {detail[:1200]}") from error


query = urllib.parse.urlencode({"filter[identifier]": BUNDLE_ID})
_, existing = api_request("GET", "/v1/bundleIds?" + query)
if existing.get("data"):
    print(json.dumps({"bundleId": BUNDLE_ID, "status": "already_registered"}, ensure_ascii=False))
else:
    status, _ = api_request("POST", "/v1/bundleIds", {
        "data": {
            "type": "bundleIds",
            "attributes": {"identifier": BUNDLE_ID, "name": BUNDLE_NAME, "platform": "IOS"},
        }
    })
    if status != 201:
        raise RuntimeError(f"Unexpected registration status: {status}")
    print(json.dumps({"bundleId": BUNDLE_ID, "status": "registered"}, ensure_ascii=False))
