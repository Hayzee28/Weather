"""Build portable Kotlin catalogue data and an auditable coverage report offline."""
import argparse
import csv
import json
import re
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError
from collections import Counter, defaultdict
from datetime import datetime, timedelta
from pathlib import Path
from xml.etree import ElementTree

from snapshot import DATA

ROOT = DATA.parents[1]
MAIN = ROOT / "shared/src/commonMain/kotlin/weather/CanadianSites.kt"
TEST = ROOT / "shared/src/commonTest/kotlin/weather/CanadianCases.kt"
REPORT = ROOT / "docs/coverage.md"


def table(path):
    with path.open(encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f, delimiter="\t"))


def unique(rows, key):
    result = {}
    for row in rows:
        value = row[key]
        if not value or value in result:
            raise ValueError(f"Empty or duplicate {key}: {value}")
        result[value] = row
    return result


def csv_sites(path):
    with path.open(encoding="utf-8-sig", newline="") as file:
        reader = csv.reader(file)
        next(reader)
        next(reader)
        rows = []
        for code, name, region, lat, lon in reader:
            lat, lon = lat.strip(), lon.strip().replace("O", "W")
            if not re.fullmatch(r"s[0-9]+", code) or not name.strip():
                raise ValueError(f"Invalid site {code}")
            if lat or lon:
                if not lat.endswith("N") or not lon.endswith("W"):
                    raise ValueError(f"Invalid coordinate for {code}")
                lat, lon = float(lat[:-1]), -float(lon[:-1])
                if not (0 < lat < 90 and -180 < lon < 0):
                    raise ValueError(f"Out of range for {code}")
            rows.append(dict(site=code, name=name, region=region, lat=lat, lon=lon))
    return unique(rows, "site")


def load_index(path):
    en, fr = (csv_sites(path / (lang + ".csv")) for lang in ("en", "fr"))
    sites = unique(table(path / "xml.tsv"), "site")
    if not sites or en.keys() != fr.keys() or en.keys() != sites.keys():
        raise ValueError("Mismatched site code sets across CSV and XML")
    for code, site in sites.items():
        a, b = en[code].copy(), fr[code].copy()
        if a.pop("name") != site["en"] or b.pop("name") != site["fr"] or a != b or site["region"] != a["region"]:
            raise ValueError(f"Inconsistent site {code}")
        site.update(a)
    return sites


def point(row):
    return float(row["lon"]), float(row["lat"])


def matches_point(site, item):
    if point(item) == point(site):
        return True
    # A coordinate correction needs a dated report naming the exact site.
    files = list((DATA / "samples").glob(f'*_MSC_CitypageWeather_{site["site"]}_en.xml'))
    if len(files) != 1:
        return False
    location = ElementTree.parse(files[0]).find("location")
    name = location.find("name")
    return (name.get("code") == site["site"] and name.text == site["en"]
            and location.find("province").get("code").upper() == site["region"]
            and point(item) == (-float(name.get("lon")[:-1]), float(name.get("lat")[:-1])))


def recent(stamp, captured, hours, lead_minutes=0):
    if not stamp:
        return False
    try:
        delta = captured - datetime.fromisoformat(stamp)
    except (TypeError, ValueError):
        return False
    return timedelta(minutes=-lead_minutes) <= delta <= timedelta(hours=hours)


def validate_zone(site, name):
    try:
        if not name or not name.startswith("America/"):
            raise ValueError()
        ZoneInfo(name)
    except (ValueError, ZoneInfoNotFoundError) as error:
        raise ValueError(f"Invalid IANA zone for {site}: {name!r}") from error


def resolve(site, candidates, zones, captured):
    if not site["lat"]:
        return "NO_INDEX_POINT", None
    matching = [row for row in candidates if matches_point(site, row)]
    if not matching:
        return "NO_ITEM", None
    if len(matching) != 1:
        return "AMBIGUOUS", None
    item, = matching
    if not recent(item["updated"], captured, 3):
        return "STALE_ITEM", None
    # ECCC can publish a scheduled forecast early. See samples/early-issues.tsv.
    if (int(item["periods"]) < 2 or item["issuedEn"] != item["issuedFr"]
            or not recent(item["issuedEn"], captured, 24, lead_minutes=30)):
        return "NO_FORECAST", None
    zone = zones.get(site["site"])
    if zone:
        validate_zone(site["site"], zone.get("zone"))
    if (not zone or zone["item"] != item["item"] or zone["name"] != site["en"]
            or point(zone) != point(item)):
        return "NO_ZONE", None
    return "", (item, zone)


def reconcile(path, zones):
    meta = json.loads((path / "sources.json").read_text(encoding="utf-8"))
    captured = datetime.fromisoformat(meta["captured"])
    cities = unique(table(path / "geomet.tsv"), "item")
    if not cities or len(cities) != meta["matched"]:
        raise ValueError("Incomplete GeoMet snapshot")
    by_name = defaultdict(list)
    for item, row in cities.items():
        by_name[item.split("-")[0].upper(), row["en"], row["fr"]].append(row)
    sites = load_index(path)
    assigned = set()
    for site in sites.values():
        options = by_name[site["region"], site["en"], site["fr"]]
        site["reason"], site["route"] = resolve(site, options, zones, captured)
        if site["route"]:
            key = site["route"][0]["item"]
            if key in assigned:
                raise ValueError(f"Reused item {key}")
            assigned.add(key)
    legacy = unique(table(path / "geojson.tsv"), "site")
    return sites, legacy, cities, captured


def encode(value):
    return json.dumps(str(value), ensure_ascii=False).replace("$", "\\$")


def kotlin_data(sites):
    lines = ["// Generated by tools/catalogue/catalogue.py. Data Source: Environment and Climate Change Canada.",
             "package weather", "", "// Site, jurisdiction, names, gap, zone, item, longitude, latitude, public zone.",
             "internal val canadianSites = listOf("]
    rows = []
    for code, site in sorted(sites.items()):
        region = "BC" if site["region"] == "HEF" else site["region"]
        fields = [code, region, site["en"], site["fr"], site["reason"]]
        if site["route"]:
            city, zone = site["route"]
            fields.extend([zone["zone"], city["item"], city["lon"], city["lat"], zone["area"]])
        if any(any(ch in field for ch in '|\r\n"$\\') for field in fields):
            raise ValueError(f"Unsupported field in {code}")
        rows.append("|".join(fields))
    # Keep string literals comfortably below the JVM constant pool limit.
    for start in range(0, len(rows), 200):
        lines.append('    """' + "\n".join(rows[start:start + 200]) + '""",')
    return "\n".join(lines + [")", ""])


def kotlin_cases():
    lines = ["// Generated from data/eccc/samples/cases.tsv and original GeoMet replies.",
             "package weather", "", "internal val canadianCases = listOf("]
    for row in table(DATA / "samples/cases.tsv"):
        reply = json.loads((DATA / "samples" / (row["geomet"] + ".json")).read_bytes())
        obs = reply["properties"]["currentConditions"]
        fields = [row[k] for k in ("name", "province", "site", "geomet", "timezone", "area")]
        lines.append("    NationalCase(" + ", ".join(map(encode, fields)) +
                     f', {float(row["celsius"])}, {encode(reply["id"])}, {obs["temperature"]["value"][row["language"]]}),')
    return "\n".join(lines + [")", ""])


def coverage(sites, old, cities, captured):
    ready = [s["route"][0] for s in sites.values() if s["route"]]
    assigned = {item["item"] for item in ready}
    counts = Counter(s["region"] for s in sites.values())
    names = Counter(s["en"] for s in sites.values())
    common = sites.keys() & old.keys()
    changed = [k for k in sorted(common) if sites[k]["en"] != old[k]["en"] or
               sites[k]["region"] != old[k]["region"] or not sites[k]["lat"] or point(sites[k]) != point(old[k])]
    rows = [
        "# Canadian forecast coverage", "",
        f"GeoMet snapshot at {captured.isoformat()}. [Sources and method](eccc.md) · [Inputs](../data/eccc/index)", "",
        f"All {len(sites)} codes agree across both CSVs and the XML. Zero duplicate codes or omissions. "
        f"{len(ready)} have a verified route and {len(sites)-len(ready)} are unavailable through this reader. "
        f"{sum(r['temperature']=='0' for r in ready)} routed reports lacked temperature and "
        f"{sum(r['condition']=='0' for r in ready)} lacked condition text.", "",
        "| Source jurisdiction | Indexed | Selectable | Unavailable |", "|---|---:|---:|---:|",
    ]
    for region, total in sorted(counts.items()):
        n = sum(s["region"] == region and bool(s["route"]) for s in sites.values())
        rows.append(f"| {region} | {total} | {n} | {total-n} |")
    rows += ["", "HEF denotes BC seasonal highway products. The catalogue displays BC.", "",
             "Repeated English names · " + ", ".join(sorted(n for n, count in names.items() if count > 1)), "",
             "## Unavailable through GeoMet", "",
             "| Site | Name | Source | Reason |", "|---|---|---|---|"]
    for k, s in sorted(sites.items()):
        if s["reason"]:
            rows.append(f'| {k} | {s["en"]} | {s["region"]} | {s["reason"]} |')
    rows += ["", "## Source differences", "",
             f"Of {len(old)} older GeoJSON codes, {len(common)} overlap, {len(old)-len(common)} occur only in GeoJSON "
             f"and {len(sites)-len(common)} occur only in the current index. "
             f"{len(changed)} shared codes have changed English names, jurisdiction or points. "
             "The old list never overrides the current index.", "",
             "**Current index only** · " + ", ".join(sorted(sites.keys() - old.keys())), "",
             "Compare [current names and points](../data/eccc/index/en.csv) with the [older rows](../data/eccc/index/geojson.tsv) by site code.", "",
             "### Older GeoJSON only", "", "| Site | Name | Province or territory |", "|---|---|---|"]
    for k in sorted(old.keys() - sites.keys()):
        rows.append(f'| {k} | {old[k]["en"]} | {old[k]["region"]} |')
    rows += ["", "### GeoMet items excluded from selection", "",
             "| Item | Name | Updated UTC | Bilingual periods |", "|---|---|---|---:|"]
    for k in sorted(cities.keys() - assigned):
        row = cities[k]
        rows.append(f'| {k} | {row["en"]} | {row["updated"]} | {row["periods"]} |')
    return "\n".join(rows) + "\n"


def build(index, check):
    zones = unique(table(DATA / "zones.tsv"), "site")
    try:
        ZoneInfo("America/Toronto")
    except ZoneInfoNotFoundError as error:
        raise RuntimeError("Install system IANA zone data or Python tzdata before generating") from error
    for site, row in zones.items():
        validate_zone(site, row.get("zone"))
    sites, old, cities, captured = reconcile(index, zones)
    outputs = {MAIN: kotlin_data(sites), TEST: kotlin_cases(), REPORT: coverage(sites, old, cities, captured)}
    for path, value in outputs.items():
        if check:
            if not path.is_file() or path.read_bytes() != value.encode():
                raise SystemExit(f"Regenerate {path.name}")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(value.encode())
    print(f"{len(sites)} sites", dict(Counter(site["reason"] or "SELECTABLE" for site in sites.values())))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--index", type=Path, default=DATA / "index")
    args = parser.parse_args()
    build(args.index, args.check)
