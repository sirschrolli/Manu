// Wer durch einen Schlund geht, kommt wieder davor heraus und nicht dahinter: Hinter denen der Bauwerke stehen Mauer und Hügel. Nachgesehen wird nur alle vier Ticks – wer
// hineinrennt, ist dann oft schon über die Mitte und steht an der Rückwand (bis 1.0.10 kam er in der Hälfte der Fälle im Fels heraus, seine Begleiter auch).
import { escape } from "../dungeon/passage.js";
import { dungeonOf, forget } from "../dungeon/record.js";
import { raise } from "../world/build.js";
import { isFirm } from "../world/ground.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const GATE = "kingdomsatwar:dungeon_gate";
/** Die Gruft, wie der Weltgenerator sie setzt: Der Schlund steht quer zu z, vorn ist Süden (SITES.dungeon.variants) */
const CRYPT = 2;

probe("Dungeon: zurück vor den Schlund", async ({ ok, player, dimension, at, wait }) => {
  const { x, y, z } = at, front = { x: x + 0.5, y, z: z + 3.5 }, { me, act } = await player(), life = me.getComponent("minecraft:health");
  await raise("dungeon", { dimension, x, y, z, variant: CRYPT, level: false });
  ok(dimension.getBlock(at)?.typeId === GATE, `kein Schlund: ${dimension.getBlock(at)?.typeId}`);
  ok([-1, -2, -3].every(far => isFirm(dimension.getBlock({ x, y, z: z + far }))), "hinter dem Schlund ist kein Fels – dann prüft diese Probe nichts");
  let dungeon;
  /** Durch den Schlund: `step` bringt ihn hinein. Gibt den Rückweg, den sich der Dungeon merkt. */
  const go = async step => {
    me.teleport(front, { dimension, rotation: { x: 0, y: 180 } });
    await wait(45);                                                    // (sonst gälte er als eben hindurchgegangen)
    await step();
    ok(await until(() => dungeonOf(me), 900), `nicht im Dungeon, sondern bei ${JSON.stringify(me.location)} in ${me.dimension.id}`);
    await act("stop");
    dungeon = dungeonOf(me) ?? dungeon;
    await wait(20);
    return dungeon?.returnOf(me);
  };
  /** Wieder heraus, und eine Weile stehen bleiben: Steckt er im Fels? */
  const home = async how => {
    const before = life.currentValue;
    escape(me);
    await until(() => me.dimension.id === dimension.id, 200);
    await wait(50);
    const here = me.location, stone = [0.1, 1.1].map(up => dimension.getBlock({ ...here, y: here.y + up })).filter(isFirm).map(block => block.typeId), text = `${(here.x - x).toFixed(1)} ${(here.y - y).toFixed(1)} ${(here.z - z).toFixed(1)}`;
    ok(!stone.length && here.z > z + 1, `${how}: Er kommt bei ${text} heraus (der Schlund steht bei 0 0 0, vorn ist +z), in ${stone.join(", ") || "der Luft"}`);
    ok(life.currentValue >= before, `${how}: Er verliert dort Leben (${before} -> ${life.currentValue})`);
  };
  // im Lauf
  const ran = await go(async () => {
    await act("lookAt", { x: x + 0.5, y: y + 1.6, z: z - 6 });
    await act("sprint", true);
    await act("walk", 0, 1, 1);
  });
  await act("sprint", false);
  ok(ran?.z > z + 1, `im Lauf: Rückweg gemerkt bei ${(ran?.z - z).toFixed(1)}`);
  await home("im Lauf");
  // an der Rückwand: So weit kommt, wer rennt, bis der Takt ihn sieht
  const pressed = await go(async () => me.teleport({ x: x + 0.5, y, z: z + 0.32 }, { rotation: { x: 0, y: 180 } }));
  ok(pressed?.z > z + 1, `an der Rückwand: Rückweg gemerkt bei ${(pressed?.z - z).toFixed(1)}`);
  await home("an der Rückwand");
  // ein Rückweg aus einer früheren Fassung, mitten im Hügel
  await go(async () => me.teleport({ x: x + 0.5, y, z: z + 0.8 }));
  dungeon.remember(me, { d: dimension.id, x: x + 0.5, y, z: z + 0.5 - 2.2, yaw: 180 });
  await home("alter Rückweg");
  // Ein selbst gebauter Schlund, frei von beiden Seiten: Wer von hinten kommt, kommt hinten heraus
  dimension.runCommand(`fill ${x - 14} ${y - 1} ${z - 20} ${x + 14} ${y + 26} ${z + 11} air`);
  dimension.runCommand(`fill ${x - 14} ${y - 1} ${z - 20} ${x + 14} ${y - 1} ${z + 11} stone`);
  for (let up = 0; up < 3; up++) dimension.runCommand(`setblock ${x} ${y + up} ${z} ${GATE} ["kaw:axis"="x"]`);
  me.teleport({ x: x + 0.5, y, z: z - 2.5 }, { rotation: { x: 0, y: 0 } });
  await wait(45);
  me.teleport({ x: x + 0.5, y, z: z + 0.7 });
  ok(await until(() => dungeonOf(me), 900), "von hinten: nicht im Dungeon");
  await wait(20);
  ok(dungeonOf(me)?.returnOf(me)?.z < z, `von hinten: Rückweg gemerkt bei ${(dungeonOf(me)?.returnOf(me)?.z - z).toFixed(1)}`);
  escape(me);
  await until(() => me.dimension.id === dimension.id, 200);
  if (dungeon) forget(dungeon);
  for (let up = 0; up < 3; up++) dimension.setBlockType({ x, y: y + up, z }, "minecraft:air");
}, { seconds: 150 });
