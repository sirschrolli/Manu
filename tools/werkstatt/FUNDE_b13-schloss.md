# Funde b13-schloss (Teil C: Zauberstäbe, Blutmondsplitter, Leeres verzaubertes Buch, Fassschloss)

(Neu angelegt am 28.12., 2:06; die erste Fassung ging mit dem Tausch der Umgebung um 1:20 verloren.)

## Was Bedrock mit eigenen Behälter-Blöcken macht (gemessen auf Mojangs Server, 1.26.70, Lauf schloss_2 um 1:52)
- `minecraft:block_entity` mit `container` und `dynamic_properties`: Beides ist im selben Tick nach `setPermutation` da und beschreibbar. Der Inhalt übersteht Zustandswechsel.
- Minecrafts Trichter (oben, daneben, darunter), Spender und Trichterlore sehen den Behälter nicht: Es geht nichts hinein und nichts heraus.
- `movable: immovable` und `destructible_by_explosion: false` halten: Kolben, TNT, Explosion der Stärke 10, der Wither.
- `setblock … destroy` und `block.setType(…)` lassen den Inhalt herausfallen; `setblock … air replace`, `fill` und ein gesetztes Bauwerk lassen ihn VERSCHWINDEN. Minecrafts eigenes Fass verhält sich in
  allen fünf Fällen genauso (Vergleich in tests/fassschloss.js, schloss_gewalt).
- Baut ihn jemand ab, fällt der Inhalt heraus, auch im Kreativmodus (dort ohne Fass und Schloss, wie in Java). Das Spiel teilt volle Stapel dabei in kleinere.
- Rahmen, Schild, Fackel und Laterne halten an dem eigenen Block wie an Minecrafts Fass, auch beim Wechsel hin und zurück.
- Ein Zustandswechsel (`kaw:open`) schließt das offene Fenster nicht (kein `blockContainerClosed`).
- Ein Beutefass eines Bauwerks ist für Scripts leer, bis es jemand öffnet. Wer so ein Fass durch einen anderen Block ersetzt, vernichtet die Beute. Lösung: mit `setblock … air destroy` aufbrechen,
  aufheben, wieder hinstellen (`unpack` in craft/barrel_lock.js).
- Ein Probenspieler schließt ein Behälterfenster nie von selbst, auch nicht, wenn er weit weggeht – nur, wenn er die Welt verlässt.

## Fallen für andere
- `actionbar()` schweigt, solange der Erzähler spricht (`hold` in story/narrator.js). Was der Spieler wissen MUSS, um weiterzumachen, braucht einen zweiten Weg: `(free(player) ? actionbar : tell)(…)`.
- Teilbau mit `--nur items` braucht auch `magic`: Sonst fehlen dem einfachen Aetherit-Stab Halten und Abklingzeit, und jede Probe mit Zaubern wird rot (im Vollbau ist alles richtig).
- `build.py --proben`: Lange Proben nennt man ohne „lang/“ (`--proben schloss_neustart`), sonst baut es stillschweigend ohne Probe.
- Wer in einer Probe das Item-Wesen eines Rucksacks entfernt, lässt die Welt seinen Inhalt vergessen (hero/pack_guard.js).
- In Proben heben andere Probenspieler auf, was am Boden liegt. Wer Herausgefallenes zählt, belauscht `entitySpawn` oder schickt die anderen weit weg.
- Die Insel der Kampfwelten (boss/core/island.js) schneidet Behälter mit Inhalt aus der Welt: Jeder NEUE Block mit eigenem Behälter muss dort in `HOLDS` stehen, sonst verdoppelt sich sein Inhalt.

## Mit Absicht anders als Java
- „Öffnen“ schließt nur auf; der nächste Klick auf das Fass öffnet es (einmal, binnen 15 Sekunden). Kein Script kann einen Behälter öffnen (`VirtualContainer` gibt es nur in Beta).
- Ein verschlossenes Fass ist ein eigener Block. Er gibt kein Signal an Komparatoren, ist kein Arbeitsplatz für Dorfbewohner, und ein Name aus dem Amboss geht beim Verschließen verloren.
- Reparatur schreibt man im eigenen Fenster ab (Leeres Buch benutzen, auch an der Werkbank), nicht im Feld der Werkbank: Die sieht nicht, was in einem verzauberten Buch steht.
