"""Offline checks against ECCC web page values collected separately from GeoMet."""
import csv
import json
import unittest
from datetime import datetime
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / "data/eccc"
SAMPLES = DATA / "samples"
PROVINCES = set("AB BC MB NB NL NS NT NU ON PE QC SK YT".split())


def read_rows(path):
    with path.open(encoding="utf-8", newline="") as file:
        return list(csv.DictReader(file, delimiter="\t"))


def sample(name):
    return json.loads((SAMPLES / (name + ".json")).read_bytes())


def inside(point, ring):
    """Odd-even rule for the saved Montréal polygon, away from its boundary."""
    x, y = point
    return sum((b > y) != (d > y) and x < a + (y - b) * (c - a) / (d - b)
               for (a, b), (c, d) in zip(ring, ring[1:])) % 2 == 1


class SourceChecks(unittest.TestCase):
    def test_independent_page_values(self):
        rows = read_rows(SAMPLES / "cases.tsv")
        self.assertEqual({row["province"] for row in rows}, PROVINCES)
        self.assertEqual(len(rows), len(PROVINCES))
        for row in rows:
            with self.subTest(site=row["site"]):
                city = sample(row["geomet"])
                p = city["properties"]
                lang = row["language"]
                self.assertEqual(city["id"], row["geomet"])
                self.assertEqual(p["identifier"], city["id"])
                self.assertEqual(p["name"][lang], row["name"])
                self.assertEqual(p["url"][lang], row["page"])
                self.assertEqual(city["geometry"]["coordinates"],
                                 list(reversed(list(map(float, row["page"].split("coords=")[1].split(","))))))
                obs = p["currentConditions"]
                self.assertEqual(obs["temperature"]["units"][lang], "C")
                self.assertEqual(obs["temperature"]["value"][lang], float(row["celsius"]))
                self.assertEqual(obs["timestamp"][lang], row["observed"])
                group = p["forecastGroup"]
                self.assertEqual(group["timestamp"][lang], row["issued"])
                self.assertEqual([f["textSummary"][lang] for f in group["forecasts"][:2]],
                                 [row["today"], row["tonight"]])

    def test_shared_point_different_observations(self):
        forks, winnipeg = sample("mb-36"), sample("mb-38")
        self.assertEqual(forks["geometry"], winnipeg["geometry"])
        for city, degrees in [(forks, -11.2), (winnipeg, -12.7)]:
            self.assertEqual(city["properties"]["currentConditions"]["temperature"]["value"]["en"], degrees)

    def test_montreal_event_area_and_times(self):
        city = sample("qc-147")
        batch = sample("montreal-alerts")
        self.assertEqual(batch["numberMatched"], batch["numberReturned"])
        feature, = batch["features"]
        region = feature["properties"]
        warning, = city["properties"]["warnings"]
        self.assertEqual(feature["geometry"]["type"], "Polygon")
        outer, *holes = feature["geometry"]["coordinates"]
        point = city["geometry"]["coordinates"]
        self.assertTrue(inside(point, outer))
        self.assertFalse(any(inside(point, ring) for ring in holes))
        self.assertFalse(inside([-73.99, 45.68], outer))  # inside bounding box only
        self.assertEqual(region["province"], "QC")
        self.assertEqual(region["feature_id"], "fea1-953")
        for lang in ("en", "fr"):
            event = warning["url"][lang].split("#")[1]
            self.assertEqual(feature["id"], event + "_" + region["feature_id"])
            self.assertEqual(region["feature_name_" + lang], city["properties"]["region"][lang])
            for key, field in (("publication_datetime", "eventIssue"), ("expiration_datetime", "expiryTime")):
                issued = datetime.fromisoformat(region[key]).replace(microsecond=0)
                self.assertEqual(issued, datetime.fromisoformat(warning[field][lang]))


if __name__ == "__main__":
    unittest.main()
