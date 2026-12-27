// Alle gehen mitten aus einem Dungeon fort und kommen wieder. Was dort gerade zu war oder unter Wasser stand, liegt dann in entladenem Land: Es muss aufgehen und ablaufen, sobald
// wieder jemand in der Nähe ist – wer wiederkommt, steht erst am Eingang, und der ist von der Halle des Wächters im Mittel zweihundert Blöcke entfernt.
import { BlockPermutation } from "@minecraft/server";
import { roomBoss } from "../boss/hueter/index.js";
import { alive } from "../core/combat.js";
import { bury } from "../dungeon/collapse.js";
import { prepareRoom } from "../dungeon/construction.js";
import { floodRoom } from "../dungeon/curses/place.js";
import { boxOf, doorsOf } from "../dungeon/floors.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonPlan_Link as Link, DungeonRealm } from "../dungeon/generated/plan.js";
import { DungeonBuilder, DungeonFurnisher } from "../dungeon/generated/rooms.js";
import { guardians } from "../dungeon/lairs.js";
import { escape, sendHome, travel } from "../dungeon/passage.js";
import { create, forget } from "../dungeon/record.js";
import { spotIn } from "../dungeon/spots.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { spoils } from "../dungeon/trophies.js";
import { withLoaded } from "../world/load.js";
import { middle, until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const BARS = "minecraft:iron_bars", GATE = "kingdomsatwar:dungeon_gate";
/** Irrgarten mit drei Ebenen; das Tor des ersten Wächters ist 168 Blöcke vom Eingang entfernt */
const SEED = 195;
/** Zitadelle mit einer Spiegelkammer auf der obersten Ebene, siebzig Blöcke vom Eingang */
const CHAMBER = 1;
const arches = (dungeon, room) => [...doorsOf(dungeon.plan, dungeon.index, room)].filter(({ link, other }) => link === Link.ARCH && other);
/** Der Raum nebenan, in dem man mitten auf festem Boden steht (keine Schlucht, keine Brücke) und der nicht vollläuft */
const beside = (dungeon, room) => arches(dungeon, room).map(({ other }) => other).find(other => other.kind !== Kind.LAIR && !floodRoom(dungeon.plan, other) && !/CHASM|BRIDGE/.test(`${other.form}`));
/** Der erste passende Raum der obersten Ebene, weit genug vom Eingang, und der daneben */
function pair(dungeon, fits) {
  const { plan } = dungeon, entry = plan.entry(0);
  return plan.rooms().filter(room => room.floor === 0 && fits(room) && Math.max(Math.abs(room.i0 - entry.i0), Math.abs(room.j0 - entry.j0)) > 6).map(room => [room, beside(dungeon, room)]).find(([, other]) => other) ?? [];
}
/** Ein Dungeon, in dem jemand schon war, mit dem Weg hinein und heraus */
async function visit(player, wait, banes, name, seed = SEED) {
  const { me } = await player({ name }), home = { d: me.dimension.id, ...me.location, yaw: 0 }, dungeon = create({ theme: DungeonTheme.CRYPT, seed, banes, stage: 0 }), { dimension } = dungeon;
  me.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
  const loaded = at => dimension.isChunkLoaded(at);
  return {
    me, dungeon, dimension, loaded,
    enter: () => travel(me, dungeon, home),
    /** Mit der Schriftrolle heim, und warten, bis dort nichts mehr geladen ist */
    async flee(at) {
      escape(me);
      await until(() => me.dimension.id === home.d, 200);
      const gone = await until(() => !loaded(at), 500);
      await wait(45);
      return gone;
    },
    over() {
      if (dungeon.contains(me)) sendHome(me, dungeon);
      forget(dungeon);
    },
  };
}

probe("Dungeon: fort aus der verschlossenen Halle", async ({ ok, equal, player, wait }) => {
  const { me, dungeon, dimension, loaded, enter, flee, over } = await visit(player, wait, [DungeonBane.CAT_EYES], "Flucht"), { plan } = dungeon, lair = plan.lair(0), spot = plan.bossDoor(0);
  const door = DungeonBuilder.bossDoorBars(plan, dungeon.index, 0), gate = DungeonBuilder.gateBars(plan, dungeon.index, 0), at = door[door.length >> 1];
  const kinds = cells => [...new Set(cells.map(cell => dimension.getBlock(cell)?.typeId ?? "nicht geladen"))].join(", "), into = () => me.teleport(middle(dungeon, lair, 0.2));
  await enter();
  await prepareRoom(dungeon, lair, into);
  ok(await until(() => dungeon.locked(0) && guardians(dungeon, 0).length === 1, 300), `Der Kampf beginnt nicht (Gitter ${dungeon.locked(0)}, Wächter ${guardians(dungeon, 0).length})`);
  equal(kinds(door), BARS, "Das Gitter ist zu");
  ok(await flee(at), "Die Halle bleibt geladen – dann prüft diese Probe nichts");
  // wieder da: Am Eingang weiß niemand, wie es an der Halle steht
  await enter();
  await wait(40);
  ok(dungeon.contains(me) && !loaded(at), "am Eingang ist die Halle schon geladen");
  // (ihr Lohn, wenn erst jetzt der letzte Gegner der Ebene fällt – „Verschlossene Treppe“)
  const bag = me.getComponent("minecraft:inventory").container, keys = () => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack?.typeId === "kingdomsatwar:vault_key").length;
  spoils(dungeon, 0, false);
  ok(await until(() => keys() === 1, 100), `Der Schlüssel des Wächters ist fort (${keys()})`);
  // vor dem Tor
  const { x, y, z } = DungeonRealm.cellCenter(dungeon.index, 0, spot.i, spot.j);
  await prepareRoom(dungeon, plan.roomAt(0, spot.i, spot.j), () => me.teleport({ x: x + 0.5 + spot.dir.x * 3, y, z: z + 0.5 + spot.dir.z * 3 }));
  ok(await until(() => door.every(cell => dimension.getBlock(cell)?.isAir), 100), `Das Gitter zur Halle steht noch: ${kinds(door)} (gilt als zu: ${dungeon.locked(0)})`);
  into();
  ok(await until(() => dungeon.locked(0) && guardians(dungeon, 0).length === 1, 300), `Der zweite Kampf beginnt nicht (Gitter ${dungeon.locked(0)}, Wächter ${guardians(dungeon, 0).length})`);
  await wait(40);
  equal(guardians(dungeon, 0).length, 1, "ein Wächter");
  // Der Wächter ist gefallen, und der Server hält an, ehe darunter etwas steht: Beim nächsten Mal geht es trotzdem hinab
  dungeon.data.guards[0].dead = true;
  roomBoss(`dungeon/${dungeon.index}/0`)?.leave();
  dungeon.setOpen(0);
  ok(await until(() => gate.every(cell => dimension.getBlock(cell)?.isAir), 900), `Das Gitter zur Treppe steht noch: ${kinds(gate)}`);
  ok(dungeon.built(plan.entry(1)), "Es öffnet sich, ehe unten etwas steht");
  equal(kinds(door), "minecraft:air", "Auch das Tor der Halle ist offen");
  over();
}, { seconds: 170 });

probe("Dungeon: fort, während ein Raum vollläuft", async ({ ok, player, wait }) => {
  const { me, dungeon, dimension, loaded, enter, flee, over } = await visit(player, wait, [DungeonBane.FLOOD, DungeonBane.CAT_EYES], "Flut"), { plan } = dungeon;
  // ein Raum, der vollläuft, und daneben einer, der trocken bleibt
  const [wet, dry] = pair(dungeon, room => floodRoom(plan, room) && room.kind !== Kind.TRAP);
  if (!ok(wet, "kein passender Raum in diesem Grundriss")) return over();
  const { x0, x1, z0, z1 } = boxOf(dungeon.index, wet), y = DungeonRealm.floorY(wet.floor), at = middle(dungeon, wet), cells = arches(dungeon, wet).flatMap(arch => arch.cells);
  const water = () => {
    let n = 0;
    for (let x = x0 + 1; x < x1; x++) for (let z = z0 + 1; z < z1; z++) if (dimension.getBlock({ x, y, z })?.typeId.endsWith("water")) n++;
    return n;
  };
  const bars = () => cells.filter(cell => dimension.getBlock(cell)?.typeId === BARS).length, nextDoor = () => prepareRoom(dungeon, dry, () => me.teleport(spotIn(dungeon, dry)));
  await enter();
  await nextDoor();
  await wait(330);                                                     // (so lange hält der Dungeon die Gegend selbst; danach nur noch, wer dort steht)
  me.teleport(spotIn(dungeon, wet));
  ok(await until(() => water() > 40, 200), `Der Raum läuft nicht voll: ${water()}`);
  ok(bars() > 0, "kein Gitter in den Bögen");
  ok(await flee(at), "Der Raum bleibt geladen – dann prüft diese Probe nichts");
  await wait(220);                                                     // (inzwischen wäre das Wasser längst abgelaufen)
  await enter();
  await wait(30);
  ok(!loaded(at), "am Eingang ist der Raum schon geladen");
  await nextDoor();
  ok(await until(() => water() === 0 && bars() === 0, 300), `Nach der Rückkehr stehen noch ${water()} Felder unter Wasser, ${bars()} Stäbe in den Bögen`);
  over();

  // Dasselbe nach einem Neustart: Was offen blieb, steht nur noch im Buch, und beim ersten Blick ist niemand in der Nähe
  const later = await visit(player, wait, [DungeonBane.CAT_EYES], "Neustart"), other = later.dungeon, box = boxOf(other.index, wet), [arch] = arches(other, wet);
  const left = () => {
    const one = other.dimension.getBlock({ x: box.x0 + 4, y, z: box.z0 + 4 })?.typeId, two = arch.cells.map(cell => other.dimension.getBlock(cell)?.typeId);
    return `${one}, ${[...new Set(two)]}`;
  };
  await prepareRoom(other, dry, () => {
    other.dimension.setBlockType({ x: box.x0 + 4, y, z: box.z0 + 4 }, "minecraft:water");
    for (const cell of arch.cells) other.dimension.setBlockType(cell, BARS);
    other.data.flooded = [wet.id];
    other.data.barred = [arch.cells.map(cell => [cell.x, cell.y, cell.z])];
  });
  await until(() => !other.dimension.isChunkLoaded(middle(other, wet)), 500);
  await later.enter();
  await wait(40);
  await prepareRoom(other, dry, () => later.me.teleport(spotIn(other, dry)));
  ok(await until(() => !/water|bars/.test(left()) && !/undefined/.test(left()), 300), `nach einem Neustart: ${left()}`);
  later.over();
}, { seconds: 200 });

probe("Dungeon: Gegner erwachen erst, wenn ihr Raum geladen ist", async ({ ok, player, wait }) => {
  const { me, dungeon, dimension, loaded, enter, over } = await visit(player, wait, [DungeonBane.CAT_EYES], "Schläfer");
  // eine Wachstube, die schon steht, in der aber noch niemand war, und der Gang davor
  const [room, hall] = pair(dungeon, one => one.kind === Kind.GUARD), at = middle(dungeon, room);
  const foes = () => dimension.getEntities({ tags: ["kaw_dungeon_mob"], location: at, maxDistance: 16 }).length;
  await prepareRoom(dungeon, room);
  ok(await until(() => !loaded(at), 500), "Der Raum bleibt geladen – dann prüft diese Probe nichts");
  await enter();
  await wait(20);
  // (ein Probenspieler lädt um sich herum nichts, wenn er in ungeladenes Land kommt: So steht ein echter da, dessen Land noch unterwegs ist)
  me.teleport(middle(dungeon, hall, 0.2));
  for (let i = 0; i < 40 && !loaded(at); i++) await wait(1);
  ok(loaded(at) || !dungeon.awake(room), "Sie gelten als erwacht, ehe dort etwas geladen ist");
  await prepareRoom(dungeon, room, () => me.teleport(middle(dungeon, hall, 0.2)));
  ok(await until(() => dungeon.awake(room) && foes() > 0, 200), `erwacht ${dungeon.awake(room)}, da sind ${foes()} Gegner`);
  over();
}, { seconds: 120 });

probe("Dungeon: zurück mitten in die Spiegelkammer", async ({ ok, equal, player, wait }) => {
  const { me, dungeon, dimension, loaded, enter, flee, over } = await visit(player, wait, [DungeonBane.CAT_EYES], "Spiegel", CHAMBER), { plan } = dungeon;
  const room = plan.rooms().find(one => one.floor === 0 && one.kind === Kind.MIRROR), at = middle(dungeon, room), door = DungeonFurnisher.mirrorDoor(plan, dungeon.index, room).map(({ x, y, z }) => ({ x, y, z }));
  const images = () => dimension.getEntities({ type: "kingdomsatwar:mirror_image", location: at, maxDistance: 30 }).filter(alive), glass = () => door.filter(cell => dimension.getBlock(cell)?.typeId === "kingdomsatwar:mirror_glass").length;
  await enter();
  await prepareRoom(dungeon, room, () => me.teleport(spotIn(dungeon, room)));
  ok(await until(() => images().length > 0, 200), "Kein Spiegelbild tritt ihm entgegen");
  const many = images().length;
  equal(glass(), 9, "der große Spiegel");
  ok(await flee(at), "Die Kammer bleibt geladen – dann prüft diese Probe nichts");
  // mitten im Kampf brach die Verbindung ab, und er ist wieder da, ehe die Kammer geladen ist (ein Probenspieler lädt sie von selbst gar nicht)
  me.teleport(at, { dimension });
  await wait(60);
  ok(dungeon.contains(me) && !loaded(at), "Die Kammer ist schon geladen – dann prüft dieser Schritt nichts");
  await prepareRoom(dungeon, room);
  ok(await until(() => images().length === many, 200), `Spiegelbilder nach der Rückkehr: ${images().length} statt ${many}`);
  await wait(40);
  equal([dungeon.data.mirrors[room.id], glass()], [1, 9], "Stand der Kammer (1: Der Kampf läuft noch), Scheiben des großen Spiegels");
  for (const image of images()) image.kill();
  ok(await until(() => glass() === 0, 300), `Alle Spiegelbilder sind zersprungen, und vom großen Spiegel stehen noch ${glass()} Scheiben vor dem Schatz`);
  over();
}, { seconds: 120 });

probe("Dungeon: Schlund auf der Grenze zweier Chunks",async ({ ok, equal, dimension, wait }) => {
  // (zwei Chunks, die nichts sonst geladen hält; der Schlund steht mit einer Säule im linken, mit zweien im rechten)
  const x = 2000, z = 2008, y = 150, door = BlockPermutation.resolve(GATE, { "kaw:axis": "x" }), cells = [-1, 0, 1].flatMap(dx => [0, 1, 2].map(dy => ({ x: x + dx, y: y + dy, z }))), left = () => cells.filter(cell => dimension.getBlock(cell)?.typeId === GATE).length;
  const both = { x0: x - 16, z0: z - 8, x1: x + 15, z1: z + 7 };
  await withLoaded(dimension, both, async () => cells.forEach(cell => dimension.setBlockPermutation(cell, door)), "probe");
  await wait(20);
  const dungeon = create({ gate: { d: dimension.id, x, y, z, axis: "x" }, theme: DungeonTheme.CRYPT, seed: 5, banes: [] });
  dungeon.ruin(1);
  await withLoaded(dimension, { ...both, x0: x }, async () => {
    ok(!dimension.isChunkLoaded({ x: x - 1, y, z }), "die linke Hälfte ist auch geladen – dann prüft dieser Schritt nichts");
    bury(dungeon);
    await wait(50);
  }, "probe");
  await withLoaded(dimension, both, async () => {
    await wait(50);
    bury(dungeon);
    equal([left(), dungeon.buried], [0, true], "offene Blöcke des Schlunds, verschüttet");
    cells.forEach(cell => dimension.setBlockType(cell, "minecraft:air"));
  }, "probe");
  forget(dungeon);
}, { seconds: 90 });
