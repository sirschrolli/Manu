// Die Banner mit den Wappen der Reiche (war/realm/banners.js): in den Boden gesteckt schauen sie zu dem, der sie setzt, an der Wand hängen sie flach davor, ohne Halt fallen sie
// als das, was sie sind – und an Burgen, die es schon gab, tauschen sie die Rauten aus, aber nur die, die wir selbst dort aufgehängt haben.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { FIELDS } from "../data/banners.js";
import { armsOf, bannerAt, bannerStack, isOld, poleTo, refresh, wayOf } from "../war/realm/banners.js";
import { greatRealms, realmOf } from "../war/realm/realms.js";
import { conquer, reset } from "../war/realm/state.js";
import { probe } from "./lib/probe.js";

const S = "kingdomsatwar:";

probe("Banner: aufhängen und halten", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, block = p => dimension.getBlock(p), told = p => [armsOf(block(p).typeId), wayOf(block(p))];
  bag.setItem(0, new ItemStack(`${S}eisenmark_banner`, 8));
  me.selectedSlotIndex = 0;
  // in den Boden, aus drei Richtungen gesehen
  const floor = { x: at.x, y: at.y, z: at.z + 2 }, seen = [];
  for (const yaw of [0, 45, -112.5]) {
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { rotation: { x: 30, y: yaw } });
    await wait(6);
    await act("useOnBlock", 0, { ...floor, y: at.y - 1 }, "Up");
    await wait(6);
    const [arms, way] = told(floor);
    seen.push([arms, way?.wall, way?.front, way?.turn]);
    block(floor).setType("minecraft:air");
  }
  equal(seen, [["eisenmark", false, "north", 0], ["eisenmark", false, "north", 2], ["eisenmark", false, "south", 3]], "es schaut zu dem, der es setzt");
  // an die Wand: vor die Seite, die er anklickt
  const wall = { x: at.x + 4, y: at.y + 1, z: at.z + 4 };
  for (const y of [0, 1]) dimension.setBlockType({ ...wall, y: at.y + y }, "minecraft:stone_bricks");
  me.teleport({ x: wall.x + 0.5, y: at.y, z: wall.z - 2.5 }, { rotation: { x: 0, y: 0 } });
  await wait(6);
  await act("useOnBlock", 0, wall, "North");
  await wait(6);
  const hung = { ...wall, z: wall.z - 1 };
  equal(told(hung), ["eisenmark", { wall: true, front: "north", turn: 0 }], "an der Wand");
  dimension.setBlockType(wall, "minecraft:air");
  await wait(8);
  const fallen = dimension.getEntities({ type: "minecraft:item", location: hung, maxDistance: 4 }).map(e => e.getComponent("minecraft:item").itemStack.typeId);
  equal([block(hung).isAir, fallen], [true, [`${S}eisenmark_banner`]], "ohne Wand fällt es herunter");
});

probe("Banner: alte Burgen", async ({ ok, equal, dimension, at, wait }) => {
  // Bis Fassung 1.0.14 hingen dort Banner von Minecraft mit einer Raute. Hier stehen vier: unseres; ein schlichtes weißes und eines mit einem anderen Wappen, die beide ein Spieler
  // an unsere Stellen gehängt hat; und eines, das nicht zum Bauplan gehört.
  const hang = (dx, old) => {
    const p = { x: at.x + dx, y: at.y, z: at.z }, top = { ...p, y: p.y + 1 };
    if (old) world.structureManager.place(`kaw:war/old_${old}`, dimension, p, { includeEntities: false });
    else {
      dimension.setBlockType(p, "minecraft:stone");
      dimension.setBlockPermutation(top, BlockPermutation.resolve("minecraft:standing_banner", { ground_sign_direction: 13 }));
    }
    return top;
  };
  const castle = (r, marks) => ({ id: "probe", dimension, kind: "realm_castle", entry: { r }, data: {}, marks: () => marks, saved: 0, save() { this.saved++; } });
  const told = p => [armsOf(dimension.getBlock(p).typeId) ?? dimension.getBlock(p).typeId, ...Object.values(wayOf(dimension.getBlock(p)) ?? {})], PLAIN = "minecraft:standing_banner";
  const spots = [hang(0, "rabenstein"), hang(2), hang(4, "eisenmark"), hang(6, "rabenstein")], place = castle("rabenstein", spots.map((p, i) => ({ block: i < 3 ? "rabenstein_banner" : "wanted_board", ...p })));
  await wait(4);
  [...refresh(place)];
  equal(spots.map(told), [["rabenstein", false, "north", 0], [PLAIN, false, "east", 1], [PLAIN, false, "north", 0], [PLAIN, false, "north", 0]], "Der Rabe hängt, wo die Raute hing; was ein Spieler aufgehängt hat, bleibt");
  equal([place.data.arms, place.saved], [1, 1], "und nur einmal");
  ok(isOld(dimension.getBlock(spots[3]), "rabenstein") && !isOld(dimension.getBlock(spots[3]), "dornfels"), "unser altes Banner ist zu erkennen");
  const litter = dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 80 }).length, above = Array.from({ length: 44 }, (_, i) => dimension.getBlock({ x: at.x, y: at.y + 2 + i, z: at.z })?.isAir);
  ok(!litter && above.every(Boolean), `vom Vergleichsstück bleibt etwas übrig: ${litter}`);
  // eine eroberte Burg trägt das Wappen des Spielers
  const taken = [hang(0, "army"), hang(2, "dornfels")];
  conquer("dornfels", "probe");
  [...refresh(castle("dornfels", taken.map(p => ({ block: "dornfels_banner", ...p }))))];
  reset("dornfels");
  equal(taken.map(p => armsOf(dimension.getBlock(p).typeId)), ["army", "army"], "erobert: Krone auf Blau");
  for (const p of spots) for (const y of [p.y, p.y - 1]) dimension.setBlockType({ ...p, y }, "minecraft:air");
  // jedes Reich hat sein Banner, als Block und als Gegenstand
  for (const name of Object.keys(FIELDS)) ok(bannerStack(name).typeId === bannerAt(name).type.id, name);
  equal(greatRealms().map(realm => [realm.id, FIELDS[realm.design]]), ["eisenmark", "rabenstein", "dornfels", "silberau"].map(id => [id, realmOf(id).dye]), "die großen Reiche");
  equal([[0, 1], [-1, 0], [0, -1], [1, 0], [-1, 1], [2, -5]].map(([x, z]) => Object.values(poleTo(x, z)).slice(1)), [["south", 0], ["west", 0], ["north", 0], ["east", 0], ["south", 2], ["north", 1]], "am Mast in alle Richtungen");
});
