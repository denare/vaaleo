"""End-to-end HTTP smoke test for the VaaLeo Cloudflare Workers gateway.

Usage:
  python3 qa/cloudflare_smoke.py https://<your-worker>.workers.dev [--admin-secret <secret>]
"""
import argparse
import json
import sys
import urllib.error
import urllib.request
import uuid


def req(base: str, path: str, method: str = "GET", body: str | None = None, headers: dict | None = None):
    url = base.rstrip("/") + path
    data = body.encode("utf-8") if body is not None else None
    merged = {"User-Agent": "VaaLeo-Smoke/0.1"}
    if headers:
        merged.update(headers)
    request = urllib.request.Request(url, data=data, method=method, headers=merged)
    try:
        with urllib.request.urlopen(request, timeout=15) as resp:
            return resp.status, dict(resp.headers), resp.read().decode("utf-8")
    except urllib.error.HTTPError as err:
        return err.code, dict(err.headers), err.read().decode("utf-8")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("base_url")
    parser.add_argument("--admin-secret", default="")
    args = parser.parse_args()
    base = args.base_url.rstrip("/")

    # 1. Health check
    status, headers, raw = req(base, "/health")
    assert status == 200, f"/health returned {status}: {raw}"
    health = json.loads(raw)
    assert health.get("status") == "up" and health.get("durableQuota") is True, health
    print("PASS /health:", json.dumps(health))

    # 2. Live weather (Dodoma & Dar es Salaam) + cache check
    for city in ("Dodoma", "Dar es Salaam"):
        status, _, raw = req(base, "/weather", "POST", city, {"Content-Type": "text/plain"})
        assert status == 200, f"/weather {city} returned {status}: {raw}"
        weather = json.loads(raw)
        assert -30 <= weather["temp"] <= 60, weather
        assert "Open-Meteo" in weather.get("attribution", ""), weather
        print(f"PASS /weather ({city}): {weather['temp']} C, rainProb={weather['rainProb']}%")

    # 3. Invalid city -> 400 redacted error
    status, _, raw = req(base, "/weather", "POST", "12345!!!", {"Content-Type": "text/plain"})
    assert status == 400 and "trace" in json.loads(raw), f"Unexpected invalid city response: {status} {raw}"
    print("PASS /weather invalid city rejected with redacted 400")

    # 3b. Authenticated session, permitted Gemini /intent, replay protection, and free-tier boundary
    if health.get("ai") == "gemini":
        status, _, raw = req(base, "/session", "POST", "start", {"Content-Type": "text/plain"})
        assert status == 200, f"/session returned {status}: {raw}"
        sess = json.loads(raw)
        assert sess.get("token") and sess.get("installation") and sess.get("secret"), sess
        print("PASS /session enrolled installation with single-use token")

        status, _, raw = req(
            base,
            "/intent",
            "POST",
            "swap shoes please",
            {
                "Content-Type": "text/plain",
                "Authorization": f"Bearer {sess['token']}",
                "X-Installation": sess["installation"],
            },
        )
        assert status == 200, f"/intent returned {status}: {raw}"
        intent = json.loads(raw)
        assert intent.get("kind") == 3, f"Expected kind=3 for shoes, got {intent}"
        print(f"PASS /intent live Gemini Flash-Lite response: {intent}")

        # Replay of the same token must fail with 401
        replay_status, _, _ = req(
            base,
            "/intent",
            "POST",
            "swap top",
            {
                "Content-Type": "text/plain",
                "Authorization": f"Bearer {sess['token']}",
                "X-Installation": sess["installation"],
            },
        )
        assert replay_status == 401, f"Expected 401 on token replay, got {replay_status}"
        print("PASS /intent replay rejected (401)")

        # Returning session with invalid key -> 401
        bad_key_status, _, _ = req(
            base,
            "/session",
            "POST",
            "start",
            {
                "Content-Type": "text/plain",
                "X-Installation": sess["installation"],
                "X-Installation-Key": "invalid-key",
            },
        )
        assert bad_key_status == 401, f"Expected 401 for bad installation key, got {bad_key_status}"
        print("PASS /session wrong installation key rejected (401)")

        # Returning session with valid key -> 200 & empty secret, then verify free-tier /assistant blocked (503)
        if health.get("aiTier") == "free":
            status, _, raw = req(
                base,
                "/session",
                "POST",
                "start",
                {
                    "Content-Type": "text/plain",
                    "X-Installation": sess["installation"],
                    "X-Installation-Key": sess["secret"],
                },
            )
            assert status == 200, f"Returning /session failed: {status} {raw}"
            sess2 = json.loads(raw)
            assert sess2.get("secret") == "", "Returning session must not re-issue secret"
            assist_status, _, _ = req(
                base,
                "/assistant",
                "POST",
                json.dumps({"message": "wedding", "language": "en", "wardrobe": []}),
                {
                    "Content-Type": "application/json",
                    "Authorization": f"Bearer {sess2['token']}",
                    "X-Installation": sess["installation"],
                },
            )
            assert assist_status == 503, f"Expected 503 for /assistant on free tier, got {assist_status}"
            print("PASS /assistant blocked on Gemini free tier (503)")

    # 4. Analytics opt-in ping, validation, and DELETE /analytics/me
    bad_status, _, _ = req(
        base,
        "/analytics/ping",
        "POST",
        json.dumps({"installId": str(uuid.uuid4()), "appVersion": "0.1.0-beta.3", "extra": "nope"}),
        {"Content-Type": "application/json"},
    )
    assert bad_status == 400, f"Expected 400 for extra analytics field, got {bad_status}"

    install_id = str(uuid.uuid4())
    status, _, raw = req(
        base,
        "/analytics/ping",
        "POST",
        json.dumps({"installId": install_id, "appVersion": "0.1.0-beta.3"}),
        {"Content-Type": "application/json"},
    )
    assert status == 200, f"/analytics/ping returned {status}: {raw}"
    ping = json.loads(raw)
    assert ping.get("ok") is True and len(ping.get("key", "")) >= 40, ping
    print("PASS /analytics/ping registered pseudonymous installation")

    status, _, raw = req(
        base,
        "/analytics/me",
        "DELETE",
        headers={"X-Analytics-Id": install_id, "X-Analytics-Key": ping["key"]},
    )
    assert status == 200 and json.loads(raw).get("deleted") is True, f"DELETE /analytics/me failed: {status} {raw}"
    print("PASS DELETE /analytics/me deleted installation record")

    # 5. Admin analytics protection (unauthenticated must be 401 or 503)
    unauth_status, _, _ = req(base, "/admin/analytics")
    assert unauth_status in (401, 503), f"Expected 401/503 for unauthenticated /admin/analytics, got {unauth_status}"
    print(f"PASS /admin/analytics unauthenticated blocked ({unauth_status})")

    if args.admin_secret:
        status, _, raw = req(
            base,
            "/admin/analytics",
            headers={"Authorization": f"Bearer {args.admin_secret}"},
        )
        assert status == 200, f"Authenticated /admin/analytics failed: {status} {raw}"
        summary = json.loads(raw)
        assert "not unique human users" in summary.get("disclaimer", ""), summary
        print("PASS /admin/analytics authenticated JSON summary")

        status, hdrs, html = req(
            base,
            "/admin/dashboard",
            headers={"Authorization": f"Bearer {args.admin_secret}"},
        )
        assert status == 200 and "VaaLeo Private Usage Analytics" in html, f"/admin/dashboard failed: {status}"
        print("PASS /admin/dashboard authenticated HTML summary")

    print("ALL CLOUDFLARE GATEWAY SMOKE CHECKS PASSED")


if __name__ == "__main__":
    main()
