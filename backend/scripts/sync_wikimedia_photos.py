"""
Syncs licensed fighter photos from Wikidata (P18) + Wikimedia Commons into the UFC Analytics API.
1 single SPARQL query fetches all MMA fighters with Commons images, then checks open licenses in batches of 40.
Zero AI tokens used; respects API-25 (only imports photos with an explicit open license).

Usage:
  python backend/scripts/sync_wikimedia_photos.py
"""

import argparse
import json
import time
import urllib.parse
import urllib.request

API_BASE = "http://localhost:8080/api/v1"
SPARQL_URL = "https://query.wikidata.org/sparql"
COMMONS_API = "https://commons.wikimedia.org/w/api.php"
HEADERS = {"User-Agent": "UFC-Analytics-PhotoSync/1.0 (https://github.com/local/ufc-analytics)"}

OPEN_LICENSE_KEYWORDS = ("cc", "public domain", "pd", "attribution", "gfdl", "free")


def get_json(url: str, timeout: int = 60):
    req = urllib.request.Request(url, headers=HEADERS)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def post_json(url: str, payload: dict):
    body = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=body,
        headers={**HEADERS, "Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read().decode("utf-8"))


def fetch_athletes_missing_photos() -> dict[str, dict]:
    page = 0
    by_name = {}
    while True:
        data = get_json(f"{API_BASE}/athletes?page={page}&size=100")
        batch = data.get("data", [])
        if not batch:
            break
        for a in batch:
            photo_url = a.get("photoUrl") or ""
            if "placeholder" in photo_url or not a.get("photoLicense"):
                name = (a.get("name") or "").strip().lower()
                if name:
                    by_name[name] = a
        meta = data.get("meta") or {}
        if page + 1 >= meta.get("totalPages", 1):
            break
        page += 1
    return by_name


def fetch_wikidata_mma_images() -> dict[str, str]:
    sparql = """
    SELECT ?name ?img WHERE {
      ?item wdt:P106 wd:Q11607585 ;
            wdt:P18 ?img ;
            rdfs:label ?name .
      FILTER(LANG(?name) = "en")
    }
    LIMIT 5000
    """
    params = urllib.parse.urlencode({"query": sparql, "format": "json"})
    res = get_json(f"{SPARQL_URL}?{params}", timeout=60)
    out = {}
    for row in res.get("results", {}).get("bindings", []):
        name = (row.get("name", {}).get("value") or "").strip().lower()
        img = (row.get("img", {}).get("value") or "").strip()
        if name and img and name not in out:
            out[name] = img
    return out


def fetch_commons_licenses(matches: list[tuple[dict, str]]) -> list[dict]:
    results = []
    for i in range(0, len(matches), 40):
        chunk = matches[i : i + 40]
        file_map = {}
        for athlete, img_url in chunk:
            filename = urllib.parse.unquote(img_url.split("/")[-1])
            file_map[f"File:{filename}"] = (athlete, img_url)

        params = urllib.parse.urlencode({
            "action": "query",
            "titles": "|".join(file_map.keys()),
            "prop": "imageinfo",
            "iiprop": "extmetadata|url",
            "format": "json",
        })
        res = get_json(f"{COMMONS_API}?{params}")
        query = res.get("query", {})
        norm = {n["to"]: n["from"] for n in query.get("normalized", [])}

        for page in query.get("pages", {}).values():
            ftitle = page.get("title")
            orig = norm.get(ftitle, ftitle)
            pair = file_map.get(orig) or file_map.get(ftitle)
            if not pair:
                continue
            athlete, fallback_url = pair
            info = (page.get("imageinfo") or [{}])[0]
            meta = info.get("extmetadata", {})
            license_short = (meta.get("LicenseShortName", {}).get("value") or "").strip()
            direct_url = info.get("url") or fallback_url
            if not license_short:
                continue
            low = license_short.lower()
            if not any(k in low for k in OPEN_LICENSE_KEYWORDS):
                continue
            results.append({
                "athletePublicId": athlete["publicId"],
                "photoUrl": direct_url,
                "photoLicense": license_short,
            })
        time.sleep(0.5)
    return results


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--dry-run", action="store_true", help="Only print matches without uploading")
    args = parser.parse_args()

    missing = fetch_athletes_missing_photos()
    print(f"Athletes without licensed photo in API: {len(missing)}")

    wiki_images = fetch_wikidata_mma_images()
    print(f"MMA fighters with P18 image in Wikidata: {len(wiki_images)}")

    matches = [(athlete, wiki_images[name]) for name, athlete in missing.items() if name in wiki_images]
    print(f"Matched by name: {len(matches)}")

    licensed = fetch_commons_licenses(matches)
    print(f"Verified with open license on Wikimedia Commons: {len(licensed)}")

    if args.dry_run:
        return

    total_updated = 0
    for i in range(0, len(licensed), 50):
        chunk = licensed[i : i + 50]
        resp = post_json(f"{API_BASE}/ingestion/photos", {"source": "wikimedia-commons", "photos": chunk})
        run = resp.get("data", {})
        total_updated += run.get("updatedCount", 0)
        print(f"Upload batch {i // 50 + 1}: {run.get('message')}")

    print(f"Done. Total updated: {total_updated}")


if __name__ == "__main__":
    main()
