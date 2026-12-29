// Mimiken lauern nur in Bauwerken, genau dort, wo eine volle Truhe stand (Java 1.1.4: MimicLairs, dort: Fix114GameTests): Aus der Truhe wird an derselben Stelle eine, die genauso dasteht und ihre
// Beute im Bauch hat – nie vor jemandes Augen, nie neben jemandem, nie zwei beieinander, nie aus einer offenen. In Dörfern, Burgen, Horten und Höhlen ist jede Truhe echt. Nach der Jagd kehrt sie an
// ihren Platz zurück, und die alten aus den Höhlen verschwinden (Java 1.1.6, dort: Fix116GameTests).
import { BlockPermutation, Difficulty, ItemStack, world } from "@minecraft/server";
import { homeOf, judge, rise, wake } from "../companions/beasts/mimic.js";
import { petOf, tame } from "../companions/pets.js";
import { chosen, lurk, rock, ODDS, search } from "../mobs/beasts/lairs.js";
import { SITES } from "../world/generated/sites.js";
import { raise } from "../world/build.js";
import { CELL, enter, entryAt, STANDING, strike } from "../world/places.js";
import { probe } from "./lib/probe.js";

const MIMIC = "kingdomsatwar:mimic", CHEST = "minecraft:chest", LOOT = "chests/site/crypt";
const itemsNear = (dimension, at, far = 6) => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: far });
const yawOf = mob => ((Math.round(mob.getRotation().y) % 360) + 360) % 360;
/** Stellt eine Truhe hin, wie sie in einem Bauwerk steht (`side`: wohin sie schaut). */
function put(dimension, at, side = "east") {
  dimension.setBlockPermutation(at, BlockPermutation.resolve(CHEST, { "minecraft:cardinal_direction": side }));
  return dimension.getBlock(at);
}
const boxOf = block => block?.getComponent("minecraft:inventory")?.container;
const filled = box => Array.from({ length: box?.size ?? 0 }, (_, i) => box.getItem(i)).filter(Boolean);

probe("mimik_truhe", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), spot = (x, z) => ({ x: at.x + x, y: at.y, z: at.z + z }), stand = { x: at.x - 11.5, y: at.y, z: at.z + 0.5 };
  // er steht im Westen und schaut fort: Die Truhen hinter ihm sieht er nicht
  const look = async yaw => {
    me.teleport(stand, { rotation: { x: 0, y: yaw } });
    await wait(4);
  };
  await look(90);
  const here = spot(2, 0);
  put(dimension, here);
  const mimic = lurk(dimension, here, LOOT, 6);
  ok(mimic?.isValid && mimic.typeId === MIMIC, `aus der Truhe wird keine Mimik (${mimic})`);
  if (!mimic?.isValid) return;
  await wait(5);
  equal([mimic.location.x - here.x, mimic.location.y - here.y, mimic.location.z - here.z, yawOf(mimic), mimic.getProperty("kingdomsatwar:awake"), dimension.getBlock(here).typeId, itemsNear(dimension, here).length],
    [0.5, 0, 0.5, 270, 0, "minecraft:air", 0], "sie steht nicht genau wie die Truhe da");
  // --- Wo keine entsteht: neben einer anderen, neben einem Spieler, vor seinen Augen, in einer geöffneten, einer verbauten, ohne Truhe
  put(dimension, spot(6, 0));
  put(dimension, spot(-6, 0));
  const open = put(dimension, spot(2, 9)), built = put(dimension, spot(6, 9));
  boxOf(open).setItem(3, new ItemStack("minecraft:stick"));
  built.above().setType("minecraft:stone");
  const got = [lurk(dimension, spot(6, 0), LOOT, 6), lurk(dimension, spot(-6, 0), LOOT, 1), lurk(dimension, spot(2, 9), LOOT, 1), lurk(dimension, spot(6, 9), LOOT, 1), lurk(dimension, spot(9, 9), LOOT, 1)];
  await look(-90);
  got.push(lurk(dimension, spot(6, 0), LOOT, 1));
  equal(got, [undefined, undefined, false, false, false, undefined], "neben einer anderen, neben einem Spieler, offen, verbaut, keine Truhe, vor seinen Augen");
  equal([spot(6, 0), spot(-6, 0), spot(2, 9), spot(6, 9)].map(p => dimension.getBlock(p).typeId), Array(4).fill(CHEST), "die anderen Truhen sind keine mehr");
  await look(90);
  // --- Erschlagen gibt sie die Beute der Truhe her, und nur die
  mimic.kill();
  await wait(25);
  const loot = itemsNear(dimension, here).map(e => e.getComponent("minecraft:item").itemStack);
  ok(loot.length > 0, "sie gibt die Beute der Truhe nicht her");
  for (const e of itemsNear(dimension, here)) e.remove();
  // --- Gezähmt liegt die Beute in ihr
  const second = lurk(dimension, spot(6, 0), LOOT, 1);
  ok(second?.isValid, "aus der zweiten Truhe wird keine");
  await wait(5);
  tame(petOf(second), me);
  await wait(8);
  ok(filled(boxOf(second)).length > 0, "gezähmt trägt sie die Beute der Truhe nicht in sich");
  second.remove();
  // --- Im friedlichen Spiel steht dort wieder die Truhe, mit ihrer Beute; eine aus dem Ei ist einfach fort
  const third = put(dimension, spot(10, -8), "south") && lurk(dimension, spot(10, -8), LOOT, 1), egg = dimension.spawnEntity(MIMIC, { x: at.x + 12.5, y: at.y, z: at.z + 4.5 }), hard = world.getDifficulty();
  ok(third?.isValid, "aus der dritten Truhe wird keine");
  await wait(5);
  world.setDifficulty(Difficulty.Peaceful);
  await wait(20);
  world.setDifficulty(hard);
  const back = dimension.getBlock(spot(10, -8));
  equal([back.typeId, back.permutation.getState("minecraft:cardinal_direction"), filled(boxOf(back)).length > 0, third.isValid, egg.isValid], [CHEST, "south", true, false, false], "im friedlichen Spiel");
  // --- Einen Spalt weit hebt sie den Deckel, mehr nicht
  const curse = rise(dimension, { x: at.x + 8, y: at.y, z: at.z + 8 }, { loot: LOOT });
  await wait(3);
  equal(curse.getProperty("kingdomsatwar:awake"), 1, "die verfluchte Truhe schläft");
  curse.remove();
}, { seconds: 60 });

probe("mimik_orte", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  // --- Wo Truhen genannt sind, die eine sein könnten: nicht in Dörfern, Burgen, Türmen der Reiche, Horten der Drachen und Bosse, nicht in Grotten, Höhlen und Gruben
  const HONEST = new RegExp(["^(village_|(umbrer|sea)_village|fae_market|realm_|.*_dragon_lair|sea_dragon|seal_circle|trial_arena|world_eater_hoard|void_throne|kraken_maw|error_zone|mirror$|castle_ruin",
    "moonstone_quarry|(crystal|frost|brood|witch)_grotto|smuggler_cove|troll_den|cyclops_isle|crystal_mine|gold_mine|giant_bones|volcano)"].join("|"));
  const count = kind => SITES[kind].variants.reduce((n, spec) => n + (spec.parts ?? [spec]).reduce((m, part) => m + (part.chests?.length ?? 0), 0), 0);
  const kinds = Object.keys(SITES), with_ = kinds.filter(count);
  equal(with_.filter(kind => HONEST.test(kind)), [], "Truhen in Dörfern, Burgen oder Horten");
  ok(with_.length > 70 && ["crypt", "labyrinth", "dwarf_hall", "pirate_ship", "apiary"].every(kind => with_.includes(kind)), `nur ${with_.length} Arten von Bauwerken mit Truhen`);
  // --- Jede vierte trifft es
  let hits = 0;
  for (let i = 0; i < 8000; i++) hits += chosen({ x: i * 7 - 9000, y: 40 + i % 60, z: i * 13 % 4001 });
  ok(Math.abs(hits / 8000 - 1 / ODDS) < 0.02, `es trifft ${hits} von 8000`);
  // --- Ein Bauwerk, wie das Verzeichnis es kennt: Aus den Truhen, die es trifft, werden Mimiken, die anderen bleiben; war schon jemand da, bleiben alle
  const cx = Math.floor(at.x / CELL), cz = Math.floor(at.z / CELL), before = entryAt("overworld", cx, cz)?.entry;
  me.teleport({ x: at.x - 14.5, y: at.y, z: at.z - 14.5 }, { rotation: { x: 0, y: 135 } });
  const wild = () => dimension.getEntities({ type: MIMIC, location: at, maxDistance: 60 });
  for (const mob of wild()) mob.remove();
  const site = (kind, more = {}) => {
    // (so weit verschoben, dass es mindestens eine trifft – und dass sie auf der Platte steht)
    for (let v = 0; v < SITES[kind].variants.length; v++) for (let dx = 0; dx < 12; dx++) for (let dz = 0; dz < 12; dz++) {
      const raw = { k: kind, v, p: [at.x + dx, at.y, at.z + dz], s: STANDING, ...more }, place = enter("overworld", cx, cz, raw), all = place.chests();
      const shift = all.length && at.y - Math.min(...all.map(c => c.y));
      raw.p[1] += shift || 0;
      const chests = place.chests();
      if (chests.some(chosen) && chests.every(c => Math.abs(c.x - at.x) < 14 && Math.abs(c.z - at.z) < 14 && Math.hypot(c.x - me.location.x, c.z - me.location.z) > 9)) return { place, chests };
    }
    return undefined;
  };
  try {
    for (const [name, more, hit] of [["frisch", {}, true], ["schon besucht", { w: ["Jemand"] }, false]]) {
      const found = site("crypt", more) ?? site("apiary", more);
      if (!ok(found, `${name}: kein Platz für das Bauwerk`)) continue;
      const { place, chests } = found;
      for (const c of chests) {
        dimension.getBlock({ ...c, y: c.y - 1 }).setType("minecraft:stone");
        put(dimension, c);
      }
      await wait(3);
      search(me);
      await wait(3);
      const want = chests.filter(c => hit && chosen(c)).length, there = chests.filter(c => dimension.getBlock(c).isAir).length;
      ok(hit ? wild().length >= 1 && wild().length === there && there <= want : !wild().length && !there, `${name}: ${wild().length} Mimiken statt ${want}, ${there} Truhen fort von ${chests.length}`);
      ok(hit ? there === want ? place.entry.m === 0 : place.entry.m.length === want - there : place.entry.m === 0, `${name}: gemerkt ${JSON.stringify(place.entry.m)}`);
      for (const mob of wild()) mob.remove();
      for (const c of chests) dimension.getBlock(c).setType("minecraft:air");
      strike("overworld", cx, cz);
    }
    // --- Wer schneller ist und so eine Truhe öffnet, hat sie
    const quick = site("crypt") ?? site("apiary");
    if (quick) {
      const c = quick.chests.find(chosen), block = put(dimension, c);
      quick.place.entry.m = [[c.x, c.y, c.z, c.loot]];
      boxOf(block).setItem(0, new ItemStack("minecraft:stick"));
      search(me);
      equal([quick.place.entry.m, wild().length, dimension.getBlock(c).typeId], [0, 0, CHEST], "eine geöffnete Truhe");
      dimension.getBlock(c).setType("minecraft:air");
    }
  } finally {
    strike("overworld", cx, cz);
    if (before) enter("overworld", cx, cz, before);
  }
}, { seconds: 60 });

// Nach der Jagd geht sie zu Fuß an ihren Platz zurück und ist erst dort wieder eine Truhe; eingesperrt steht sie dort, sobald niemand hinsieht; ist er verbaut, setzt sie sich daneben
probe("mimik_heim", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), spot = (x, z, y = 0) => ({ x: at.x + x, y: at.y + y, z: at.z + z }), mid = p => ({ x: p.x + 0.5, y: p.y, z: p.z + 0.5 });
  const until = async (done, ticks) => {
    for (let i = 0; i < ticks && !done(); i += 2) await wait(2);
  };
  // er steht im Westen und schaut fort
  me.teleport({ x: at.x - 15.5, y: at.y, z: at.z + 0.5 }, { rotation: { x: 0, y: 90 } });
  await wait(4);
  const place = spot(-4, 0);
  put(dimension, place);
  const mimic = lurk(dimension, place, LOOT, 1);
  if (!ok(mimic?.isValid, "aus der Truhe wird keine")) return;
  await wait(5);
  equal(homeOf(mimic), [place.x, place.y, place.z, -90], "ihr Platz");
  const state = petOf(mimic), away = async to => {
    wake(state, false);
    mimic.teleport(mid(to), { rotation: { x: 0, y: 53 } });
    await wait(5);
  };
  const sits = () => mimic.getProperty("kingdomsatwar:awake") === 0, where = () => [Math.floor(mimic.location.x), Math.floor(mimic.location.y + 0.01), Math.floor(mimic.location.z), yawOf(mimic)];
  await away(spot(7, 4));
  await wait(120);
  ok(!sits(), "sie setzt sich hin, bevor sie zurück ist");
  // zu Fuß: Einmal muss sie auf halbem Weg zu sehen sein
  let half = Infinity;
  await until(() => {
    half = Math.min(half, Math.abs(Math.hypot(mimic.location.x - place.x - 0.5, mimic.location.z - place.z - 0.5) - 6));
    return sits();
  }, 500);
  equal(where(), [place.x, place.y, place.z, 270], "nach der Jagd");
  ok(half < 1.5, `sie geht nicht zu Fuß zurück (${half.toFixed(1)} Blöcke daneben)`);
  // eingesperrt
  const cage = [];
  for (let x = 9; x <= 11; x++) for (let z = -1; z <= 1; z++) for (let y = 0; y <= 2; y++) if (x !== 10 || z !== 0 || y === 2) cage.push(spot(x, z, y));
  for (const p of cage) dimension.getBlock(p).setType("minecraft:stone");
  await away(spot(10, 0));
  await wait(300);
  ok(!sits(), "eingesperrt setzt sie sich hin, wo sie ist");
  await until(sits, 200);
  equal(where(), [place.x, place.y, place.z, 270], "eingesperrt");
  for (const p of cage) dimension.getBlock(p).setType("minecraft:air");
  // verbaut
  await away(spot(3, 0));
  dimension.getBlock(place).setType("minecraft:stone");
  await until(sits, 500);
  const [x, y, z] = where();
  ok(sits() && (x !== place.x || z !== place.z) && Math.abs(x - place.x) + Math.abs(y - place.y) + Math.abs(z - place.z) <= 3, `ihr Platz ist verbaut, und sie sitzt bei ${where()} statt neben ${place.x} ${place.y} ${place.z}`);
  mimic.remove();
}, { seconds: 120 });

// Aus älteren Fassungen: die aus den Höhlen (bis 1.0.14) sind fort; die aus Bauwerken (1.0.15, 1.0.16) bleiben im Bauwerk, werden in einer Grotte wieder die Truhe und verschwinden anderswo
probe("mimik_frueher", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  me.teleport({ x: at.x - 14.5, y: at.y, z: at.z - 14.5 }, { rotation: { x: 0, y: 135 } });
  const cx = Math.floor(at.x / CELL), cz = Math.floor(at.z / CELL), before = entryAt("overworld", cx, cz)?.entry;
  /** Eine, die nichts davon weiß, woher sie kommt (`belly`: aus einer Truhe). */
  const former = async (x, belly) => {
    const mimic = dimension.spawnEntity(MIMIC, { x: at.x + x + 0.5, y: at.y, z: at.z + 0.5 });
    await wait(4);
    for (const id of ["kaw:placed", "kaw:home"]) mimic.setDynamicProperty(id, undefined);
    if (belly) mimic.setDynamicProperty("kaw:belly", LOOT);
    return mimic;
  };
  try {
    strike("overworld", cx, cz);
    const cave = await former(0), placed = dimension.spawnEntity(MIMIC, { x: at.x + 4.5, y: at.y, z: at.z + 0.5 }), named = await former(8);
    named.nameTag = "Kiste";
    await wait(4);
    for (const mimic of [cave, placed, named]) judge(mimic);
    equal([cave, placed, named].map(m => m.isValid), [false, true, true], "aus der Höhle, aus dem Ei, benannt");
    for (const mimic of [placed, named]) mimic.remove();
    const lost = await former(0, true);
    judge(lost);
    equal([lost.isValid, dimension.getBlock(at).typeId], [false, "minecraft:air"], "aus einem Bauwerk, aber mitten in der Landschaft");
    for (const [kind, stays] of [["crypt", true], ["crystal_grotto", false]]) {
      enter("overworld", cx, cz, { k: kind, v: 0, p: [at.x, at.y, at.z], s: STANDING });
      const mimic = await former(0, true), here = { x: at.x, y: at.y, z: at.z }, yaw = yawOf(mimic);
      judge(mimic);
      if (stays) equal([mimic.isValid, homeOf(mimic)?.slice(0, 3)], [true, [Math.floor(at.x), Math.floor(at.y), Math.floor(at.z)]], `${kind}: sie bleibt`);
      else equal([mimic.isValid, dimension.getBlock(here).typeId, filled(boxOf(dimension.getBlock(here))).length > 0], [false, CHEST, true], `${kind}: wieder die Truhe (sie sah nach ${yaw} Grad)`);
      if (mimic.isValid) mimic.remove();
      dimension.getBlock(here).setType("minecraft:air");
      strike("overworld", cx, cz);
    }
  } finally {
    strike("overworld", cx, cz);
    if (before) enter("overworld", cx, cz, before);
  }
}, { seconds: 60 });

// Eine Kammer im blanken Fels sieht aus wie eine Höhle: Dort bleibt die Truhe eine Truhe (Java: MimicLairs.rock). In einem gemauerten Raum und unter freiem Himmel nicht
probe("mimik_fels", async ({ equal, dimension, at, wait }) => {
  const here = { x: at.x, y: at.y + 3, z: at.z }, fill = (r, up, down, id) => dimension.runCommand(`fill ${here.x - r} ${here.y - down} ${here.z - r} ${here.x + r} ${here.y + up} ${here.z + r} ${id}`), seen = [];
  for (const [wall, floor, open] of [["stone", "deepslate"], ["iron_ore", "stone"], ["stone_bricks", "stone"], ["stone", "stone_bricks"], ["stone", "stone", true]]) {
    fill(5, 6, 3, wall);
    fill(4, 0, 1, floor);
    fill(1, 2, 0, "air");
    if (open) fill(1, 6, 0, "air");
    dimension.runCommand(`setblock ${here.x} ${here.y} ${here.z} chest`);
    await wait(30);
    seen.push(rock(dimension, here));
  }
  equal(seen, [true, true, false, false, false], "Fels");
  fill(5, 6, 3, "air");
});

// Eine echte Truhe mit Beutetabelle, wie der Bauhof sie setzt: Wird sie zur Mimik, fällt nichts von ihrer Beute zu Boden, und beim Erschlagen kommt sie einmal
probe("mimik_echt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  me.teleport({ x: at.x - 14.5, y: at.y, z: at.z - 14.5 }, { rotation: { x: 0, y: 135 } });
  const kind = "apiary", y = at.y + 20;
  await raise(kind, { dimension, x: at.x, y, z: at.z, variant: 0, level: false });
  const place = enter("overworld", 900, 900, { k: kind, v: 0, p: [at.x, y, at.z], s: STANDING });
  try {
    const [chest] = place.chests();
    if (!ok(chest, "kein Platz mit Truhe")) return;
    equal(dimension.getBlock(chest)?.typeId, CHEST, "dort steht die Truhe nicht");
    // (was beim Bauen abfiel, gehört nicht ihr)
    const lying = () => itemsNear(dimension, chest, 8).map(e => e.getComponent("minecraft:item").itemStack.typeId).sort(), before = lying();
    const mimic = lurk(dimension, chest, chest.loot, 6);
    await wait(10);
    equal([mimic?.typeId, dimension.getBlock(chest).isAir, lying()], [MIMIC, true, before], "aus der echten Truhe");
    for (const e of itemsNear(dimension, chest, 10)) e.remove();
    if (!mimic?.isValid) return;
    mimic.kill();
    await wait(25);
    ok(itemsNear(dimension, chest, 10).length > 0, `${chest.loot}: keine Beute`);
    for (const e of itemsNear(dimension, chest, 10)) e.remove();
  } finally {
    const { x0, y0, z0, x1, y1, z1 } = place.box;
    strike("overworld", 900, 900);
    for (let h = y0; h <= y1; h += 8) dimension.runCommand(`fill ${x0} ${h} ${z0} ${x1} ${Math.min(y1, h + 7)} ${z1} air`);
  }
}, { seconds: 60 });
