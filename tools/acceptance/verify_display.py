"""Check a single simulator's display.txt or WeatherCheck logcat output."""
import sys
from collections import Counter

LAYOUTS = ("360 dp 150%", "800 dp 150%", "native")
SCENARIOS = (
    "MONTREAL", "VANCOUVER", "OTTAWA", "STALE", "FAILED",
    "REPLACE_EN", "REPLACE_FR", "RETRY_EN", "RETRY_FR", "CACHED_EN", "CACHED_FR",
)
EXPECTED = {f"PASS {layout} {scenario}" for layout in LAYOUTS for scenario in SCENARIOS} | {"PASS picker resize"}


def verify(lines):
    records = []
    for line in lines:
        # Android's threadtime prefix ends with the tag. Apple writes plain lines.
        record = line.rpartition("WeatherCheck:")[-1].strip()
        if not record or record.startswith("---------"):
            continue
        if record.startswith("DISPLAY FAILED"):
            raise ValueError(record)
        records.append(record)
    count = len(EXPECTED)
    if not records or not records[-1].startswith("DISPLAY PASS "):
        raise ValueError(f"No final display result after {len(records)} records (timeout or crash)")
    if records.pop() != f"DISPLAY PASS {count}/{count}":
        raise ValueError(f"Incorrect display total, expected {count}/{count}")
    actual = Counter(records)
    missing = sorted(EXPECTED - actual.keys())
    extra = sorted(actual.keys() - EXPECTED)
    duplicates = sorted(key for key, n in actual.items() if n > 1)
    if missing or extra or duplicates:
        raise ValueError(f"Missing {missing}, unexpected {extra}, repeated {duplicates}")
    return count


if __name__ == "__main__":
    try:
        passed = verify(sys.stdin)
    except ValueError as error:
        sys.exit(f"Display verification failed · {error}")
    print(f"Verified {passed} distinct display checks")
