// Was bleibt von dreißig besuchten Dungeons im Speicher? (--proben speicher_dungeon … 640) Dreißigmal hinein und gleich wieder hinaus; eine Minute danach wird einmal aufgeräumt und
// gewogen. (Zehn genügen nicht: Die letzten zwölf Grundrisse merkt sich dungeon/plans.js immer.) Zum Vergleich mit einer anderen Fassung auf demselben Rechner (bds.sh, Ordner
// „reihe“). Läuft nur, wenn man die Probe nennt.
// braucht: @minecraft/debug-utilities 1.0.0-beta
import { DungeonBane } from "../../dungeon/generated/bane.js";
import { sendHome, travel } from "../../dungeon/passage.js";
import { create } from "../../dungeon/record.js";
import { DungeonTheme } from "../../dungeon/theme.js";
import { until } from "../lib/dungeon.js";
import { probe } from "../lib/probe.js";
import { state, tidy } from "../lib/speicher.js";

const show = ({ all, used, objects }) => `belegt ${all.toFixed(1)} benutzt ${used.toFixed(1)} Objekte ${objects.toFixed(0)}k`;
const MANY = 30;
probe("Speicher: dreißig Dungeons", async ({ ok, player, wait }) => {
  const { me } = await player({ name: "Vielreisende" }), home = { d: me.dimension.id, ...me.location, yaw: 0 }, themes = DungeonTheme.values();
  const start = state();
  let seen = 0;
  for (let i = 0; i < MANY; i++) {
    const dungeon = create({ theme: themes[i % themes.length], seed: 4300 + i, banes: [DungeonBane.CAT_EYES], stage: 0 });
    await travel(me, dungeon, home);
    if (dungeon.contains(me)) seen++;
    await wait(20);
    sendHome(me, dungeon);
    await until(() => me.dimension.id === home.d, 200);
  }
  const visited = state();
  await wait(1200);
  const rest = await tidy(wait);
  console.warn(`[KAW] SPEICHER DUNGEONS: ${seen} besucht; vorher ${show(start)}; gleich danach ${show(visited)}; eine Minute später aufgeräumt${rest.swept ? "" : " (nichts gemerkt)"} ${show(rest)}`);
  ok(seen === MANY, `nur ${seen} besucht`);
}, { seconds: 600 });
