"""Exercise the standard APK on a disposable emulator. Never log UI dumps or private records."""
from datetime import datetime
import json
import re
import subprocess
import time
from urllib.request import Request, urlopen
import xml.etree.ElementTree as ET
from zoneinfo import ZoneInfo


def adb(*args):
    return subprocess.check_output(["adb", "-e", *args], timeout=35).decode()


def launch():
    adb("shell", "am", "start", "-W", "-S", "-n", "weather.canada/weather.MainActivity")


def find(label, scroll=False):
    for _ in range(12):
        adb("shell", "uiautomator", "dump", "/sdcard/weather.xml")
        page = ET.fromstring(adb("exec-out", "cat", "/sdcard/weather.xml"))
        for node in page.iter("node"):
            if label in node.get("text", "") or label == node.get("class"):
                return node.get("text", ""), node.get("bounds")
        if scroll:
            adb("shell", "input", "swipe", "550", "2050", "550", "560", "330")
        time.sleep(0.6)
    raise RuntimeError(f"Expected screen element missing: {label}")


def tap(label, scroll=False):
    _, bounds = find(label, scroll)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", bounds))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(0.6)


def choose(query, label):
    tap("android.widget.EditText")
    adb("shell", "input", "text", query)
    tap(label)
    find("Get weather")


def saved_report():
    raw = adb("exec-out", "run-as", "weather.canada", "cat", "no_backup/weather-v1.json")
    return json.loads(raw)["area"]["latest"]


def instant(stamp):
    return datetime.fromisoformat(stamp.replace("Z", "+00:00"))


def compare(report, feature, temperature, observed):
    """Independently compare the displayed observation and accepted report to GeoMet."""
    forecast = report["forecast"]
    assert forecast["selection"]["site"] == {"source": "ECCC", "code": "s0000635"}
    assert feature["id"] == feature["properties"]["identifier"] == "qc-147"
    source = feature["properties"]
    current = source["currentConditions"]
    reading = current["temperature"]
    assert reading["units"]["en"] == "C"
    assert float(temperature.removesuffix(" °C")) == reading["value"]["en"]
    assert forecast["conditions"]["temperatureCelsius"] == reading["value"]["en"]
    assert forecast["conditions"]["description"] == current["condition"]["en"]
    timestamp = instant(current["timestamp"]["en"])
    assert instant(forecast["conditions"]["observedAt"]) == timestamp
    local = timestamp.astimezone(ZoneInfo("America/Toronto"))
    offset = local.strftime("%z")
    assert f"{local:%Y-%m-%d} · {local:%H:%M} UTC{offset[:3]}:{offset[3:]}" in " ".join(observed.split())
    group = source["forecastGroup"]
    assert instant(forecast["issuedAt"]) == instant(group["timestamp"]["en"])
    assert len(forecast["periods"]) >= 2
    assert forecast["periods"] == [
        {"label": item["period"]["textForecastName"]["en"], "text": item["textSummary"]["en"]}
        for item in group["forecasts"]
    ]


def refresh(previous):
    tap("Refresh")
    find("Refresh")
    updated = saved_report()
    assert instant(updated["downloadedAt"]) > instant(previous["downloadedAt"])
    return updated


def exercise():
    choose("Ottawa", "Ottawa, ON")
    tap("Get weather")
    find("Current conditions")
    find("Refresh")
    tap("Change area")
    choose("Montreal", "Montréal, QC")
    tap("Save this area")
    find("Saved on this device")
    tap("Get weather")
    find("Refresh")
    report = refresh(saved_report())
    find("Montréal, QC")
    find("Environment and Climate Change Canada")
    temperature, _ = find("°C")
    observed, _ = find("Observed")
    request = Request("https://api.weather.gc.ca/collections/citypageweather-realtime/items/qc-147?f=json",
                      headers={"User-Agent": "Weather-acceptance/1.0"})
    with urlopen(request, timeout=25) as response:
        compare(report, json.load(response), temperature, observed)
    print("LIVE PASS · region change, save, refresh, displayed reading and local time, ECCC conditions, issue time and all periods")

    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    launch()
    find("Cached forecast")
    find("Montréal, QC")
    find("Current conditions")
    assert find("°C")[0] == temperature and saved_report() == report
    adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
    time.sleep(5)
    refresh(report)
    print("LIVE PASS · saved report after offline cold start and new download after reconnect")
    tap("Clear all local data", scroll=True)
    find("Find your forecast")
    launch()
    find("Find your forecast")
    assert "weather-v1" not in adb("shell", "run-as", "weather.canada", "ls", "no_backup")
    print("LIVE PASS · erase and clean restart")


if __name__ == "__main__":
    try:
        exercise()
    finally:
        adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
        adb("shell", "rm", "-f", "/sdcard/weather.xml", "/sdcard/launch.xml")
