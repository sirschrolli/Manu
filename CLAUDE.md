# Feste Regeln für dieses Projekt

Zuerst `tools/werkstatt/WEITER.md` lesen: Dort steht, woran gerade gearbeitet wird und was als Nächstes kommt.

- **Die fertige Mod kommt immer als Datei direkt in den Chat**, Java (`kingdomsatwar-VERSION.jar`) und Bedrock (`KingdomsAtWar-Bedrock-VERSION.mcaddon`), nie nur als Link.
  Vom Nutzer am 28.12.2026 so festgelegt: „Mache die Mod immer hier. Ich möchte das du das auch fest hinterlegst.“
  - Java: GitHub baut sie (`build.yml`, bei jedem Push ohne `[skip ci]`). Ist der Lauf grün, holt `tools/werkstatt/java_holen.sh LAUF` die JAR hierher; dann verschicken.
  - Bedrock: hier gebaut mit `tools/werkstatt/ausliefern.sh`; dann verschicken.
- Antworten auf Deutsch, kurz und am Handy gut lesbar.
- Bestehende Welten müssen jede neue Version überstehen.
