import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_results import inventory, verify


def case(name, result="Passed"):
    return {"nodeType": "Test Case", "nodeIdentifier": name + "()", "result": result}


def tree(*nodes):
    return {"testNodes": [{"children": [{"children": list(nodes)}]}]}


class ResultTests(unittest.TestCase):
    def test_actual_suite_separation(self):
        offline, live = inventory("offline"), inventory("live")
        self.assertTrue(offline.isdisjoint(live))
        self.assertIn("WeatherUITests/testSaveOfflineReplaceAndErase", offline)
        self.assertIn("DarwinTests/testMissingRevalidationFailsTheAudit", offline)
        self.assertEqual(live, {"LiveWeatherTests/testFirstLiveRefreshAndIndependentComparison"})
        self.assertEqual(verify(tree(*(case(x) for x in offline)), offline), len(offline))

    def test_empty_missing_duplicate_unexpected_and_unsuccessful(self):
        a, b = "Suite/testOne", "Suite/testTwo"
        for data in (tree(), tree(case(a)), tree(case(a), case(a)), tree(case(a), case(b), case(b)),
                     tree(case(a), case("Other/testTwo")), tree(case(a), case(b, "Skipped")),
                     tree(case(a), case(b, "Failed")), tree(case(a), case(b, None))):
            with self.subTest(data=data), self.assertRaises(ValueError):
                verify(data, {a, b})
