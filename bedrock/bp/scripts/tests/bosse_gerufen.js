// Gerufene Bosse (Ei, Spielleiter-Menü, Befehl) bleiben, solange jemand da ist, auch wenn alle im Kreativmodus spielen – von jeder Sorte einer. Dazu: wer sie ruft,
// ohne dass Boden da ist; wann sie doch gehen; und dass die eines Bauwerks weiter schlafen. Alle nacheinander prüft lang/bosse_gerufen_alle.js.
import { probe } from "./lib/probe.js";
import { stage } from "./lib/boss.js";
import { callThem } from "./lib/gerufen.js";
import { allBosses, bossOf } from "../boss/core/index.js";
import { placeManuel } from "../boss/hueter/manuel.js";
import { read } from "../core/store.js";

const S = "kingdomsatwar:";
// ein Drache (verschwindet sonst nach zehn Sekunden), ein Mini-Boss und ein Hüter (schlafen sonst), ein Magier (zöge sonst alle in die Sphäre), einer mit Bühne, Manuel
probe("bosse_gerufen", t => callThem(t, ["fire_dragon_boss", "gorrak", "stone_keeper", "fire_mage", "miss_mystik", "dungeon_master"].map(name => S + name), { watch: 640 }), { seconds: 120 });

probe("bosse_gerufen_gehen", async ({ ok, equal, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 600, size: 24 }), { at } = place, { me } = await player({ at: { x: at.x - 10, y: at.y, z: at.z }, mode: "Creative" });
  const call = async (name, spot = at, setup) => {
    const e = dimension.spawnEntity(S + name, spot);
    setup?.(e);
    await wait(4);
    return bossOf(e);
  };
  // hoch über dem Boden gerufen: Er steht unten
  const high = await call("gorrak", { ...at, y: at.y + 14 });
  ok(high?.called && Math.abs(high.pos.y - at.y) < 1.2 && Math.abs(high.home.y - at.y) < 0.2, `hängt in der Luft (${high?.pos.y} statt ${at.y})`);
  equal(read(high.entity, "kaw:boss").called, true, "gespeichert, dass er gerufen ist");
  // fort ist erst, wer lange niemanden mehr sah: Der Mini-Boss schläft an seinem Platz, der Drache verschwindet
  const dragon = await call("fire_dragon_boss", { x: at.x + 14, y: at.y, z: at.z });
  for (let i = 0; i < 60 && !(dragon.fighting && high.fighting); i++) await wait(5);
  await wait(60);
  equal([high.lonely, dragon.lonely], [0, 0], "zählt, obwohl jemand da ist");
  me.teleport({ x: 0.5, y: 120, z: 0.5 });
  await wait(60);
  ok(high.lonely > 20 && dragon.lonely > 20 && high.valid && dragon.valid, `zählt nicht, seit niemand mehr da ist (${high.lonely}, ${dragon.lonely})`);
  high.lonely = dragon.lonely = 3599;
  for (let i = 0; i < 60 && (dragon.valid || high.state !== "sleep"); i++) await wait(5);
  ok(!dragon.valid && high.valid && high.state === "sleep" && !high.called, `nach langem Alleinsein: Drache ${dragon.valid ? dragon.state : "fort"}, Gorrak ${high.state}, gerufen ${high.called}`);
  high.leave();
  // was ein Bauwerk setzt, hält sich an seine Regeln – und Manuel vor einem Schlund wartet
  me.teleport({ x: at.x - 10, y: at.y, z: at.z }, { dimension });
  const own = await call("gorrak", at, e => e.setDynamicProperty("kaw:place", "probe"));
  await wait(40);
  ok(own?.state === "sleep" && !own.called && !own.barOn, `Bewohner eines Bauwerks: ${own?.state}, gerufen ${own?.called}`);
  own?.leave();
  const manuel = bossOf(placeManuel(dimension, at)) ?? (await wait(4), allBosses().find(boss => boss.id === `${S}dungeon_master`));
  await wait(40);
  ok(manuel?.state === "sleep" && !manuel.called, `Manuel vor dem Schlund: ${manuel?.state}, gerufen ${manuel?.called}`);
  manuel?.leave();
  place.clean();
}, { seconds: 90 });
