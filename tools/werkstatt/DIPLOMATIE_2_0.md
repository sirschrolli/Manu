# Diplomatie (Java 2.0 Vorschau 32 und 33)

Seine Wahl (Karte R5): **Geschenke und Geiseln – „Frieden sichern wie im Mittelalter“**, **Handelssperren – „Druck machen ohne Krieg“**, **Reiche zerfallen – „Alte Reiche gehen unter, neue entstehen“.**
Alles baut auf dem Wohlwollen auf (`war/Goodwill`, seit dem Hofball). Angefangen am 1.1.2027, 23:50.

## Vorschau 32: Geschenke, Mündel, Handelssperre
1. **Ein Geschenk überreichen** (beim Gesandten im Thronsaal eines Reichs): drei Gaben – ein Beutel Münzen (+8), der Herzenswunsch des Reichs (ein Gegenstand, jede Woche ein anderer, +18), eine Prunktruhe (+25, teuer).
   Zu sehen: Zwei Träger bringen die Truhe herein, der Deckel geht auf, es glänzt golden, der Gesandte verneigt sich. Höchstens alle zwei Tage.
2. **Gesandtschaft mit Gaben:** Wer einem Reich lieb ist (ab „freundlich“), zu dem kommt alle paar Tage eine kleine Gesandtschaft ins Dorf: ein Gesandter und zwei Träger mit einer Truhe an Stangen. Sie warten beim Banner, bis der
   Burgherr kommt (bis zum Abend). Er sucht sich eine von drei Gaben aus. Nicht angekündigt (seine Regel), man sieht sie kommen.
3. **Mündel:** Als Pfand für den Frieden schickt ein Reich einen jungen Verwandten des Herrschers (erwachsen, Neffe oder Nichte) für zehn Tage an deinen Hof. Solange er da ist, greift das Reich nicht an, und jeden Tag wächst das Wohlwollen.
   Er lebt im Dorf, schaut den Leuten zu und hat Wünsche („Zeig mir die Schmiede!“, „Ich hätte gern ein Buch“). Am Ende reist er heim: je zufriedener, desto mehr Wohlwollen und ein Geschenk.
   Dunkle Seite: Man kann für ihn Lösegeld verlangen – dann ist das Reich erbost, und alle anderen hören davon.
4. **Ein Pfand geben:** Im Krieg gibt es Frieden auch ohne Sühnegeld, wenn ein Bürger für zehn Tage an ihren Hof geht. Er kommt zurück und hat etwas gelernt. Wer den Frieden bricht, sieht ihn nicht so bald wieder.
5. **Handelssperre:** Gegen jedes Reich, das größer ist als man selbst stark. Druck 0 bis 100: jeden Tag +8, für jedes befreundete Reich, das mitmacht, +7. Die eigene Kasse verliert dabei ein Zehntel der Markteinnahmen, das Wohlwollen sinkt.
   Bei 100 gibt das Reich nach: Tribut, Gold oder ein Bündnis, der Spieler wählt. Nachts versuchen **Schmuggler**, mit einem Karren an deinem Dorf vorbeizukommen: Wer sie stellt, bekommt die Ware und 10 Druck.
   Ein erbostes Reich kann umgekehrt dich sperren.

## Vorschau 33: Reiche zerfallen
- Jedes Reich hat einen inneren Halt (0 bis 100): verlorene Schlachten, tote Herrscher, Sperren und Hunger nehmen ihn, Frieden gibt ihn zurück.
- Bei 0 zerfällt es: Im Burghof kämpfen zwei Anwärter; man kann einem helfen. Danach hat die Burg einen neuen Namen, neue Farben, ein neues Wappen und einen neuen Herrscher, und alle alten Verträge sind hinfällig.
- Schwierig: Ein Reich ist im Spiel ein fester Gegenstand (`war/Realm`, Kennung in Burg, Kriegern, Verträgen). Ein neues Reich braucht eine neue Kennung an derselben Stelle (`RealmMap`), und alles Gespeicherte muss umziehen.

## Regeln
Nichts wird angekündigt (nur „Alarm bei Angriff auf meine Siedlung“ und der Bossname im Kampf); Leute sprechen nur in Textzeilen; alles passt ins Mittelalter; bestehende Welten laufen weiter.
