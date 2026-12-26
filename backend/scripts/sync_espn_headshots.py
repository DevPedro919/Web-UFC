"""
Syncs MMA cutout headshots from ESPN's public player search & CDN into the UFC Analytics API
for personal use, verifying every image URL returns HTTP 200 before saving.

Usage:
  python backend/scripts/sync_espn_headshots.py --limit 300
  python backend/scripts/sync_espn_headshots.py --all
"""

import argparse
import concurrent.futures
import json
import re
import unicodedata
import urllib.parse
import urllib.request

API_BASE = "http://localhost:8080/api/v1"
ESPN_SEARCH = "https://site.web.api.espn.com/apis/common/v3/search"
ESPN_CDN = "https://a.espncdn.com/i/headshots/mma/players/full/{id}.png"
HEADERS = {"User-Agent": "UFC-Analytics-Personal/1.0"}


def normalize_name(name: str) -> str:
    plain = unicodedata.normalize("NFD", name or "")
    plain = "".join(ch for ch in plain if not unicodedata.combining(ch))
    return re.sub(r"\s+", " ", re.sub(r"[^a-z0-9 ]", " ", plain.lower())).strip()


def get_json(url: str):
    req = urllib.request.Request(url, headers=HEADERS)
    with urllib.request.urlopen(req, timeout=6) as resp:
        return json.loads(resp.read().decode("utf-8"))


def post_json(url: str, payload: dict):
    body = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=body,
        headers={**HEADERS, "Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=20) as resp:
        return json.loads(resp.read().decode("utf-8"))


def fetch_target_athletes(limit: int | None, overwrite_wikimedia: bool) -> list[dict]:
    page = 0
    targets = []
    while True:
        data = get_json(f"{API_BASE}/athletes?page={page}&size=100&sort=rankingPosition&dir=asc")
        batch = data.get("data", [])
        if not batch:
            break
        for a in batch:
            photo_url = a.get("photoUrl") or ""
            is_espn = "espncdn.com" in photo_url
            is_placeholder = "placeholder" in photo_url or photo_url.startswith("data:") or not photo_url
            if is_placeholder or (overwrite_wikimedia and not is_espn):
                targets.append(a)
                if limit and len(targets) >= limit:
                    return targets
        meta = data.get("meta") or {}
        if page + 1 >= meta.get("totalPages", 1):
            break
        page += 1
    return targets


def find_espn_headshot(athlete: dict) -> dict | None:
    name = (athlete.get("name") or "").strip()
    if not name:
        return None
    params = urllib.parse.urlencode({"query": name, "limit": 5, "type": "player"})
    try:
        res = get_json(f"{ESPN_SEARCH}?{params}")
        items = res.get("items", [])
        # Exact (accent-insensitive) name match only: never guess a different fighter.
        match = next(
            (item for item in items
             if item.get("sport") == "mma"
             and normalize_name(item.get("displayName") or "") == normalize_name(name)),
            None,
        )
        if not match or not match.get("id"):
            return None

        url = (match.get("headshot") or {}).get("href") or ESPN_CDN.format(id=match["id"])
        head_req = urllib.request.Request(url, headers=HEADERS, method="HEAD")
        with urllib.request.urlopen(head_req, timeout=5) as resp:
            if resp.status != 200:
                return None

        return {
            "athletePublicId": athlete["publicId"],
            "photoUrl": url,
            "photoLicense": "ESPN CDN (uso pessoal)",
        }
    except Exception:
        return None


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--limit", type=int, default=300, help="Max fighters to process")
    parser.add_argument("--all", action="store_true", help="Process all eligible fighters")
    parser.add_argument("--overwrite-wikimedia", action=argparse.BooleanOptionalAction, default=True,
                        help="Also upgrade Wikimedia photos to ESPN cutout headshots (use --no-overwrite-wikimedia to only fill missing photos)") 
    args = parser.parse_args()

    limit = None if args.all else args.limit
    targets = fetch_target_athletes(limit, args.overwrite_wikimedia)
    print(f"Scanning {len(targets)} fighters on ESPN MMA...", flush=True)

    buffer = []
    total_found = 0
    total_updated = 0
    scanned = 0
    batch_num = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=16) as pool:
        for res in pool.map(find_espn_headshot, targets):
            scanned += 1
            if res:
                buffer.append(res)
                total_found += 1
            if len(buffer) >= 50:
                batch_num += 1
                resp = post_json(f"{API_BASE}/ingestion/photos", {"source": "espn-headshots", "photos": buffer})
                run = resp.get("data", {})
                total_updated += run.get("updatedCount", 0)
                print(f"[{scanned}/{len(targets)}] Batch {batch_num}: {run.get('message')}", flush=True)
                buffer.clear()
            elif scanned % 300 == 0:
                print(f"[{scanned}/{len(targets)}] scanned, {total_found} headshots found so far...", flush=True)

    if buffer:
        batch_num += 1
        resp = post_json(f"{API_BASE}/ingestion/photos", {"source": "espn-headshots", "photos": buffer})
        run = resp.get("data", {})
        total_updated += run.get("updatedCount", 0)
        print(f"[{scanned}/{len(targets)}] Batch {batch_num}: {run.get('message')}", flush=True)

    print(f"Done. Total found: {total_found}, Total updated: {total_updated}", flush=True)


if __name__ == "__main__":
    main()
