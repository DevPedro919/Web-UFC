"""
Syncs missing athlete nationalities from Wikidata (P27) and ESPN MMA athlete profiles.
Zero AI tokens used; respects API-24 manual overrides via /api/v1/ingestion/nationalities.

Usage:
  python -u backend/scripts/sync_nationalities.py
"""

import concurrent.futures
import json
import re
import urllib.parse
import urllib.request

API_BASE = "http://localhost:8080/api/v1"
SPARQL_URL = "https://query.wikidata.org/sparql"
ESPN_SEARCH = "https://site.web.api.espn.com/apis/common/v3/search"
ESPN_ATHLETE = "https://sports.core.api.espn.com/v2/sports/mma/athletes/{id}"
HEADERS = {"User-Agent": "UFC-Analytics-NationalitySync/1.0"}


def get_json(url: str, timeout: int = 10):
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
    with urllib.request.urlopen(req, timeout=25) as resp:
        return json.loads(resp.read().decode("utf-8"))


def fetch_athletes_missing_nationality() -> list[dict]:
    page = 0
    missing = []
    while True:
        data = get_json(f"{API_BASE}/athletes?page={page}&size=100", timeout=15)
        batch = data.get("data", [])
        if not batch:
            break
        for a in batch:
            if not (a.get("nationality") or "").strip():
                missing.append(a)
        meta = data.get("meta") or {}
        if page + 1 >= meta.get("totalPages", 1):
            break
        page += 1
    return missing


def fetch_wikidata_nationalities() -> dict[str, str]:
    sparql = """
    SELECT ?name ?countryName WHERE {
      ?item wdt:P106 wd:Q11607585 ;
            wdt:P27 ?country ;
            rdfs:label ?name .
      ?country rdfs:label ?countryName .
      FILTER(LANG(?name) = "en")
      FILTER(LANG(?countryName) = "pt" || LANG(?countryName) = "en")
    }
    LIMIT 10000
    """
    params = urllib.parse.urlencode({"query": sparql, "format": "json"})
    res = get_json(f"{SPARQL_URL}?{params}", timeout=60)
    out = {}
    for row in res.get("results", {}).get("bindings", []):
        name = (row.get("name", {}).get("value") or "").strip().lower()
        country = (row.get("countryName", {}).get("value") or "").strip()
        lang = row.get("countryName", {}).get("xml:lang") or ""
        if not name or not country:
            continue
        # Prefer Portuguese country name if available
        if name not in out or lang == "pt":
            out[name] = country
    return out


def lookup_espn_nationality(athlete: dict) -> dict | None:
    name = (athlete.get("name") or "").strip()
    if not name:
        return None
    # Fast path: if photoUrl already has espncdn id, extract it without searching
    photo_url = athlete.get("photoUrl") or ""
    m = re.search(r"/players/full/(\d+)\.png", photo_url)
    espn_id = m.group(1) if m else None

    if not espn_id:
        params = urllib.parse.urlencode({"query": name, "limit": 3, "type": "player"})
        try:
            res = get_json(f"{ESPN_SEARCH}?{params}", timeout=6)
            for item in res.get("items", []):
                if item.get("sport") == "mma" and (item.get("displayName") or "").strip().lower() == name.lower():
                    espn_id = str(item.get("id"))
                    break
        except Exception:
            return None

    if not espn_id:
        return None

    try:
        prof = get_json(ESPN_ATHLETE.format(id=espn_id), timeout=6)
        cit = prof.get("citizenship") or (prof.get("birthPlace") or {}).get("country")
        city = (prof.get("birthPlace") or {}).get("city")
        if cit and str(cit).strip():
            return {
                "athletePublicId": athlete["publicId"],
                "nationality": str(cit).strip(),
                "birthplace": str(city).strip() if city else None,
            }
    except Exception:
        return None
    return None


def main():
    missing = fetch_athletes_missing_nationality()
    print(f"Athletes without nationality: {len(missing)}", flush=True)
    if not missing:
        return

    wiki_nat = fetch_wikidata_nationalities()
    print(f"Wikidata MMA nationalities loaded: {len(wiki_nat)}", flush=True)

    matched = []
    remaining = []
    for a in missing:
        name_low = (a.get("name") or "").strip().lower()
        if name_low in wiki_nat:
            matched.append({
                "athletePublicId": a["publicId"],
                "nationality": wiki_nat[name_low],
                "birthplace": None,
            })
        else:
            remaining.append(a)

    print(f"Matched via Wikidata: {len(matched)}. Querying ESPN for remaining {len(remaining)}...", flush=True)

    total_updated = 0
    for i in range(0, len(matched), 100):
        resp = post_json(f"{API_BASE}/ingestion/nationalities", {
            "source": "wikidata-p27",
            "athletes": matched[i : i + 100],
        })
        total_updated += resp.get("data", {}).get("updatedCount", 0)

    buffer = []
    scanned = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=16) as pool:
        for res in pool.map(lookup_espn_nationality, remaining):
            scanned += 1
            if res:
                buffer.append(res)
            if len(buffer) >= 50:
                resp = post_json(f"{API_BASE}/ingestion/nationalities", {
                    "source": "espn-citizenship",
                    "athletes": buffer,
                })
                total_updated += resp.get("data", {}).get("updatedCount", 0)
                print(f"[{scanned}/{len(remaining)}] ESPN batch saved (total updated: {total_updated})", flush=True)
                buffer.clear()
            elif scanned % 400 == 0:
                print(f"[{scanned}/{len(remaining)}] ESPN scanned...", flush=True)

    if buffer:
        resp = post_json(f"{API_BASE}/ingestion/nationalities", {
            "source": "espn-citizenship",
            "athletes": buffer,
        })
        total_updated += resp.get("data", {}).get("updatedCount", 0)

    print(f"Done. Total nationalities updated: {total_updated}", flush=True)


if __name__ == "__main__":
    main()
