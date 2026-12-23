// Wie viele Wesen stehen nach einer Weile um einen Spieler herum – bei Tag und in der Nacht, auf wirklichem Land? (Jedes davon rechnet sein Gerät in jedem Bild.)
//   TESTS=bestand … 560
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { skipStart } from "../../story/start.js";

const PLACES = [[300, 300], [2400, -900], [-1800, 2100]];
probe("bestand", async ({ ok, player, dimension, wait }) => {
  for (const rule of ["domobspawning true", "dodaylightcycle false", "doweathercycle false"]) dimension.runCommand(`gamerule ${rule}`);
  dimension.runCommand("difficulty normal");
  world.setTimeOfDay(3000);
  const people = [];
  for (const [i, [x, z]] of PLACES.entries()) {
    dimension.runCommand(`tickingarea add circle ${x} 64 ${z} 4 bestand${i} true`);
    let top;
    for (let n = 0; n < 300 && !top; n++) {
      await wait(5);
      try {
        top = dimension.getTopmostBlock({ x, z });
      } catch {
        // noch nicht
      }
    }
    const { me } = await player({ name: `Ort${i}`, at: { x: x + 0.5, y: (top?.y ?? 100) + 1, z: z + 0.5 } });
    try {
      skipStart?.(me);
    } catch {
      // schon begonnen
    }
    me.runCommand("gamemode survival @s");
    me.addEffect("resistance", 24000, { amplifier: 5, showParticles: false });
    me.addEffect("invisibility", 24000, { showParticles: false });
    people.push(me);
  }
  const look = label => {
    for (const me of people) {
      if (!me.isValid) continue;
      const counts = new Map();
      let all = 0, near = 0;
      for (const e of me.dimension.getEntities({ location: me.location, maxDistance: 128 })) {
        if (e.typeId === "minecraft:player") continue;
        all++;
        if (Math.hypot(e.location.x - me.location.x, e.location.z - me.location.z) < 48) near++;
        const id = e.typeId.replace("minecraft:", "").replace("kingdomsatwar:", "*");
        counts.set(id, (counts.get(id) ?? 0) + 1);
      }
      console.warn(`[KAW] BESTAND ${label} ${me.name} (${me.dimension.getBiome(me.location)?.id.replace("minecraft:", "")}): ${all} Wesen, ${near} näher als 48: ${[...counts].sort((a, b) => b[1] - a[1]).slice(0, 24).map(([id, n]) => `${n} ${id}`).join(", ")}`);
    }
  };
  for (let i = 1; i <= 4; i++) {
    await wait(1000);
    look(`Tag ${i * 50}s`);
  }
  world.setTimeOfDay(15000);
  for (let i = 1; i <= 5; i++) {
    await wait(1000);
    look(`Nacht ${i * 50}s`);
  }
  ok(true, "gemessen");
}, { seconds: 540 });
