import base64
import json
import os
import subprocess
import time
import urllib.error
import urllib.parse
import urllib.request

API = "https://api.appstoreconnect.apple.com"
APP_ID = os.environ.get("ASC_APP_ID", "6843432234")
BUILD_VERSION = os.environ.get("BUILD_VERSION", "20")
MARKETING_VERSION = os.environ.get("MARKETING_VERSION", "1.20")
GROUP_NAME = os.environ.get("BETA_GROUP_NAME", "明德外部测试")
TESTER_EMAIL = os.environ["TESTER_EMAIL"]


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
    return data[index:index + length], index + length


def es256_signature(der):
    start = 2 + (der[1] & 0x7F) + 1 if der[1] & 0x80 else 2
    r, index = der_integer(der, start)
    s, _ = der_integer(der, index)
    return r.lstrip(b"\x00").rjust(32, b"\x00") + s.lstrip(b"\x00").rjust(32, b"\x00")


def token():
    now = int(time.time())
    header = b64url(json.dumps({"alg": "ES256", "kid": os.environ["ASC_KEY_ID"], "typ": "JWT"}, separators=(",", ":")).encode())
    payload = b64url(json.dumps({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 600, "aud": "appstoreconnect-v1"}, separators=(",", ":")).encode())
    signing_input = f"{header}.{payload}".encode("ascii")
    der = subprocess.run(["openssl", "dgst", "-sha256", "-sign", os.environ["AUTH_KEY_PATH"]], input=signing_input, capture_output=True, check=True).stdout
    return f"{header}.{payload}.{b64url(es256_signature(der))}"


def api_request(method, path, payload=None, conflict_ok=False):
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8") if payload is not None else None
    req = urllib.request.Request(API + path, data=body, method=method, headers={
        "Authorization": "Bearer " + token(), "Accept": "application/json",
        "Content-Type": "application/json", "User-Agent": "MingDeSchedule-TestFlight",
    })
    try:
        with urllib.request.urlopen(req, timeout=60) as response:
            content = response.read()
            return response.status, json.loads(content) if content else None
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        if conflict_ok and error.code == 409:
            return error.code, json.loads(detail) if detail else None
        raise RuntimeError(f"App Store Connect API {error.code}: {detail[:1600]}") from error


def get(path):
    return api_request("GET", path)[1]


def relationship(resource_type, resource_id):
    return {"data": [{"type": resource_type, "id": resource_id}]}


query = urllib.parse.urlencode({"filter[app]": APP_ID, "filter[version]": BUILD_VERSION, "limit": 1})
build = None
for _ in range(50):
    builds = get("/v1/builds?" + query).get("data", [])
    if builds and builds[0].get("attributes", {}).get("processingState") == "VALID":
        build = builds[0]
        break
    time.sleep(10)
if build is None:
    raise RuntimeError(f"Build {BUILD_VERSION} 尚未处理为 VALID")
build_id = build["id"]
if build.get("attributes", {}).get("usesNonExemptEncryption") is None:
    api_request("PATCH", f"/v1/builds/{build_id}", {
        "data": {"type": "builds", "id": build_id, "attributes": {"usesNonExemptEncryption": False}}
    })

groups = get("/v1/betaGroups?" + urllib.parse.urlencode({"filter[app]": APP_ID, "limit": 200})).get("data", [])
group = next((item for item in groups if item.get("attributes", {}).get("name") == GROUP_NAME), None)
if group is None:
    _, created = api_request("POST", "/v1/betaGroups", {
        "data": {
            "type": "betaGroups",
            "attributes": {"name": GROUP_NAME, "isInternalGroup": False, "publicLinkEnabled": False},
            "relationships": {"app": {"data": {"type": "apps", "id": APP_ID}}},
        }
    })
    group = created["data"]
group_id = group["id"]
api_request("POST", f"/v1/builds/{build_id}/relationships/betaGroups", relationship("betaGroups", group_id), conflict_ok=True)

testers = get("/v1/betaTesters?" + urllib.parse.urlencode({"filter[email]": TESTER_EMAIL, "limit": 1})).get("data", [])
if testers:
    tester_id = testers[0]["id"]
    group_testers = get(f"/v1/betaGroups/{group_id}/betaTesters?limit=200").get("data", [])
    if not any(item["id"] == tester_id for item in group_testers):
        api_request("POST", f"/v1/betaGroups/{group_id}/relationships/betaTesters", relationship("betaTesters", tester_id))
else:
    _, created_tester = api_request("POST", "/v1/betaTesters", {
        "data": {
            "type": "betaTesters",
            "attributes": {"email": TESTER_EMAIL},
            "relationships": {"betaGroups": relationship("betaGroups", group_id)},
        }
    })
    tester_id = created_tester["data"]["id"]

beta_detail = get(f"/v1/builds/{build_id}/buildBetaDetail")["data"]
if not beta_detail.get("attributes", {}).get("autoNotifyEnabled"):
    api_request("PATCH", f"/v1/buildBetaDetails/{beta_detail['id']}", {
        "data": {
            "type": "buildBetaDetails", "id": beta_detail["id"],
            "attributes": {"autoNotifyEnabled": True},
        }
    })

whats_new = f"v{MARKETING_VERSION} 新增 AI 会话保留与确认式新对话，支持合并课程的多机房编辑、详细机房不可用原因与连排推荐，并修复调整课程时的性能卡顿。请同时测试登录、课表、AI 查询、排调课和课程提醒。"
localizations = get("/v1/betaBuildLocalizations?" + urllib.parse.urlencode({
    "filter[build]": build_id, "limit": 50,
})).get("data", [])
localization = next((item for item in localizations if item.get("attributes", {}).get("locale") == "zh-Hans"), None)
if localization is None:
    api_request("POST", "/v1/betaBuildLocalizations", {
        "data": {
            "type": "betaBuildLocalizations",
            "attributes": {"locale": "zh-Hans", "whatsNew": whats_new},
            "relationships": {"build": {"data": {"type": "builds", "id": build_id}}},
        }
    })
elif localization.get("attributes", {}).get("whatsNew") != whats_new:
    api_request("PATCH", f"/v1/betaBuildLocalizations/{localization['id']}", {
        "data": {
            "type": "betaBuildLocalizations", "id": localization["id"],
            "attributes": {"whatsNew": whats_new},
        }
    })

beta_description = "供明德书院实践教学中心教师查看机房课表、安排和调整课程、使用 AI 排课助手并接收课程提醒。"
app_localizations = get("/v1/betaAppLocalizations?" + urllib.parse.urlencode({
    "filter[app]": APP_ID, "limit": 50,
})).get("data", [])
app_localization = next((item for item in app_localizations if item.get("attributes", {}).get("locale") == "zh-Hans"), None)
app_attributes = app_localization.get("attributes", {}) if app_localization else {}
app_updates = {}
if not app_attributes.get("description"):
    app_updates["description"] = beta_description
if not app_attributes.get("feedbackEmail"):
    app_updates["feedbackEmail"] = TESTER_EMAIL
if app_localization is None:
    api_request("POST", "/v1/betaAppLocalizations", {
        "data": {
            "type": "betaAppLocalizations",
            "attributes": {"locale": "zh-Hans", "description": beta_description, "feedbackEmail": TESTER_EMAIL},
            "relationships": {"app": {"data": {"type": "apps", "id": APP_ID}}},
        }
    })
elif app_updates:
    api_request("PATCH", f"/v1/betaAppLocalizations/{app_localization['id']}", {
        "data": {
            "type": "betaAppLocalizations", "id": app_localization["id"],
            "attributes": app_updates,
        }
    })

review_detail = get(f"/v1/apps/{APP_ID}/betaAppReviewDetail")["data"]
review_attributes = review_detail.get("attributes", {})
review_updates = {
    "notes": "服务器使用 https://sys1.mdsy.net:1234。演示账号仅用于查看课程，不提供排课权限。AI 助手支持文字查询和麦克风语音转文字；语音识别后直接发送查询内容，任何新增或修改课程都必须由用户再次确认，不会在审核演示中自动写入课程。"
}
secret_fields = {
    "contactFirstName": "REVIEW_CONTACT_FIRST_NAME",
    "contactLastName": "REVIEW_CONTACT_LAST_NAME",
    "contactPhone": "REVIEW_CONTACT_PHONE",
    "contactEmail": "REVIEW_CONTACT_EMAIL",
    "demoAccountName": "DEMO_ACCOUNT_NAME",
    "demoAccountPassword": "DEMO_ACCOUNT_PASSWORD",
}
for attribute, environment_name in secret_fields.items():
    value = os.environ.get(environment_name, "").strip()
    if value and not review_attributes.get(attribute):
        review_updates[attribute] = value
if not review_attributes.get("contactEmail") and "contactEmail" not in review_updates:
    review_updates["contactEmail"] = TESTER_EMAIL
if os.environ.get("DEMO_ACCOUNT_NAME") and os.environ.get("DEMO_ACCOUNT_PASSWORD"):
    review_updates["demoAccountRequired"] = True
contact_fields_ready = all(
    review_attributes.get(field) or review_updates.get(field)
    for field in ["contactFirstName", "contactLastName", "contactPhone"]
)
if review_updates and contact_fields_ready:
    api_request("PATCH", f"/v1/betaAppReviewDetails/{review_detail['id']}", {
        "data": {
            "type": "betaAppReviewDetails", "id": review_detail["id"],
            "attributes": review_updates,
        }
    })
    review_attributes.update(review_updates)

required_review_fields = ["contactFirstName", "contactLastName", "contactPhone", "contactEmail"]
if review_attributes.get("demoAccountRequired"):
    required_review_fields.extend(["demoAccountName", "demoAccountPassword"])
missing_review_fields = [field for field in required_review_fields if not review_attributes.get(field)]

current = get(f"/v1/builds/{build_id}/buildBetaDetail")["data"]["attributes"]
review_submission = "not_submitted" if missing_review_fields else "submitted_or_already_submitted"
if current.get("externalBuildState") == "READY_FOR_BETA_SUBMISSION" and not missing_review_fields:
    try:
        api_request("POST", "/v1/betaAppReviewSubmissions", {
            "data": {"type": "betaAppReviewSubmissions", "relationships": {"build": {"data": {"type": "builds", "id": build_id}}}}
        }, conflict_ok=True)
    except RuntimeError as error:
        if "ANOTHER_BUILD_IN_REVIEW" not in str(error):
            raise
        review_submission = "waiting_for_previous_build_review"
    current = get(f"/v1/builds/{build_id}/buildBetaDetail")["data"]["attributes"]

print(json.dumps({
    "version": MARKETING_VERSION, "build": BUILD_VERSION, "group": GROUP_NAME,
    "tester": "added_to_external_group",
    "internalBuildState": current.get("internalBuildState"),
    "externalBuildState": current.get("externalBuildState"),
    "autoNotifyEnabled": current.get("autoNotifyEnabled"),
    "missingReviewFields": missing_review_fields,
    "reviewSubmission": review_submission,
}, ensure_ascii=False), flush=True)
