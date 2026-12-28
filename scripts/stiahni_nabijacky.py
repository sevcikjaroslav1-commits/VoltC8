#!/usr/bin/env python3
"""Spojí nabíjačky na Slovensku z otvorených zdrojov do app/src/main/assets/chargers.json.
  OpenStreetMap (ODbL), Open Charge Map (CC BY 4.0, AgeVolt CC0), Overture Maps (CDLA-Permissive-2.0).
Použitie: stiahni_nabijacky.py [--osm export.geojson] [--ocm priečinok-ocm-export] [--bez-overture]
Bez --osm si stiahne výpis Geofabrik (treba osmium-tool), bez --ocm si naklonuje export z GitHubu.
Ručné opravy a overené nabíjačky zadarmo sú v data/opravy.json."""
import argparse, collections, datetime, glob, json, math, pathlib, re, shutil, subprocess, tempfile, unicodedata

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/assets/chargers.json"
PBF = ["https://download.geofabrik.de/europe/slovakia-latest.osm.pbf",
       "https://download.openstreetmap.fr/extracts/europe/slovakia-latest.osm.pbf"]
PLATENE_SIETE = {"GreenWay", "ZSE Drive", "MOL Plugee", "Ionity", "OMV eMotion", "ejoin", "GTIS", "Lidl"}
NETS = [("zse", "ZSE Drive"), ("zapadoslov", "ZSE Drive"), ("greenway", "GreenWay"), ("agevolt", "AgeVolt"), ("ejoin", "ejoin"),
        ("omv", "OMV eMotion"), ("emotion", "OMV eMotion"), ("mol plugee", "MOL Plugee"), ("slovnaft", "MOL Plugee"), ("tesla", "Tesla"),
        ("ionity", "Ionity"), ("lidl", "Lidl"), ("vychodoslov", "VSE"), ("shell", "Shell Recharge"), ("evmapa", "evmapa"),
        ("gtis", "GTIS"), ("sminn", "Sminn"), ("eperun", "ePerun"), ("perun", "ePerun"), ("seak", "SEAK"), ("polyfazer", "Polyfazer"), ("billa", "Billa")]
CAR = {"type2": "Type 2", "type2_cable": "Type 2", "type2_combo": "CCS", "chademo": "CHAdeMO", "tesla_supercharger": "Tesla",
       "tesla_supercharger_ccs": "CCS", "tesla_destination": "Type 2", "type1": "Type 1", "type1_combo": "CCS 1", "schuko": "Zásuvka", "typee": "Zásuvka",
       "cee_red_16a": "CEE", "cee_red_32a": "CEE"}
OCMT = {1036: "Type 2", 25: "Type 2", 33: "CCS", 2: "CHAdeMO", 30: "Type 2", 27: "Tesla", 17: "CEE", 35: "CEE", 23: "Zásuvka", 28: "Zásuvka", 1: "Type 1", 32: "CCS 1"}
BIKE = re.compile(r"nabibajk|epowerpoint|powerbox|bike|bajk|bicyk|bosch|specialized|sharengo|kolob|cyklo|nasich")


def fold(s):
    return "".join(c for c in unicodedata.normalize("NFD", (s or "").lower()) if not unicodedata.combining(c))


def net(s):
    s = fold(s)
    if re.search(r"\bvse\b", s):
        return "VSE"
    return next((v for k, v in NETS if k in s), "")


def top(s):
    return max([float(x.replace(",", ".")) for x in re.findall(r"\d+(?:[.,]\d+)?", s or "")] or [0])


def price(s):
    """Cena za kWh, len keď je zápis jednoznačný."""
    s = (s or "").strip()
    if re.search(r"min|/h|hod|charge|or |20-16|flat", s, re.I):
        return 0
    m = re.fullmatch(r"€?\s*(\d+[.,]\d+)\s*(€|eur|euro)?\s*[/ -]*\s*(1\s*)?(kwh)?(\s*\(?incl.*|\s*including.*)?", s, re.I)
    v = float(m[1].replace(",", ".")) if m else 0
    return round(v, 2) if 0.1 <= v <= 1.5 else 0


def tel(s):
    s = re.sub(r"\(0\)", "", (s or "").split(";")[0])
    s = re.sub(r"[^\d+]", "", s)
    s = re.sub(r"^00", "+", s)
    s = re.sub(r"^\+4210", "+421", s)
    s = re.sub(r"^0", "+421", s)
    return s if re.fullmatch(r"\+\d{9,14}", s) else ""


def rec(i, la, lo, **k):
    r = dict(i=i, la=round(la, 6), lo=round(lo, 6), n="", o="", c="", a="", w=0, s=[], q=0, p=0, f=0, u=0, h="", t="", d="", z=i[0])
    r.update(k)
    return r


def osm_features(path):
    if path:
        for f in json.load(open(path, encoding="utf-8"))["features"]:
            p = f["properties"]
            typ, num = p["@id"].split("/")
            x, y = f["geometry"]["coordinates"][:2]
            yield f"{typ[0]}{num}", y, x, p, max((p.get("@timestamp") or "")[:10], p.get("check_date") or "")
        return
    with tempfile.TemporaryDirectory() as tmp:
        t = pathlib.Path(tmp)
        pbf = pathlib.Path.home() / "osm" / "sk.pbf"
        pbf.parent.mkdir(exist_ok=True)
        for url in PBF * 2 if not pbf.exists() else []:
            print("Sťahujem", url, flush=True)
            if subprocess.run(["curl", "-fsSL4", "--connect-timeout", "20", "--max-time", "420", "-A", "VoltC8-app/1.0 (VESPAL s. r. o.)",
                               "-o", str(t / "sk.pbf"), url]).returncode == 0:
                shutil.move(t / "sk.pbf", pbf)
                break
        if not pbf.exists():
            raise SystemExit("Výpis Slovenska sa nepodarilo stiahnuť.")
        subprocess.run(["osmium", "tags-filter", "-O", "-o", t / "a.pbf", pbf, "nwr/amenity=charging_station"], check=True)
        subprocess.run(["osmium", "export", "-O", "-u", "type_id", "-a", "timestamp", "-f", "geojsonseq", "-x", "print_record_separator=false",
                        "-o", t / "a.seq", t / "a.pbf"], check=True)
        for line in (t / "a.seq").read_text("utf-8").splitlines():
            f = json.loads(line)
            p = f["properties"]
            if p.get("amenity") != "charging_station":
                continue
            pts = list(points(f["geometry"]["coordinates"]))
            i, num = f["id"][0], int(f["id"][1:])
            if i == "a":
                i, num = ("w" if num % 2 == 0 else "r"), num // 2
            ts = str(p.get("@timestamp") or "")
            ts = datetime.datetime.fromtimestamp(int(ts), datetime.timezone.utc).strftime("%Y-%m-%d") if ts.isdigit() else ts[:10]
            yield (f"{i}{num}", (min(y for _, y in pts) + max(y for _, y in pts)) / 2, (min(x for x, _ in pts) + max(x for x, _ in pts)) / 2,
                   p, max(ts, p.get("check_date") or ""))


def points(c):
    if isinstance(c[0], (int, float)):
        yield c[0], c[1]
    else:
        for x in c:
            yield from points(x)


def osm(path):
    seen, stat = {}, collections.Counter()
    for i, la, lo, p, date in osm_features(path):
        socks = [k[7:] for k in p if k.startswith("socket:") and k.count(":") == 1 and p[k] != "no"]
        txt = " ".join(str(p.get(k, "")) for k in ("brand", "operator", "network", "name", "description"))
        o = net(txt)
        strong = any(s in CAR and CAR[s] != "Zásuvka" for s in socks)
        ebike = any(re.search("bosch|shimano|xlr|yamaha|bafang|brose|rosenberger|magnet", s) for s in socks)
        car = p.get("motorcar") or p.get("car")
        if car in ("yes", "designated", "customers") or strong:
            unsure = 0
        elif car == "no" or ebike or BIKE.search(fold(txt)) or p.get("bicycle") in ("yes", "designated") or p.get("moped") or p.get("scooter") \
                or any(k.startswith("service:bicycle") and v == "yes" for k, v in p.items()):
            stat["bicykle"] += 1
            continue
        else:
            unsure = 0 if o and o not in ("ejoin", "evmapa", "Polyfazer") else 1
        if p.get("access") in ("private", "permit", "no"):
            stat["súkromné"] += 1
            continue
        kw = max([top(v) for k, v in p.items() if k.startswith("socket:") and k.endswith(":output")] or [0])
        name = p.get("name") or (f"{o or p.get('operator') or ''} {p['branch']}".strip() if p.get("branch") else "")
        street = " ".join(x for x in (p.get("addr:street"), p.get("addr:housenumber")) if x)
        cap = p.get("capacity") or ""
        fee = 2 if p.get("fee") == "no" else 1 if p.get("fee") == "yes" or price(p.get("charge")) else 0
        seen[i] = rec(i, la, lo, n=name, o=o or p.get("operator") or p.get("brand") or "", c=p.get("addr:city") or "", a=street, w=kw if kw <= 500 else 0,
                      s=sorted({CAR[s] for s in socks if s in CAR}), q=int(cap) if cap.isdigit() and int(cap) < 100 else 0, p=price(p.get("charge")), f=fee,
                      u=unsure, h=p.get("opening_hours") or "", t=tel(p.get("phone") or p.get("contact:phone")), d=date, z="osm")
    print("OpenStreetMap:", len(seen), dict(stat))
    return list(seen.values())


def ocm(path):
    with tempfile.TemporaryDirectory() as tmp:
        if not path:
            path = tmp + "/ocm"
            subprocess.run(["git", "clone", "-q", "--depth", "1", "--filter=blob:none", "--sparse",
                            "https://github.com/openchargemap/ocm-export.git", path], check=True)
            subprocess.run(["git", "-C", path, "sparse-checkout", "set", "data/SK"], check=True)
        ops = {o["ID"]: o["Title"] for o in json.load(open(f"{path}/data/referencedata.json", encoding="utf-8"))["Operators"]}
        out = []
        for g in sorted(glob.glob(f"{path}/data/SK/*.json")):
            p = json.load(open(g, encoding="utf-8"))
            if p.get("StatusTypeID") in (100, 150, 200, 210) or p.get("UsageTypeID") == 2:
                continue
            a, con = p["AddressInfo"], p.get("Connections") or []
            title = (a.get("Title") or "").strip()
            op = ops.get(p.get("OperatorID")) or ""
            op = "" if op.startswith("(") else re.sub(r"\s*\((SK|CZ|Tesla.*)\)", "", op)
            cost = (p.get("UsageCost") or "").strip()
            free = re.fullmatch(r"0|0\.00|free|zadarmo|OCPI tariff: flat fee 0 EUR\.", cost, re.I)
            out.append(rec(f"c{p['ID']}", a["Latitude"], a["Longitude"], n=title, o=net(op + " " + title) or op, c=(a.get("Town") or "").strip(" ."),
                           a=re.sub(r"^\?$", "", (a.get("AddressLine1") or "").strip()), w=max([c.get("PowerKW") or 0 for c in con] or [0]),
                           s=sorted({OCMT[c["ConnectionTypeID"]] for c in con if c.get("ConnectionTypeID") in OCMT}),
                           q=p.get("NumberOfPoints") or sum(c.get("Quantity") or 1 for c in con), p=price(cost), f=2 if free else 1 if price(cost) else 0,
                           t=tel(a.get("ContactTelephone1")), d=(p.get("DateLastVerified") or "")[:10], z="ocm"))
        print("Open Charge Map:", len(out))
        return out


def overture():
    with tempfile.TemporaryDirectory() as tmp:
        f = pathlib.Path(tmp) / "p.seq"
        subprocess.run(["overturemaps", "download", "--bbox=16.8,47.7,22.6,49.65", "-f", "geojsonseq", "--type=place", "-o", str(f)], check=True)
        out, drop = [], 0
        for line in open(f, encoding="utf-8"):
            if not re.search(r"ev_charging|charging_station|nab[ií]jac", line, re.I):
                continue
            e = json.loads(line.strip("\x1e\n "))
            p = e["properties"]
            cats = json.dumps([p.get("categories"), p.get("taxonomy")])
            ad = ((p.get("addresses") or [{}])[0]) or {}
            name = ((p.get("names") or {}).get("primary") or "").strip()
            if "charging_station" not in cats or ad.get("country") != "SK" or p.get("operating_status") == "permanently_closed" \
                    or (p.get("confidence") or 0) < 0.5 or BIKE.search(fold(name)):
                drop += 1
                continue
            lo, la = e["geometry"]["coordinates"][:2]
            brand = (((p.get("brand") or {}).get("names") or {}).get("primary")) or ""
            date = max([(s.get("update_time") or "")[:10] for s in p.get("sources") or []] or [""])
            out.append(rec("v" + e["id"], la, lo, n=name, o=net(brand + " " + name) or brand, c=ad.get("locality") or "", a=ad.get("freeform") or "",
                           t=tel((p.get("phones") or [""])[0]), u=1, d=date, z="ovt"))
        print("Overture:", len(out), "vynechané:", drop)
        return out


def dist(a, b):
    return math.hypot((a["la"] - b["la"]) * 111320, (a["lo"] - b["lo"]) * 73470)


def same(a, b):
    x = dist(a, b)
    if x > 150:
        return False
    return x <= (150 if a["o"] == b["o"] else 25) if a["o"] and b["o"] else x <= 80


def merge(items):
    """Najbližší zhodný záznam do 150 m sa spojí do jedného miesta."""
    grid, out = collections.defaultdict(list), []
    for it in items:
        gx, gy = int(it["lo"] * 400), int(it["la"] * 400)
        near = [o for dx in (-1, 0, 1) for dy in (-1, 0, 1) for o in grid[gx + dx, gy + dy] if same(it, o)]
        if not near:
            it["_f"] = {it["f"]}
            grid[gx, gy].append(it)
            out.append(it)
            continue
        o = min(near, key=lambda o: dist(o, it))
        if it["f"] and (not o["f"] or it["d"] > o["d"]):
            o["f"] = it["f"]
        for k in ("n", "o", "c", "a", "h", "t"):
            o[k] = o[k] or it[k]
        if it["p"] and (not o["p"] or it["d"] > o["d"]):
            o["p"] = it["p"]
        o["w"], o["q"] = max(o["w"], it["w"]), max(o["q"], it["q"])
        o["s"] = sorted(set(o["s"]) | set(it["s"]))
        o["u"], o["d"] = min(o["u"], it["u"]), max(o["d"], it["d"])
        if it["z"] not in o["z"]:
            o["z"] += "," + it["z"]
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--osm"); ap.add_argument("--ocm"); ap.add_argument("--bez-overture", action="store_true")
    arg = ap.parse_args()
    fix = json.load(open(ROOT / "data/opravy.json", encoding="utf-8"))
    towns = json.load(open(ROOT / "data/mesta.json", encoding="utf-8"))
    src = sorted(osm(arg.osm), key=lambda r: r["u"]) + ocm(arg.ocm)
    if not arg.bez_overture:
        try:
            src += overture()
        except Exception as e:  # doplnkový zdroj, bez neho sa zoznam zostaví tiež
            print("Overture sa nepodarilo načítať:", e)
    items = [r for r in merge(sorted(src, key=lambda r: r["u"])) if r["i"] not in fix["skryt"]]
    for r in items:
        r.pop("_f", None)
        r.update(fix["upravit"].get(r["i"], {}))
        if r["p"]:
            r["f"] = 1
        if r["i"] in fix["platene"]:
            r["f"] = 1
        if r["i"] in fix["overene"]:
            r["f"], r["u"], r["d"], r["p"] = 3, 0, fix["overene"][r["i"]], 0
        # záznam „zadarmo“ starší ako z roku 2019 už nie je dôveryhodný
        # a siete, ktoré na Slovensku bežne účtujú, sa za bezplatné neoznačia, kým to niekto neoverí
        if r["f"] == 2 and (r["d"] < "2019" or r["o"] in PLATENE_SIETE):
            r["f"] = 0
        if not r["c"] or re.search(r"okres|district|region", r["c"], re.I):
            t = min(towns, key=lambda t: math.hypot(t[1] - r["la"], (t[2] - r["lo"]) * 0.66))
            r["c"] = t[0] if math.hypot(t[1] - r["la"], (t[2] - r["lo"]) * 0.66) < 0.05 else "pri meste " + t[0]
        r["w"] = round(r["w"], 1)
        r["n"] = re.sub(r"\s+", " ", r["n"]).strip()
    items.sort(key=lambda r: r["i"])
    old = json.load(open(OUT, encoding="utf-8"))["items"] if OUT.exists() else []
    if len(items) < max(600, len(old) * 0.8):
        raise SystemExit(f"Podozrivo málo nabíjačiek: {len(items)} (predtým {len(old)})")
    slim = [{k: v for k, v in r.items() if v or k in "i"} for r in items]
    data = {"contact": fix["contact"], "updated": datetime.date.today().isoformat(), "towns": towns, "items": slim}
    OUT.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    c = collections.Counter
    print("Spolu:", len(items), "neoverené:", sum(r["u"] for r in items), "platené/možno zadarmo/overené:", c(r["f"] for r in items),
          "s cenou:", sum(bool(r["p"]) for r in items), "zdroje:", c(r["z"] for r in items))
    print("Siete:", c(r["o"] or "-" for r in items).most_common(14))


main()
