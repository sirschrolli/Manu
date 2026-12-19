"""Baut die Prüfliste der 1.0 Beta als .xlsx-Tabelle zum Abhaken: „Übersicht“ (zählt mit), „Tipps“ und je Bereich ein Blatt.

Aufruf: python3 -I bauen.py <inhalt.py> <ziel.xlsx>   (das Ziel darf noch nicht existieren)
"""
import importlib.util
import sys
from pathlib import Path

from openpyxl import Workbook
from openpyxl.styles import Alignment, Font, PatternFill
from openpyxl.worksheet.datavalidation import DataValidation
from openpyxl.worksheet.table import Table, TableStyleInfo

quelle, ziel = Path(sys.argv[1]), Path(sys.argv[2])
if ziel.exists():
    sys.exit(f"{ziel} gibt es schon")
spec = importlib.util.spec_from_file_location("inhalt", quelle)
inhalt = importlib.util.module_from_spec(spec)
spec.loader.exec_module(inhalt)

KOPF_FUELLUNG = PatternFill("solid", fgColor="F3F3F3")
OBEN = Alignment(vertical="top")
UMBRUCH = Alignment(vertical="top", wrap_text=True)
FETT = Font(bold=True)

ERGEBNISSE = ["Klappt", "Teilweise", "Fehler", "Nicht gefunden"]

# Breiten in Zeichen zu 8 Pixeln
SPALTEN = [("Nr", 44), ("Geprüft", 76), ("Was", 210), ("Worauf achten", 340), ("So kommst du hin", 290),
           ("Ergebnis", 136), ("Notiz", 260), ("Seit", 64)]
UMBRECHEN = {"Was", "Worauf achten", "So kommst du hin", "Notiz"}

wb = Workbook()
uebersicht = wb.active
uebersicht.title = "Übersicht"
tipps_blatt = wb.create_sheet("Tipps")

nr = 0
blaetter = []
for name, zeilen in inhalt.BEREICHE:
    if len(name) > 31 or any(c in name for c in "[]:*?/\\'"):
        sys.exit(f"Ungültiger Blattname: {name}")
    ws = wb.create_sheet(name)
    for spalte, (kopf, breite) in enumerate(SPALTEN, start=1):
        zelle = ws.cell(row=1, column=spalte, value=kopf)
        zelle.fill = KOPF_FUELLUNG
        zelle.alignment = OBEN
        ws.column_dimensions[zelle.column_letter].width = breite / 8
    for i, (was, achten, wie, seit) in enumerate(zeilen, start=2):
        nr += 1
        werte = [nr, False, was, achten, wie, None, None, seit or None]
        for spalte, wert in enumerate(werte, start=1):
            zelle = ws.cell(row=i, column=spalte, value=wert)
            zelle.alignment = UMBRUCH if SPALTEN[spalte - 1][0] in UMBRECHEN else OBEN
            if spalte == 8 and wert is not None:
                zelle.number_format = "@"
    letzte = len(zeilen) + 1
    auswahl = DataValidation(type="list", formula1='"' + ",".join(ERGEBNISSE) + '"', allow_blank=True)
    auswahl.add(f"F2:F{letzte}")
    ws.add_data_validation(auswahl)
    tabelle = Table(displayName=f"Bereich{len(blaetter) + 1}", ref=f"A1:H{letzte}")
    tabelle.tableStyleInfo = TableStyleInfo(name="TableStyleLight1", showRowStripes=False)
    ws.add_table(tabelle)
    ws.freeze_panes = "A2"
    blaetter.append((name, len(zeilen)))

# ---- Übersicht: Titel, Fortschritt je Bereich, Tipps
u = uebersicht
u["A1"] = "Prüfliste 1.0 Beta"
u["A1"].font = Font(bold=True, size=16)
u["A2"] = "Kingdoms at War – Dragon Warfare: alles einmal ausprobieren, bevor die 1.0 kommt."
u["A3"] = ("Hake jede Zeile ab, wähle bei „Ergebnis“ Klappt, Teilweise, Fehler oder Nicht gefunden "
           "und schreib bei Problemen eine Notiz. Befehle und Kniffe stehen im Blatt „Tipps“.")

u["A5"] = "Fortschritt je Bereich"
u["A5"].font = FETT
kopf = ["Bereich", "Zeilen", "Geprüft", "Klappt", "Teilweise", "Fehler", "Nicht gefunden", "Fortschritt"]
for spalte, text in enumerate(kopf, start=1):
    zelle = u.cell(row=6, column=spalte, value=text)
    zelle.fill = KOPF_FUELLUNG
zeile = 7
for name, _ in blaetter:
    q = f"'{name}'"
    u.cell(row=zeile, column=1, value=name)
    u.cell(row=zeile, column=2, value=f"=COUNTA({q}!C:C)-1")
    u.cell(row=zeile, column=3, value=f"=COUNTIF({q}!B:B,TRUE)")
    for spalte, wort in ((4, "Klappt"), (5, "Teilweise"), (6, "Fehler"), (7, "Nicht gefunden")):
        u.cell(row=zeile, column=spalte, value=f'=COUNTIF({q}!F:F,"{wort}")')
    u.cell(row=zeile, column=8, value=f"=IF(B{zeile}=0,0,C{zeile}/B{zeile})").number_format = "0%"
    zeile += 1
erste, letzte = 7, zeile - 1
u.cell(row=zeile, column=1, value="Gesamt").font = FETT
for spalte in range(2, 8):
    buchstabe = u.cell(row=zeile, column=spalte).column_letter
    zelle = u.cell(row=zeile, column=spalte, value=f"=SUM({buchstabe}{erste}:{buchstabe}{letzte})")
    zelle.font = FETT
gesamt = u.cell(row=zeile, column=8, value=f"=IF(B{zeile}=0,0,C{zeile}/B{zeile})")
gesamt.number_format = "0%"
gesamt.font = FETT
fortschritt = Table(displayName="Fortschritt", ref=f"A6:H{zeile}", totalsRowCount=1)
fortschritt.tableStyleInfo = TableStyleInfo(name="TableStyleLight1", showRowStripes=False)
u.add_table(fortschritt)

t = tipps_blatt
t.cell(row=1, column=1, value="Wofür").fill = KOPF_FUELLUNG
t.cell(row=1, column=2, value="So geht’s").fill = KOPF_FUELLUNG
TIPPS = [
    ("Befehle freischalten", "Testwelt mit „Cheats erlauben“ oder im Kreativmodus erstellen – dann gehen alle /kaw-Befehle."),
    ("Zu einem Boss reisen", "/kaw boss <Name> tp – awaken weckt ihn, reset setzt ihn zurück; ohne tp zeigt es nur, wo er ist."),
    ("Zu einem Bauwerk reisen", "/kaw structure <Bauwerk> tp – die Tab-Taste zeigt alle Namen."),
    ("Koordinaten anklicken", "Die grünen Koordinaten im Chat lassen sich anklicken: man reist sofort hin."),
    ("Welt wechseln", "/kaw dim oberwelt · nether · end · schattenwelt · leere · abgrund · urmeer · feenreich"),
    ("Wesen herbeirufen", "/summon kingdomsatwar:<Wesen> – die Tab-Taste zeigt alle Namen."),
    ("Talentbaum testen", "/kaw hero level <Stufe> gibt Punkte; /kaw hero reset fängt neu an."),
    ("Ereignisse auslösen", "/kaw blutmond · finsternis · meteor · ausbruch · waldbrand · jahreszeit · fest · sternbilder · lagerfeuer"),
    ("Gegenstände in der Hand", "Mit F5 von hinten und von vorn ansehen: alles muss in jeder Sicht richtig in der Hand liegen."),
    ("Bauwerke begehen", "Kommst du überall hin? Treppen, Türen, Betten und Truhen erreichbar?"),
    ("Wenn etwas schiefgeht", "Kurz in „Notiz“ schreiben, was passiert ist. Nach einem Absturz logs/latest.log und den Ordner crash-reports aufheben."),
]
for i, (wofuer, wie) in enumerate(TIPPS, start=2):
    t.cell(row=i, column=1, value=wofuer).alignment = OBEN
    t.cell(row=i, column=2, value=wie).alignment = UMBRUCH
tipps = Table(displayName="Tipps", ref=f"A1:B{1 + len(TIPPS)}")
tipps.tableStyleInfo = TableStyleInfo(name="TableStyleLight1", showRowStripes=False)
t.add_table(tipps)
t.column_dimensions["A"].width = 190 / 8
t.column_dimensions["B"].width = 560 / 8
t.freeze_panes = "A2"

for buchstabe, breite in zip("ABCDEFGH", (200, 76, 76, 76, 84, 76, 112, 96)):
    u.column_dimensions[buchstabe].width = breite / 8

wb.save(ziel)
print(f"{nr} Zeilen in {len(blaetter)} Bereichen:", ", ".join(f"{n} ({z})" for n, z in blaetter))
