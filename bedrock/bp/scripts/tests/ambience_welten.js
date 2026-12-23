// Probe: Ein Spieler reist durch alle eigenen Welten und hört dort, was hingehört. (Eigene Datei, weil jede Reise ihre Zeit braucht.)
import { GameMode } from "@minecraft/server";
import { surroundings } from "../ambience/biomes.js";
import { playing } from "../ambience/music.js";
import { titleOf } from "../ambience/settings.js";
import { paint } from "../ambience/vault.js";
import { KEYS } from "../data/keys.js";
import { ask, on } from "../core/bus.js";
import { BIOMES, PROFILES } from "../data/ambience.js";
import { WORLDS } from "../data/music.js";
import { probe } from "./lib/probe.js";

const found = [];
on("biome_found", ({ player, id }) => found.push(`${player.id} ${id}`));
on("achievement", ({ player, id }) => found.push(`${player.id} ${id}`));

probe("Klänge der eigenen Welten", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  me.setGameMode(GameMode.Creative);
  for (const [to, { day }] of Object.entries(WORLDS).filter(([id]) => id.startsWith("kingdomsatwar:"))) {
    await ask("travel", { player: me, to }, undefined);
    let land;
    for (let i = 0; i < 40; i++) {
      land = me.dimension.id === to ? ask("land", { dimension: to, ...me.location }, undefined) : undefined;
      if (land && surroundings(me).biome === `kingdomsatwar:${land}` && surroundings(me).beds.size && playing(me) === day) break;
      await wait(10);
    }
    equal(ask("biome", { player: me }), `kingdomsatwar:${land}`, `${to}: Biom wie in Java`);
    const counted = what => found.some(entry => entry.startsWith(me.id) && entry.includes(what));
    for (let i = 0; i < 20 && !(counted(`:${land}`) && counted(`land_${land}`)); i++) await wait(10);
    ok(counted(`:${land}`) && counted(`land_${land}`), `${land}: weder entdeckt noch als Fortschritt gezählt (${found.filter(entry => entry.startsWith(me.id)).map(entry => entry.split(" ")[1])})`);
    if (to === "kingdomsatwar:the_abyss") {
      const all = [0, 1, 2, 3].map(i => {
        me.setRotation({ x: i > 2 ? -80 : 10, y: i * 120 });
        return paint(me);
      });
      ok(all.every(n => n > 1 && n < 12), `Risse am Himmel des Abgrunds je Blickrichtung: ${all}`);
    }
    const s = surroundings(me), beds = [...s.beds.keys()], known = PROFILES[BIOMES[s.biome]]?.beds.map(([name]) => name) ?? [];
    equal([me.dimension.id, s.biome, playing(me)], [to, `kingdomsatwar:${land}`, day], `${to}: Es klingt nach der Gegend, in der er steht, und ihr Stück beginnt`);
    ok(KEYS.has(titleOf(me)), `${to}: „Jetzt läuft“ kennt den Titel nicht (${titleOf(me)})`);
    ok(beds.length && beds.every(bed => known.includes(bed)), `${to}: Teppiche „${beds}“, vorgesehen „${known}“ (draußen ${s.outdoor}, begraben ${s.buried}, unter Wasser ${s.under})`);
  }
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
  for (let i = 0; i < 20 && surroundings(me).dimension !== dimension.id; i++) await wait(10);
  equal([surroundings(me).dimension, playing(me)], [dimension.id, ""], "zurück in der Oberwelt ist beides vorbei");
}, { seconds: 240 });
