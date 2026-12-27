"""Offline cross-checks for the importer, coverage and the shipped Kotlin data."""
import csv
import json
import shutil
import tempfile
import unittest
from unittest.mock import patch
from zoneinfo import ZoneInfoNotFoundError
from collections import Counter
from pathlib import Path

from catalogue import DATA, MAIN, build, load_index, matches_point, point, reconcile, resolve, table, unique
from snapshot import capture, project

INDEX = DATA / "index"


class CatalogueChecks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.zones = unique(table(DATA / "zones.tsv"), "site")
        cls.sites, cls.old, cls.cities, cls.captured = reconcile(INDEX, cls.zones)

    def test_reproducible_bundle_report_and_cases(self):
        build(INDEX, check=True)

    def test_invalid_zones_do_not_replace_the_bundle(self):
        code = "s0000430"
        before = MAIN.read_bytes()
        for name in ("America/Invalid_Zone", "America/../Toronto", "UTC", "", None):
            zones = dict(self.zones)
            zones[code] = dict(zones[code], zone=name)
            with self.subTest(name=name), patch("catalogue.table", return_value=list(zones.values())):
                with self.assertRaisesRegex(ValueError, code):
                    build(INDEX, check=False)
                self.assertEqual(before, MAIN.read_bytes())
        with patch("catalogue.ZoneInfo", side_effect=ZoneInfoNotFoundError):
            with self.assertRaisesRegex(RuntimeError, "tzdata"):
                build(INDEX, check=True)

    def test_all_index_codes_and_regional_totals_survive_generation(self):
        with (INDEX / "en.csv").open(encoding="utf-8") as f:
            source = list(csv.reader(f))[2:]
        expected = Counter((r[0], "BC" if r[2] == "HEF" else r[2]) for r in source)
        rows = []
        for block in MAIN.read_text(encoding="utf-8").split('"""')[1::2]:
            rows.extend(line.split("|") for line in block.splitlines())
        self.assertEqual(Counter((r[0], r[1]) for r in rows), expected)
        self.assertEqual(len(source), len({r[0] for r in source}))
        self.assertEqual({r[0] for r in rows}, set(self.sites))
        self.assertEqual(len([r for r in rows if not r[4]]), len({r[6] for r in rows if not r[4]}))

    def test_selected_route_retrieves_the_expected_sample(self):
        for case in table(DATA / "samples/cases.tsv"):
            with self.subTest(site=case["site"]):
                site = self.sites[case["site"]]
                self.assertIsNotNone(site["route"], site["reason"])
                item, zone = site["route"]
                self.assertEqual((site["region"], item["item"], zone["zone"], zone["area"]),
                                 (case["province"], case["geomet"], case["timezone"], case["area"]))
                reply = json.loads((DATA / "samples" / (item["item"] + ".json")).read_bytes())
                self.assertEqual(reply["id"], case["geomet"])
                self.assertEqual(tuple(reply["geometry"]["coordinates"]), point(site))
                self.assertEqual(reply["properties"]["currentConditions"]["temperature"]["value"][case["language"]],
                                 float(case["celsius"]))

    def test_duplicate_and_inconsistent_inputs_are_rejected(self):
        with self.assertRaises(ValueError):
            unique([{"site": "s1"}, {"site": "s1"}], "site")
        with tempfile.TemporaryDirectory() as folder:
            temp = Path(folder)
            shutil.copytree(INDEX, temp, dirs_exist_ok=True)
            path = temp / "fr.csv"
            original = path.read_text(encoding="utf-8")
            path.write_text(original.replace("Ottawa,", "Other,"), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Inconsistent"):
                load_index(temp)
            path.write_text(original.replace("s0000430,", "s9999999,"), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "Mismatched"):
                load_index(temp)

    def test_partial_collection_does_not_publish(self):
        with tempfile.TemporaryDirectory() as folder:
            raw = Path(folder)
            for name in ("en.csv", "fr.csv", "siteList.xml", "sites.geojson"):
                (raw / name).touch()
            (raw / "cities.json").write_text('{"features":[{}],"numberReturned":1,"numberMatched":2}')
            with self.assertRaisesRegex(ValueError, "Incomplete"):
                capture(raw, raw / "index")
            self.assertFalse((raw / "index").exists())

    def test_wrong_point_ambiguous_stale_missing_and_unverified(self):
        site = self.sites["s0000430"]
        item, _ = site["route"]
        for options, gap in [
            ([], "NO_ITEM"), ([dict(item, lon="0")], "NO_ITEM"), ([item, item], "AMBIGUOUS"),
            ([dict(item, updated="2000-01-01T01:00:00Z")], "STALE_ITEM"),
            ([dict(item, updated="2100-01-01T01:00:00Z")], "STALE_ITEM"),
            ([dict(item, updated="unreadable")], "STALE_ITEM"),
            ([dict(item, issuedFr="")], "NO_FORECAST"), ([dict(item, periods=0)], "NO_FORECAST"),
            ([dict(item, issuedEn="2100-01-01T00:00:00Z", issuedFr="2100-01-01T00:00:00Z")], "NO_FORECAST"),
        ]:
            self.assertEqual(resolve(site, options, self.zones, self.captured), (gap, None))
        self.assertEqual(resolve(site, [item], {}, self.captured), ("NO_ZONE", None))

    def test_optional_conditions_and_bilingual_forecast(self):
        city = json.loads((DATA / "samples/qc-147.json").read_bytes())
        p = city["properties"]
        p.pop("currentConditions")
        self.assertGreater(project(city)[8], 0)
        p["forecastGroup"]["forecasts"][0]["textSummary"].pop("fr")
        self.assertEqual(project(city)[8], 0)
        p["identifier"] = "qc-0"
        with self.assertRaisesRegex(ValueError, "identifier"):
            project(city)

    def test_explicit_site_proof_never_enables_a_neighbour(self):
        site = self.sites["s0000220"]
        self.assertTrue(matches_point(site, dict(lon=-57.83, lat=48.94)))
        self.assertFalse(matches_point(site, dict(lon=-57.84, lat=48.94)))
        self.assertFalse(matches_point(dict(site, site="s9999999", lat=48.95), dict(lon=-57.83, lat=48.94)))

    def test_no_unreported_gaps_or_old_aliases(self):
        for site in self.sites.values():
            route = site["route"]
            if route is None:
                self.assertTrue(site["reason"])
                continue
            item, zone = route
            self.assertEqual(item["item"].split("-")[0].upper(), site["region"])
            self.assertEqual([site["en"], site["fr"]], [item["en"], item["fr"]])
            self.assertEqual(point(zone), point(item))
            self.assertTrue(zone["zone"].startswith("America/"))
            self.assertFalse(site["reason"])
        self.assertEqual({r["site"] for r in table(DATA / "zone-checks.tsv")},
                         {k for k, z in self.zones.items() if z["evidence"] == "xml"})


if __name__ == "__main__":
    unittest.main()
