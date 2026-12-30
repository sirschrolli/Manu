# Version 2.0, Teil 6: Creeper (Kriecher), danach Teil 7: Spinnen

Angefangen am 30.12.2026, 22:54. **Nur Java.** Bedrock ruht, bis er es ausdrücklich sagt. Reihenfolge von ihm: erst die Creeper, „direkt danach“ die Spinnen.

## Sein Auftrag (wörtlich, 30.12., 22:54)
„Ich möchte das die Creeper verändert werden. Neue Animationen und mehr Designs die aktuellen Designs sind eine 1/10 zudem sollen unterschiedliche Creeper unterschiedliche Attacken haben und auch anders funktionieren. Creeper sollen zudem kein blockschaden mehr machen dafür aber stärker sein.
Direkt danach möchte ich das die Spinnen noch besser werden. Die Designs sind eine 7/10 und die Animationen eine 8/10 beides soll eine 10/10 sein. Spinnen sollen auch an Decken krabbeln können und eigene Attacken und Verhaltensweisen haben.“

## Seine Wahl (Karten, 30.12., 23:00)
**Creeper**
- Designs: **jede Art ganz anders** – eigener Körper je Gegend, mal Pflanze, mal Tier, mal Stein oder Pilz.
- Neue Arten zu Wald, Wüste, Schnee, Höhle, Dschungel: **alle vier Gruppen** – Sumpf (voller Faulgas) und Küste (Tang und Muscheln, schwimmt), Berge (aus Fels, rollt) und Tiefe (Kristall mit scharfen Splittern), Nether (Magma) und Ende (teleportiert sich zu dir),
  ein **seltener Riese** (doppelt so groß, eigene Lebensleiste, gute Beute).
- Attacken: **Sprengsamen werfen** (auf Abstand, die Samen gehen am Boden hoch), **sich tarnen** (als Busch, Kaktus, Schneehaufen oder Stein warten, bis du nah bist), **packen und festhalten** (Ranken oder Arme, während die Lunte brennt). **Nicht gewählt:** zerplatzen und nachwachsen.
- „Stärker“ heißt: **zäher, mit Nachwirkung** – viel mehr Leben, und Feuer, Gift, Frost oder Dornen bleiben am Boden; in guter Rüstung überlebt man einen Volltreffer knapp.
- Kein Blockschaden, bei keinem Creeper.

**Spinnen**
- Decke: **alles** – lauern und fallen lassen, am Faden abseilen (und wieder hinauf), von oben angreifen (Netze und Gift), dich über Wände und Decken jagen.
- Attacken und Verhalten: **alles** – einspinnen (freistrampeln, ein Freund schneidet dich los), Netze als Falle in Gängen, Falltür im Boden (Sand, Moos), Brut auf dem Rücken.
- Aussehen: **alles** – mehr verschiedene Körper (Springspinne, Schwarze Witwe, Weberknecht), gruseliger und echter (Haare, glänzende Augen, bewegliche Kiefer, tropfendes Gift), schönere Muster und Farben je Gegend, unterschiedliche Größen (handgroß bis Pferd).
- Für: alle in der freien Welt, auch die in Dungeons (Eisspinne, Spinnlinge, Brutmutter), auch die Bosse (Spinnenkönigin, Spinnenritter, Sternenweberin).
- Dazu schrieb er: „Die mooslibge sind zwar ganz gut aber es sollte etwas besseres angepassteres dafür geben was auch besser aussieht“ (die Mooslinge vertreten die Spinnen im Arachnophobie-Modus). Zweite Karte, 23:03: **Geckos und Echsen** statt der Mooslinge.

## Zugesagt
Erst eine **Kostprobe** (Bild der neuen Creeper), dann **Vorschau 11** (elf Arten und der Riese), dann **Vorschau 12** (die Spinnen samt Geckos).

## Heute (Stand Vorschau 10), damit man weiß, was sich ändert
- `entity/creature/monster/PlantCreeper` (id `creeper`, Look wald/wueste/schnee/hoehle/dschungel im NBT) erbt den Creeper von Minecraft: 20 Leben (mal 2 durch `Hardness`), Sprengkraft 3 mit Blockschaden; Schaden schwer mal 1,5 mal 1,5: aus einem Block Abstand 74 Rohschaden, in Diamantrüstung rund 62.
  Gestalt: die Quader von Minecraft mit einer Hülle aus Blättern (`CreeperGeometry`), Attacken ausgewürfelt aus FEINT, FUSE_LEAP, SPORES, VINE (`Family.KRIECHER`).
- `WildSpider` (wald/wueste/dschungel/schnee), `WildCaveSpider`, Eisspinne, Spinnling, Weberin, Brutmutter (Mini-Boss), Königin, Ritter, Sternenweberin und ihre Kleinen. Beine setzen sich einzeln (`client/renderer/monster/SpiderRig`), Attacken SPIT, LUNGE, BITE, SKITTER, LEECH.
