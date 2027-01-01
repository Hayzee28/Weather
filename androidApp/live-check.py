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


def screen():
    # An interrupted dump can leave the previous screen on disk. Never reuse it.
    path = "/sdcard/weather.xml"
    adb("shell", "rm", "-f", path)
    adb("shell", "uiautomator", "dump", path)
    xml = adb("exec-out", "cat", path)
    if not xml.startswith("<"):
        return []
    return [(node.get("text", ""), node.get("class"), node.get("bounds"))
            for node in ET.fromstring(xml).iter("node") if node.get("package") == "weather.canada"]


def find(label, scroll=False, *, up=False):
    """Match one text fragment or class, or an exact name from a tuple of controls."""
    for _ in range(12):
        page = screen()
        for text, kind, bounds in page:
            matches = text in label if isinstance(label, tuple) else label in text or label == kind
            if matches:
                return text, bounds
        if (scroll or up) and page:
            # Overlap pages so a short action or timestamp cannot slip between dumps.
            start, end = ("800", "1700") if up else ("1700", "800")
            adb("shell", "input", "swipe", "550", start, "550", end, "650")
        time.sleep(0.6)
    # Only allow fixed UI labels into CI output, never a screen dump.
    known = ("Get weather", "Refresh", "Checking weather", "Retry weather", "Saved on this device",
             "No connection", "timed out", "service is unavailable", "incomplete or invalid",
             "Last observed", "Observation age", "Find your forecast", "Change area", "Local forecast")
    visible = [item for item in known if any(item in text for text, _, _ in page)]
    raise RuntimeError(f"Expected {label!r}, visible controls and states: {visible}")


def tap(label, scroll=False, *, up=False):
    _, bounds = find(label, scroll, up=up)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", bounds))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(0.8)


def download(action):
    tap(action)
    # Give the real request time to finish. Retry through the app only if it offers
    # recovery from a transient transport failure. Invalid replies must fail.
    for attempt in range(2):
        for poll in range(12):
            labels = {value for value, _, _ in screen()}
            if poll == 2 and action == "Get weather" and action in labels:
                print("Picker transition left the request button idle, repeating tap")
                tap(action)
                continue
            if "Refresh" in labels:
                # Several warning summaries can push the reading below the first screen.
                if not any(label.startswith("Last observed ") for label in labels):
                    find("Last observed", scroll=True)
                    top()
                return
            if "Retry weather" in labels:
                if "The reply was incomplete or invalid." in labels:
                    raise RuntimeError("The app rejected the provider reply")
                if attempt == 0:
                    print("Live request offered retry, using Retry weather")
                    time.sleep(3)
                    tap("Retry weather")
                    break
                raise RuntimeError("Live request failed after explicit retry")
            time.sleep(0.7)
        else:
            # Surface a specific missing state rather than recording a successful tap.
            find("Refresh")
            find("Last observed", scroll=True)
            top()
            return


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


def observation():
    observed, _ = find("Last observed", scroll=True)
    # Bracket the UI dump with the emulator's clock, independent of the CI host.
    start = int(adb("shell", "date", "+%s"))
    age, _ = find("Observation age ·", scroll=True)
    end = int(adb("shell", "date", "+%s"))
    return observed, age, start, end


def check_observation(timestamp, observed, age, start, end):
    local = timestamp.astimezone(ZoneInfo("America/Toronto"))
    offset = local.strftime("%z")
    expected = f"Last observed {local:%Y-%m-%d} · {local:%H:%M} UTC{offset[:3]}:{offset[3:]}"
    assert " ".join(observed.split()) == expected, "Incorrect observation time"

    def age_at(second):
        minutes = int((second - timestamp.timestamp()) // 60)
        if minutes < 0:
            return "Unknown (future time)"
        if minutes == 0:
            return "< 1 min"
        if minutes < 60:
            return f"{minutes} min"
        if minutes < 1440:
            return f"{minutes // 60} h {minutes % 60} min"
        return f"{minutes // 1440} d {minutes // 60 % 24} h"

    # The UI clock ticks once a second and the dump may cross a minute boundary.
    assert age in {f"Observation age · {age_at(t)}" for t in (start - 1, end)}, "Incorrect observation age"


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
    check_observation(timestamp, *observed)
    group = source["forecastGroup"]
    assert instant(forecast["issuedAt"]) == instant(group["timestamp"]["en"])
    assert len(forecast["periods"]) >= 2
    assert forecast["periods"] == [
        {"label": item["period"]["textForecastName"]["en"], "text": item["textSummary"]["en"]}
        for item in group["forecasts"]
    ]


def detail_time(label):
    text, _ = find(label, scroll=True)
    stamp = re.fullmatch(re.escape(label) + r" (\d{4}-\d{2}-\d{2}) · (\d{2}:\d{2}:\d{2}) UTC([+-]\d{2}:\d{2})",
                         " ".join(text.split()))
    if not stamp:
        raise RuntimeError(f"Missing precise {label} time")
    date, clock, offset = stamp.groups()
    value = datetime.fromisoformat(f"{date}T{clock}{offset}")
    if value.utcoffset() != value.astimezone(ZoneInfo("America/Toronto")).utcoffset():
        raise RuntimeError(f"Incorrect local offset for {label}")
    return value


def local_details(cached=False):
    credit, _ = find("Data source", scroll=True)
    if " ".join(credit.split()) != "Data source · Environment and Climate Change Canada":
        raise RuntimeError("Missing ECCC credit")
    tap("Forecast details and licence", scroll=True)
    find("Hide forecast details")
    issued = detail_time("Issued")
    downloaded = detail_time("Downloaded ·")
    if not cached and detail_time("Last attempt ·") > downloaded:
        raise RuntimeError("No download for the latest attempt")
    # Verify the selectable address and external control without leaving Weather.
    address, _ = find("https://eccc-msc.github.io/", scroll=True)
    if address != "https://eccc-msc.github.io/open-data/en/licence/":
        raise RuntimeError("Unexpected ECCC licence address")
    find("ECCC data licence", scroll=True)
    tap("Hide forecast details", up=True)
    find("Forecast details and licence")
    return issued, downloaded


def top():
    # The rotation fixture opens the French screen, whose language button says English.
    find(("Français", "English"), up=True)


def verify_first_refresh():
    find("Montréal, QC")
    _, before = local_details()
    top()
    download("Refresh")
    find("Montréal, QC")
    issued, after = local_details()
    if after <= before:
        raise RuntimeError("Refresh produced no new receipt")
    top()
    return issued, after


def exercise():
    choose("Ottawa", "Ottawa, ON")
    download("Get weather")
    print("LIVE PASS · first region")
    tap("Change area")
    choose("Montreal", "Montréal, QC")
    download("Get weather")
    find("Montréal, QC")
    print("LIVE PASS · changed region")
    issued, refreshed = verify_first_refresh()
    temperature, _ = find("°C", scroll=True)
    observed = observation()
    tap("Save this area", scroll=True)
    find("Saved on this device · Montréal, QC · English", up=True)
    find("This forecast is available offline", scroll=True)
    report = saved_report()
    assert instant(report["downloadedAt"]).replace(microsecond=0) == refreshed
    assert instant(report["forecast"]["issuedAt"]).replace(microsecond=0) == issued
    request = Request("https://api.weather.gc.ca/collections/citypageweather-realtime/items/qc-147?f=json",
                      headers={"User-Agent": "Weather-acceptance/1.0"})
    with urlopen(request, timeout=25) as response:
        compare(report, json.load(response), temperature, observed)
    print("LIVE PASS · refresh, save, reading, local observation time and age, ECCC conditions, issue time and all periods")

    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    launch()
    find("Montréal, QC")
    assert find("°C", scroll=True)[0] == temperature
    check_observation(instant(report["forecast"]["conditions"]["observedAt"]), *observation())
    find("Cached forecast", scroll=True)
    restored = local_details(cached=True)
    assert restored == (issued, refreshed) and saved_report() == report
    find("This forecast is available offline", up=True)
    top()
    adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
    time.sleep(5)
    download("Refresh")
    assert instant(saved_report()["downloadedAt"]) > instant(report["downloadedAt"])
    print("LIVE PASS · saved report and observation age after offline cold start, new download after reconnect")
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
