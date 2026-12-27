// Ein schwacher Realm: Das Land einer Kampfwelt kommt erst nach Sekunden – dann beginnt der Kampf eben später, auf der ganzen Bühne. Kommt es gar nicht, bleibt jeder, wo er ist,
// liest, dass er es gleich noch einmal versuchen soll, und nichts bleibt zurück. (boss/core/area.js, arena.js; ebenso für die Dungeons: dungeon_langsam.js)
import { system, world } from "@minecraft/server";
import { allBosses, arenaWorld, bossIn, endArena, fights, startArena, summonBoss, withArea } from "../boss/core/index.js";
import { emit } from "../core/bus.js";
import { watchTexts } from "../core/text.js";
import { flat } from "../core/vec.js";
import { beforeLoading, NotNow } from "../world/load.js";
import { probe } from "./lib/probe.js";
import { steel } from "./lib/boss.js";

const LATE = 100;
probe("kampfwelt_langsam", async ({ ok, equal, player, dimension, at, wait }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn("[KAW] PROBE kampfwelt_langsam übersprungen: Die Bühnen fehlen im Paket");
  const { me } = await player({ at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } }), body = steel(me), said = [];
  const start = number => startArena({ world: "arcane_sphere", stage: "fire", dimension, focus: at, lair: { probe: number }, players: [me], boss: (d, c) => summonBoss("kingdomsatwar:fire_mage", d, c, { home: c, awaken: true }) });
  const ours = id => id.startsWith("kaw_kampf_");
  try {
    beforeLoading(id => (ours(id) ? wait(LATE) : undefined));
    const from = system.currentTick, fight = await start(81), took = system.currentTick - from;
    body.heal();
    ok(fight && arenaWorld(me.dimension) && took >= 2 * LATE, `langsames Land: kein Kampf (${took} Ticks, ${me.dimension.id})`);
    if (fight) {
      await wait(20);
      const { center } = fight, solid = [[0, 0], [8, 0], [-8, 0], [0, 8], [0, -8]].filter(([x, z]) => [1, 0, -1, -2].some(y => me.dimension.getBlock({ x: center.x + x, y: center.y + y, z: center.z + z })?.isAir === false)).length;
      equal([solid, me.isOnGround, !!bossIn(fight)], [5, true, true], "die Bühne steht ganz, der Spieler darauf, der Boss ist da");
      await endArena(fight, false);
      await wait(10);
    }
    equal(me.dimension.id, dimension.id, "nach dem Kampf daheim");
    // Es kommt gar nicht
    watchTexts((who, kind, text) => who.id === me.id && said.push(JSON.stringify(text)));
    beforeLoading(id => {
      if (ours(id)) throw new NotNow("Probe");
    });
    const none = await start(82);
    equal([none, me.dimension.id, fights().filter(f => f.lair?.probe === 82).length], [undefined, dimension.id, 0], "kein Land: kein Kampf, niemand ist fort");
    ok(said.some(text => text.includes("kaw.reise.lost")), `er liest, dass es gerade nicht geht: ${said}`);
    let worked = false;
    const refused = await withArea(dimension, { x: 9000, y: 80, z: 9000 }, 16, () => void (worked = true)).then(() => false, error => error instanceof NotNow);
    ok(refused && !worked, "ohne Land wird auch nicht gebaut");
    // Ein Erzmagier siegt, und das Land seines Turms kommt erst beim zweiten Mal: Er sitzt trotzdem wieder da (boss/mages/tower.js)
    let calls = 0;
    beforeLoading(id => {
      if (ours(id) && ++calls === 1) throw new NotNow("Probe");
    });
    const seat = { x: at.x - 10.5, y: at.y, z: at.z + 0.5 }, sits = () => allBosses().filter(b => b.id === "kingdomsatwar:ice_mage" && flat(b.pos, seat) < 4);
    emit("arena_over", { lair: { mage: "ice", at: [seat.x, seat.y, seat.z], in: dimension.id, yaw: 0 }, won: false, players: [] });
    for (let i = 0; i < 100 && !sits().length; i++) await wait(5);
    await wait(20);
    equal([calls, sits().length, sits()[0]?.state], [2, 1, "sleep"], "der Erzmagier sitzt wieder in seinem Turm");
    for (const boss of sits()) boss.leave();
  } finally {
    beforeLoading(undefined);
    watchTexts(undefined);
  }
}, { seconds: 120 });
