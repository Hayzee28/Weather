"""Ad hoc capture only. Ordinary catalogue builds and tests never use the network."""
import argparse
import csv
import hashlib
import json
import re
from pathlib import Path
from time import sleep
from urllib.error import HTTPError
from urllib.request import Request, urlopen
from xml.etree import ElementTree

DATA = Path(__file__).resolve().parents[2] / "data/eccc"
BASE = "https://dd.weather.gc.ca/today/citypage_weather/"
URLS = {
    "en.csv": BASE + "docs/site_list_en.csv",
    "fr.csv": BASE + "docs/site_list_fr.csv",
    "siteList.xml": BASE + "xml/siteList.xml",
    "sites.geojson": "https://collaboration.cmc.ec.gc.ca/cmc/cmos/public_doc/msc-data/citypage-weather/site_list_en.geojson",
    "cities.json": "https://api.weather.gc.ca/collections/citypageweather-realtime/items?limit=1000&f=json",
}


def write_table(file, header, rows):
    with file.open("w", encoding="utf-8", newline="") as out:
        writer = csv.writer(out, delimiter="\t", lineterminator="\n")
        writer.writerow(header.split())
        writer.writerows(sorted(rows))


def project(item):
    p = item["properties"]
    key = item["id"]
    if key != p["identifier"] or not re.fullmatch("[a-z]{2}-[a-z0-9]+", key):
        raise ValueError(f"Conflicting or invalid identifier {key}")
    if item["geometry"]["type"] != "Point":
        raise ValueError(f"Expected a site point for {key}")
    group = p.get("forecastGroup") or {}
    periods = group.get("forecasts") or []
    issued = group.get("timestamp") or {}
    bilingual = all((f.get("textSummary") or {}).get(lang)
                    and f.get("period", {}).get("textForecastName", {}).get(lang)
                    for f in periods for lang in ("en", "fr"))
    obs = p.get("currentConditions") or {}
    return [key, p["name"]["en"], p["name"]["fr"], *item["geometry"]["coordinates"],
            p["lastUpdated"], issued.get("en"), issued.get("fr"), len(periods) if bilingual else 0,
            int((obs.get("temperature", {}).get("value") or {}).get("en") is not None),
            (p.get("region") or {}).get("en"), (p.get("region") or {}).get("fr"), int(bool(obs.get("condition")))]


def capture(raw, output):
    bodies = {name: (raw / name).read_bytes() for name in URLS}
    collection = json.loads(bodies["cities.json"])
    features = collection["features"]
    if not features or len(features) != collection["numberReturned"] or len(features) != collection["numberMatched"]:
        raise ValueError("Incomplete GeoMet collection. Retrieve all pages before replacing the snapshot.")
    cities = [project(f) for f in features]
    old = [f["properties"] for f in json.loads(bodies["sites.geojson"])["features"]]
    sites = ElementTree.fromstring(bodies["siteList.xml"])
    metadata = {
        "captured": collection["timeStamp"],
        "matched": collection["numberMatched"],
        "sources": {name: {"url": url, "sha256": hashlib.sha256(bodies[name]).hexdigest()}
                    for name, url in URLS.items()},
    }
    output.mkdir(parents=True, exist_ok=True)
    for lang in ("en", "fr"):
        # Remove trailing blanks on empty highway coordinates, retaining both empty columns.
        name = lang + ".csv"
        lines = bodies[name].decode("utf-8-sig").splitlines()
        (output / name).write_text("".join(line.rstrip() + "\n" for line in lines), encoding="utf-8")
    write_table(output / "xml.tsv", "site en fr region",
                [[e.attrib["code"], e.findtext("nameEn"), e.findtext("nameFr"), e.findtext("provinceCode")]
                 for e in sites.findall("site")])
    write_table(output / "geojson.tsv", "site en region lon lat",
                [[p[k] for k in ("Codes", "English Names", "Province Codes", "Longitude", "Latitude")] for p in old])
    write_table(output / "geomet.tsv",
                "item en fr lon lat updated issuedEn issuedFr periods temperature regionEn regionFr condition", cities)
    (output / "sources.json").write_text(json.dumps(metadata, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="scratch directory outside the source tree")
    args = parser.parse_args()
    args.directory.mkdir(parents=True, exist_ok=False)
    for name, url in URLS.items():
        request = Request(url, headers={"User-Agent": "Weather-Catalogue/1 (+https://github.com/Hayzee28/Weather)"})
        for attempt in range(3):
            try:
                with urlopen(request, timeout=90) as response:
                    (args.directory / name).write_bytes(response.read())
                break
            except HTTPError as error:
                if error.code not in (502, 503, 504) or attempt == 2 or error.headers.get("Retry-After"):
                    raise
                sleep(2 ** (attempt + 1))
    capture(args.directory, args.directory / "index")
