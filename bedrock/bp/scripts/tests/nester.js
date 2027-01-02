// Die Nester mit ihren echten Bauwerken: Der Kern meldet sich, der Drache erwacht erst nah am Schlafplatz, kämpft frei (ohne Prüfschalter) in seinem Nest,
// fällt, und das Ei liegt auf dem Altar. Braucht bp/structures/kaw/lair (BAUWERKE=1).
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { steel } from "./lib/boss.js";
import { struck } from "../core/ray.js";
import { ask } from "../core/bus.js";
import { allBosses, clearItem, withArea } from "../boss/core/index.js";
import { allLairs } from "../boss/lairs.js";
import { reach } from "../story/state.js";
import { SITES } from "../world/generated/sites.js";

const ELEMENTS = ["fire", "ice", "lightning", "nature", "earth", "water"];

async function nest({ ok, equal, player, dimension, wait }, element, { x, z = 600, y = 90, seconds = 25 }) {
  if (!world.structureManager.get(`kaw:lair/${element}/nest_0`)) return console.warn(`[KAW] PROBE nest_${element} übersprungen: Das Nest fehlt im Paket (BAUWERKE=1 nimmt es mit)`);
  const spec = SITES[`${element}_dragon_lair`].variants[0], [x0, y0, z0, x1, y1, z1] = spec.box, origin = { x, y, z };
  const { me } = await player({ at: { x: 0.5, y: 120, z: 0.5 } });
  await withArea(dimension, origin, 60, async () => {
    // Grund, auf dem das Nest liegt
    for (let a = x0 - 4; a <= x1 + 4; a += 32) for (let b = z0 - 4; b <= z1 + 4; b += 32) dimension.runCommand(`fill ${x + a} ${y + y0 - 2} ${z + b} ${x + Math.min(x1 + 4, a + 31)} ${y + (element === "water" ? y0 - 1 : -1)} ${z + Math.min(z1 + 4, b + 31)} stone`);
    for (let i = 0; i < spec.tiles.length; i++) {
      const [a, b, c] = spec.tiles[i];
      world.structureManager.place(`kaw:${spec.name}_${i}`, dimension, { x: x + a, y: y + b, z: z + c });
      if (i % 4 === 3) await wait(1);
    }
    let lair;
    for (let i = 0; i < 40 && !lair; i++) {
      await wait(5);
      lair = allLairs().find(l => Math.abs(l.center.x - x) < 8 && Math.abs(l.center.z - z) < 8);
    }
    if (!ok(lair, `${element}: der Nestkern meldet sich nicht`)) return;
    equal(lair.e, element, "erkannter Drache");
    console.warn(`[KAW] ${element}: Mitte ${JSON.stringify(lair.center)} (Bauwerk ${x}/${y}/${z})`);
    // hinein: erst weit weg, dann an den Rand des Schlafplatzes
    const body = steel(me), edge = { fire: 12.5, ice: 9, lightning: 8.5, nature: 13, earth: 11, water: 19 }[element];
    const c = lair.center, floor = (dx, dz) => {
      const hit = struck(dimension, { x: c.x + dx + 0.5, y: c.y + 9, z: c.z + dz + 0.5 }, { x: 0, y: -1, z: 0 }, 40, { liquids: true });
      return { x: c.x + dx + 0.5, y: hit ? hit.block.y + 1 : c.y, z: c.z + dz + 0.5 };
    };
    me.teleport(floor(Math.round(edge + 8), 0));
    await wait(30);
    const boss = () => allBosses().find(b => b.lair?.nest === lair.id);
    ok(!boss(), `${element}: erwacht schon in ${edge + 8} Blöcken Abstand`);
    me.teleport(floor(Math.round(edge), 0));
    // Wer in der Geschichte noch nicht so weit ist, darf ihn nicht wecken; wer den Siegelkreis gefunden hat, schon
    if (ask("may_fight", { player: me, id: `kingdomsatwar:${element}_dragon_boss`, quiet: true }) === false) {
      await wait(30);
      ok(!boss(), `${element}: erwacht, bevor die Geschichte so weit ist`);
      reach(me, "found_circle");
    }
    for (let i = 0; i < 20 && !boss(); i++) await wait(5);
    const dragon = boss();
    if (!ok(dragon, `${element}: erwacht nicht (Spieler ${JSON.stringify(me.location)})`)) return;
    for (let i = 0; i < 60 && !dragon.fighting; i++) await wait(5);
    ok(dragon.fighting, `${element}: der Kampf beginnt nicht`);
    // ein freier Kampf: Er wählt selbst, läuft, fliegt; der Spieler hält still
    const used = new Map(), trail = [];
    let last, still = 0, stuck = 0, before = dragon.pos;
    for (let i = 0; i < seconds * 10; i++) {
      await wait(2);
      if (!dragon.valid) break;
      if (dragon.attack && dragon.attack !== last) used.set(dragon.attack.name, (used.get(dragon.attack.name) ?? 0) + 1);
      last = dragon.attack;
      if (i % 20 === 19) {
        body.heal();
        // (ein Flügelschlag wirft ihn auch einmal ganz aus dem Nest: Dort holt ihn keiner ab, und der Drache stünde am Rand seines Reviers)
        if (Math.hypot(me.location.x - c.x, me.location.z - c.z) > 32) me.teleport(floor(Math.round(edge), 0));
        trail.push([dragon.pos.x - c.x, dragon.pos.y - c.y, dragon.pos.z - c.z].map(Math.round).join("/") + (dragon.flying ? "L" : ""));
        // (zwischen zwei Angriffen steht er gern einen Augenblick: Fest steckt er erst, wenn er lange am selben Fleck bleibt)
        still = !dragon.attack && Math.hypot(dragon.pos.x - before.x, dragon.pos.z - before.z) < 0.5 && Math.hypot(me.location.x - dragon.pos.x, me.location.z - dragon.pos.z) > 14 ? still + 1 : 0;
        stuck = Math.max(stuck, still);
        before = dragon.pos;
      }
    }
    const hits = dragon.data.hits ?? 0;
    console.warn(`[KAW] ${element}: ${[...used].map(([n, k]) => `${n}×${k}`).join(" ")} | ${hits} Treffer | Weg ${trail.join(" ")}`);
    ok(used.size >= 3 && hits > 0, `${element}: kämpft nicht (${used.size} Angriffe, ${hits} Treffer)`);
    ok(stuck < 3, `${element}: steckt fest (${stuck * 2} Sekunden lang)`);
    ok(dragon.valid && Math.hypot(dragon.pos.x - c.x, dragon.pos.z - c.z) < 84 && dragon.pos.y > c.y - 14, `${element}: hat das Nest verlassen (${trail.at(-1)})`);
    if (!dragon.valid) return;
    // Phasen überspringen, letzter Treffer
    dragon.phase = 3;
    dragon.lastStand = true;
    // (gräbt er sich gerade ein oder springt er, trifft ihn der erste Hieb nicht)
    for (let i = 0; i < 60 && dragon.valid; i++) {
      if (i % 8 === 0) dragon.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
      await wait(5);
    }
    ok(!dragon.valid, `${element}: fällt nicht`);
    await wait(10);
    equal(allLairs().find(l => l.id === lair.id)?.phase, 2, "Nest gilt als besiegt");
    const egg = [];
    for (let dy = -12; dy <= 34; dy++) if (dimension.getBlock({ x: c.x, y: c.y + dy, z: c.z })?.typeId.endsWith("_dragon_egg")) egg.push(dy);
    ok(egg.length === 1, `${element}: ${egg.length} Eier auf dem Nest`);
    const goods = dimension.getEntities({ type: "minecraft:item", location: { x: c.x, y: c.y, z: c.z }, maxDistance: 80 }).map(e => ({ id: e.getComponent("minecraft:item").itemStack.typeId, y: e.location.y - c.y }));
    ok(goods.some(g => g.id === `kingdomsatwar:${element}_seal_shard`), `${element}: Siegelsplitter fehlt`);
    console.warn(`[KAW] ${element}: Ei auf ${egg.join(",")}, Beute ${goods.length} Stapel in Höhe ${[...new Set(goods.map(g => Math.round(g.y)))].join(",")}`);
    for (const e of dimension.getEntities({ location: { x: c.x, y: c.y, z: c.z }, maxDistance: 90 })) if (e.typeId !== "minecraft:player") clearItem(e);
    me.teleport({ x: 0.5, y: 120, z: 0.5 });
    await wait(4);
    for (let a = x0 - 4; a <= x1 + 4; a += 32) for (let b = z0 - 4; b <= z1 + 4; b += 32) for (let h = y0 - 2; h <= y1; h += 30) dimension.runCommand(`fill ${x + a} ${y + h} ${z + b} ${x + Math.min(x1 + 4, a + 31)} ${y + Math.min(y1, h + 29)} ${z + Math.min(z1 + 4, b + 31)} air`);
  });
}

// zu dritt, jedes Nest weit genug vom nächsten
for (const [name, elements, x] of [["nester_1", ELEMENTS.slice(0, 3), 1000], ["nester_2", ELEMENTS.slice(3), 2200]]) {
  probe(name, t => Promise.all(elements.map((element, i) => nest(t, element, { x: x + i * 400 }))), { seconds: 130 });
}
