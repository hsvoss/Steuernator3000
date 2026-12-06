#!/usr/bin/env python3
"""
Erzeugt amtliche Lohnsteuer-Referenzfälle über die externe Programmierschnittstelle des BMF.

Zweck
-----
Abgleich der generierten PAP-Klassen (tax-engine) mit dem BMF-Lohnsteuerrechner. Ergebnis sind
CSV-Dateien unter ``tax-engine/src/test/resources/bmf-reference/<jahr>.csv``, die der JUnit-Test
``BmfReferenceTest`` (Tag ``bmf-verified``) einliest.

Nutzungsbedingungen (bitte beachten)
------------------------------------
Die Schnittstelle wird vom BMF **ausschließlich für Programmtests** bereitgestellt; die Abwicklung
von Berechnungen über die Schnittstelle und die gewerbliche Nutzung sind ohne Einwilligung des BMF
untersagt (https://www.bmf-steuerrechner.de/interface/einganginterface.xhtml). Dieses Skript ruft
daher nur eine kleine, feste Fallliste ab, nacheinander und mit Pause (Standard 2 s) zwischen den
Abrufen. Nicht in CI oder in Schleifen verwenden.

Zugangscode
-----------
Der Code wird auf der o. g. Seite nach Bestätigung des Hinweises angezeigt (Stand 12/2026 ein Code
der Form ``LSt<Jahr>ext``, der auch für ältere Jahres-Schnittstellen gilt). Übergabe per ``--code``
oder Umgebungsvariable ``BMF_CODE``.

Aufruf
------
    python3 tools/bmf-reference/fetch.py --code <CODE>                    # alle Jahre der Fallliste
    python3 tools/bmf-reference/fetch.py --code <CODE> --years 2025 2026  # nur bestimmte Jahre
    python3 tools/bmf-reference/fetch.py --code <CODE> --dry-run          # nur URLs ausgeben

Nur Python-Standardbibliothek (3.8+). Danach: ``./gradlew :tax-engine:test --tests '*BmfReferenceTest'``
und die CSV-Änderungen per Pull Request einchecken (Diff prüfen: geänderte amtliche Werte sind ein Befund!).

CSV-Format (UTF-8, ``;``-getrennt, ``#`` = Kommentar)
------------------------------------------------------
    id;period;inputs;LSTLZZ;SOLZLZZ;BK;fetched
    2026-01;2026-01;LZZ=2&RE4=450000&STKL=1&KVZ=2.90&PVZ=1;65016;0;0;2026-12-04

* ``period``  Lohnzahlungszeitraum (YYYY-MM), bestimmt die PAP-Version in der tax-engine.
* ``inputs``  PAP-Eingaben mit Originalnamen, exakt so an das BMF übergeben; nicht angegebene
              Eingaben haben den PAP-Standardwert (0 bzw. af=1, f=1.0).
* ``LSTLZZ``/``SOLZLZZ``/``BK`` amtliche Ausgaben in Cent.
"""

from __future__ import annotations

import argparse
import datetime as _dt
import os
import sys
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

BASE = "https://www.bmf-steuerrechner.de/interface/{iface}.xhtml"

# Jahr -> (Schnittstellenname, Lohnzahlungszeitraum für die tax-engine)
# Das BMF bietet die Schnittstelle nur für die beiden aktuellen Jahre an (Stand 12/2026: 2025, 2026;
# 2023Version1 liefert „Das von Ihnen angegebene Jahr steht zur Berechnung nicht zur Verfügung“).
# Neues Jahr (z. B. 2027): Eintrag ergänzen, sobald der PAP 2027 in der tax-engine liegt; das
# PKV-/Faktor-Mapping in cases_for() gegen die INPUT-Kommentare des neuen PAP-XML prüfen.
INTERFACES = {
    "2025": ("2025Version1", "2025-06"),
    "2026": ("2026Version1", "2026-06"),
}

# Durchschnittlicher Zusatzbeitrag je Jahr (docs/domain/sozialversicherung-rechengroessen.md)
KVZ = {"2025": "2.50", "2026": "2.90"}


def cases_for(year: str) -> list[tuple[str, dict[str, str]]]:
    """Feste, kleine Fallliste je Jahr (StKl I/II/III/IV/V/VI, Monat/Jahr, PKV, Sachsen, Soli)."""
    kvz = KVZ[year]
    c: list[tuple[str, dict[str, str]]] = [
        ("I-M-4500-kinderlos", dict(LZZ="2", RE4="450000", STKL="1", KVZ=kvz, PVZ="1", R="1")),
        ("I-M-4500-ZKF1", dict(LZZ="2", RE4="450000", STKL="1", ZKF="1", KVZ=kvz, R="1")),
        ("III-M-4500-ZKF1", dict(LZZ="2", RE4="450000", STKL="3", ZKF="1", KVZ=kvz, R="1")),
        ("V-M-2000", dict(LZZ="2", RE4="200000", STKL="5", KVZ=kvz, PVZ="1")),
        ("VI-M-2000", dict(LZZ="2", RE4="200000", STKL="6", KVZ=kvz, PVZ="1")),
        ("I-J-54000", dict(LZZ="1", RE4="5400000", STKL="1", KVZ=kvz, PVZ="1", R="1")),
        ("I-M-4500-Sachsen", dict(LZZ="2", RE4="450000", STKL="1", KVZ=kvz, PVZ="1", PVS="1", R="1")),
        ("II-M-3000-ZKF1", dict(LZZ="2", RE4="300000", STKL="2", ZKF="1", KVZ=kvz, R="1")),
        ("I-M-9000-Soli", dict(LZZ="2", RE4="900000", STKL="1", KVZ=kvz, PVZ="1", R="1")),
    ]
    if int(year) >= 2026:
        c.append(("I-M-9000-PKV", dict(LZZ="2", RE4="900000", STKL="1", PKV="1", PKPV="60000",
                                       PKPVAGZ="30000", R="1")))
        c.append(("IV-M-4500-Faktor", dict(LZZ="2", RE4="450000", STKL="4", af="1", f="0.950", ZKF="2",
                                           PVA="1", KVZ="3.10", R="1")))
    else:
        # bis 2025: PKV 2 = mit AG-Zuschuss, der PAP rechnet den Zuschuss typisiert selbst
        c.append(("I-M-9000-PKV", dict(LZZ="2", RE4="900000", STKL="1", PKV="2", PKPV="60000", R="1")))
        c.append(("IV-M-4500-Faktor", dict(LZZ="2", RE4="450000", STKL="4", af="1", f="0.950", ZKF="2",
                                           KVZ=kvz, R="1")))
    return c


def fetch(iface: str, code: str, inputs: dict[str, str], timeout: float) -> tuple[dict[str, str], str]:
    query = urllib.parse.urlencode({"code": code, **inputs})
    url = BASE.format(iface=iface) + "?" + query
    req = urllib.request.Request(url, headers={"User-Agent": "steuernator3000-qa/1.0 (Programmtest)"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        body = resp.read()
    root = ET.fromstring(body)
    info = (root.findtext("information") or "").strip()
    for e in root.iter("eingabe"):
        if e.get("status", "ok") != "ok":
            raise RuntimeError(f"BMF lehnt Eingabe ab: {e.get('name')}={e.get('value')} ({e.get('status')})")
    outputs = {a.get("name"): a.get("value") for a in root.iter("ausgabe")}
    if "LSTLZZ" not in outputs:
        raise RuntimeError(f"Keine Ausgaben – Antwort: {info or body[:200]!r}")
    return outputs, info


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--code", default=os.environ.get("BMF_CODE"), help="Zugangscode (oder BMF_CODE)")
    ap.add_argument("--years", nargs="*", default=sorted(INTERFACES), help="Jahre, Standard: alle")
    ap.add_argument("--out", default=str(Path(__file__).resolve().parents[2]
                                         / "tax-engine/src/test/resources/bmf-reference"))
    ap.add_argument("--pause", type=float, default=2.0, help="Sekunden zwischen Abrufen (min. 1)")
    ap.add_argument("--timeout", type=float, default=30.0)
    ap.add_argument("--dry-run", action="store_true")
    a = ap.parse_args(argv)
    if not a.code and not a.dry_run:
        ap.error("Zugangscode fehlt (--code oder BMF_CODE)")
    pause = max(1.0, a.pause)
    today = _dt.date.today().isoformat()
    out_dir = Path(a.out)
    out_dir.mkdir(parents=True, exist_ok=True)

    for year in a.years:
        if year not in INTERFACES:
            print(f"Jahr {year}: keine Schnittstelle konfiguriert", file=sys.stderr)
            return 2
        iface, period = INTERFACES[year]
        rows = [
            f"# Amtliche BMF-Referenzfälle {year}, Schnittstelle {iface}, abgerufen {today}",
            "# erzeugt mit tools/bmf-reference/fetch.py – nicht von Hand ändern",
            "id;period;inputs;LSTLZZ;SOLZLZZ;BK;fetched",
        ]
        infos = set()
        for case_id, inputs in cases_for(year):
            query = "&".join(f"{k}={v}" for k, v in inputs.items())
            if a.dry_run:
                print(BASE.format(iface=iface) + "?code=<CODE>&" + query)
                continue
            out, info = fetch(iface, a.code, inputs, a.timeout)
            infos.add(info.split(".")[0])
            rows.append(f"{year}-{case_id};{period};{query};{out['LSTLZZ']};{out['SOLZLZZ']};{out['BK']};{today}")
            print(f"{year} {case_id}: LSTLZZ={out['LSTLZZ']} SOLZLZZ={out['SOLZLZZ']} BK={out['BK']}")
            time.sleep(pause)
        if a.dry_run:
            continue
        for i in sorted(infos):
            rows.insert(1, f"# BMF-Information: {i}")
        target = out_dir / f"{year}.csv"
        target.write_text("\n".join(rows) + "\n", encoding="utf-8")
        print(f"-> {target}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
