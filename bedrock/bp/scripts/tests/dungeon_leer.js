// Ist der Letzte aus einem Dungeon fort, entlässt er seine Baumeister, Fallenpläne und Schlafplätze (rund ein halbes MB je Dungeon). Kommt jemand wieder, entstehen sie neu aus dem
// Samen: Was stand, steht noch, und es wird weitergebaut.
import { onEmpty, retire } from "../dungeon/construction.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { sendHome, travel } from "../dungeon/passage.js";
import { entryOf } from "../dungeon/realm.js";
import { create, forget } from "../dungeon/record.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { follow, until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

probe("Dungeon: hinter dem Letzten aufgeräumt", async ({ ok, player, wait }) => {
  const { me } = await player({ name: "Letzte" }), home = { d: me.dimension.id, ...me.location, yaw: 0 }, closed = [];
  onEmpty(({ index }) => closed.push(index));
  const dungeon = create({ theme: DungeonTheme.FORGE, seed: 4201, banes: [DungeonBane.CAT_EYES], stage: 0 }), standing = () => dungeon.plan.rooms().filter(room => dungeon.built(room)).length;
  await travel(me, dungeon, home);
  ok(dungeon.contains(me), "nicht angekommen");
  for (let i = 0; i < 6; i++) await wait(10), retire(0);
  ok(!closed.includes(dungeon.index), "der Baumeister ging, während noch jemand darin war");
  sendHome(me, dungeon);
  await until(() => me.dimension.id === home.d, 200);
  const had = standing();
  ok(await until(() => (retire(0), closed.includes(dungeon.index)), 700), "eine halbe Minute nach dem Letzten arbeitet der Baumeister noch");
  // Wieder hinein: derselbe Dungeon, und um ihn herum wächst er weiter
  await wait(45);
  const area = follow(dungeon, me);
  try {
    await travel(me, dungeon, home);
    const { x, y, z } = entryOf(dungeon, 0), under = dungeon.dimension.getBlock({ x: Math.floor(x), y: Math.floor(y) - 1, z: Math.floor(z) });
    ok(dungeon.contains(me) && under && !under.isAir, `zurück: ${dungeon.contains(me)}, darunter ${under?.typeId}`);
    ok(standing() >= had, `es stehen nur noch ${standing()} von ${had} Räumen`);
    ok(await until(() => standing() > had || standing() === dungeon.plan.rooms().length, 700), `nach der Rückkehr entsteht nichts mehr (${had} Räume)`);
  } finally {
    area.stop();
  }
  sendHome(me, dungeon);
  await until(() => me.dimension.id === home.d, 200);
  forget(dungeon);
}, { seconds: 150 });
