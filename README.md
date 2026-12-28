# VoltC8

Mapa nabíjačiek pre elektromobily na Slovensku. Android, Kotlin a Jetpack Compose, mapa MapLibre + OpenFreeMap.

- **Zoznam:** `app/src/main/assets/chargers.json`, skladá ho `scripts/stiahni_nabijacky.py` a obnovuje sa každý týždeň.
- **Ručné opravy:** `data/opravy.json`
  - `overene`: nabíjačky overené ako zadarmo, `{"id": "2026-12-28"}` (dátum overenia)
  - `platene`: id, ktoré už nie sú zadarmo
  - `skryt`: id, ktoré sa nemajú ukázať
  - `upravit`: `{"id": {"p": 0.39, "n": "Názov"}}`
  - `contact`: e-mail na hlásenia; kým je prázdny, tlačidlá na hlásenie sa neukazujú
- **APK:** záložka Releases, súbor `VoltC8-…-telefon.apk`.

## Údaje a licencie
Databáza nabíjačiek `chargers.json` je pod licenciou [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/).
Zdroje: © prispievatelia OpenStreetMap (ODbL), Open Charge Map (CC BY 4.0, údaje AgeVolt CC0), Overture Maps Foundation (CDLA-Permissive-2.0).

VESPAL s. r. o.
