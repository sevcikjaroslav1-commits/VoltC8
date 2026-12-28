#!/usr/bin/env python3
"""Prejde apku v emulátore a uloží snímky obrazoviek (kontrola vzhľadu aj obrázky pre Google Play)."""
import pathlib, re, subprocess, time
PKG = "sk.vespal.voltc8.debug"
OUT = pathlib.Path("snimky"); OUT.mkdir(exist_ok=True)


def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True).stdout


def shot(name):
    (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p"))
    print("snímka", name)


missing = []


def tap(text, last=False, wait=2.5):
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
        x = adb("exec-out", "cat", "/sdcard/u.xml").decode("utf-8", "replace")
        m = re.findall(r'text="' + re.escape(text) + r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)
        if m:
            a, b, c, d = map(int, m[-1 if last else 0])
            adb("shell", "input", "tap", str((a + c) // 2), str((b + d) // 2))
            time.sleep(wait)
            return True
        time.sleep(2)
    print("NENAŠLO SA:", text)
    missing.append(text)
    shot("chyba-" + re.sub(r"\W+", "-", text))
    return False


adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")  # okná „neodpovedá“ od systému
adb("shell", "wm", "size", "720x1520"); adb("shell", "wm", "density", "320")
adb("shell", "settings", "put", "global", "window_animation_scale", "0")
adb("shell", "cmd", "locale", "set-app-locales", PKG, "--locales", "sk-SK")
adb("emu", "geo", "fix", "18.600", "48.755")
adb("shell", "am", "start", "-W", "-n", f"{PKG}/sk.vespal.voltc8.MainActivity")
time.sleep(25)
shot("0-slovensko")
for perm in ("FINE", "COARSE"):
    adb("shell", "pm", "grant", PKG, f"android.permission.ACCESS_{perm}_LOCATION")
adb("shell", "am", "force-stop", PKG)
adb("shell", "am", "start", "-W", "-n", f"{PKG}/sk.vespal.voltc8.MainActivity")
for i in range(6):
    adb("emu", "geo", "fix", "18.626", "48.774"); time.sleep(3)
time.sleep(15)
shot("1-prievidza")
tap("Mesto alebo nabíjačka"); adb("shell", "input", "text", "lidl"); time.sleep(3); shot("2-hladanie")
adb("shell", "input", "keyevent", "BACK"); time.sleep(1)
adb("shell", "input", "tap", "300", "260"); time.sleep(12); shot("3-vybrana")
tap("Detail"); shot("4-detail"); adb("shell", "input", "keyevent", "BACK"); time.sleep(2)
tap("Zoznam"); shot("5-zoznam")
tap("Zadarmo"); shot("6-zadarmo")
tap("Porovnať"); shot("7-porovnat"); tap("Najrýchlejšie"); shot("7b-najrychlejsie")
tap("Info"); shot("8-info")
tap("Mapa", wait=8); shot("9-mapa-zadarmo")
log = adb("logcat", "-d", "-t", "6000")
(OUT / "log.txt").write_bytes(log)
if b"FATAL EXCEPTION" in log:
    print(log[log.index(b"FATAL EXCEPTION"):][:3000].decode("utf-8", "replace"))
    raise SystemExit("APKA SPADLA")
if missing:
    raise SystemExit("Nenašlo sa: " + ", ".join(missing))
