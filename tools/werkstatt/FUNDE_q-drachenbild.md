# Funde q-drachenbild (Bilder, Wegkompass, Rucksack)

Neu angelegt am 28.12.2026 nach dem Austausch der Maschine. Nur was gemessen oder im Quelltext nachgelesen ist.

## Zahlen vom Script in die Hand
- `player.startItemCooldown("art_ohne_gegenstand", ticks)` und im Attachable `q.cooldown_time_remaining('art_ohne_gegenstand')` (Sekunden). Das örtliche Wiki hat es an Windows gemessen, unsere Angelschnur (`kaw_cast`)
  und jetzt die Kompassnadel (`kaw_nadel`) benutzen es. Nur der Spieler selbst bekommt den Wert, bei anderen ist er 0.
- Die Wartezeit läuft ab. Eine feste Zahl schickt man darum als breite Spanne (240 Ticks je Nummer) und frischt sie nach der halben Spanne auf.
- In der Ich-Sicht sind `query.camera_rotation`, `target_x_rotation` und `target_y_rotation` beim Spieler 0 (MCPE-219473). Blickrichtung deshalb immer vom Script.

## Bilder aus Java
- `bedrock/rp/textures/kaw/entity/*.png` liegen als letzter Schritt über allem. Wird das Bild in Java besser, verdeckt sie das Handbild weiter. Übrig ist nur noch `thorn_queen.png` (ihr Modell braucht 64 × 128).
- Malschritte, die nach einem Muster suchen, halten neue Zeichen leicht für das alte: `tabard()` nahm Javas Raute für ein Kreuz. Nach jeder Änderung an Java-Bildern `tools/kreuzsuche.py PAKET --tafel bild.png` und Vergleich gegen Java.

- Verbotene Zeichen entstehen in kleinen Bildern meist nebenbei: Eine Zeichentabelle mit 3 × 3 Punkten, die Zacken wie S und Z enthält, setzt sie irgendwann nebeneinander (Ärmelsaum des Nekromanten: doppelte Sig-Rune).
  Ein Strich mit zwei Ästen ist die Lebens- oder Todesrune (Stirn des Runen-Beschwörers). `tools/runensuche.py` kennt nur Tyr, Algiz und Odal in ihrer reinen Form und hat beides nicht gefunden, gefunden hat es das Auge.
  Tabellen also beim Schreiben prüfen: `_GLYPHS`, `_RUNES`, `WHEEL_RUNES`, `RUNE_GLYPHS` in `tools/`.

## Kreuz zum Schließen
- Mojangs `common.close_button` zeichnet ein dunkelgraues Kreuz (70 von 255), gedacht für hellgraue Fenster. Auf unserem Nachtblau, Holz und Blau sind das nur 1,2 bis 2,0 : 1. Für dunklen Grund die Variable
  `$close_button_default_texture` auf `textures/ui/close_button_default_light` setzen (Mojang überschreibt sie selbst so in `store_common.json`). Seit 1.0.13 im Baustein `kaw_gitter.schliessen`, also in allen gemalten Fenstern.
- `tools/fenster.py --pruefen` misst es je Fensterart mit und meldet alles unter 2,5 : 1.

## Werkzeuge
- `tools/kompass_schau.py PAKET BILD.png --pruefen`: Wegkompass in der Hand, alle 32 Nummern durch die echten Formeln.
- `tools/kreuzsuche.py PAKET|ORDNER --tafel BILD.png`: gut eine Minute Rechenzeit für das ganze Paket. Findet auch Nähte, Buchstaben und Pluszeichen, ansehen muss man selbst.
- `tests/kompass_fenster.js` liefert Formulardaten für `tools/fenster.py`.

## Rucksack
- Am Rücken, in der Hand und im Fach wie in Java (Vollbau vom 28.12., 1:40). Bleibt anders: Fallen gelassen ist er ein flaches Bild, denn Attachables zeichnet das Spiel nur an Händen und Rüstungsplätzen. Ein Umhang aus der Skin
  des Spielers kann durch ihn wehen.

## Mit Absicht anders (für den Abgleich, seit 1.0.13)
- Wegkompass im Fach und in der Leiste: ruhendes Bild. Bedrock dreht dort nur Minecrafts eigenen Kompass.
- Wegkompass bei anderen Spielern: ruhendes Bild.
- Wegkompass in eigener Sicht: etwas kleiner und höher als in Java, damit das ganze Zifferblatt zu sehen ist.
- Banner des Spielers: goldene Raute mit blauem Kreis statt der Krone. Eigene Bannermuster kennt Bedrock nicht. Auf Schilden, Grenzsteinen, Waffenröcken und Karten steht die Krone.
