// Mit echter Hand gespielt (Tastatur und Maus, über einen Realm): doppelt geklickt, die Maustaste zu lange gehalten, das Rad schnell gedreht, Umschalt + 9 mit dem Stab in der Hand, den Boden
// getroffen, eine Wurfwaffe in Kopfhöhe in der Wand. Was dabei geschah, steht je Probe dabei (Stand vor 1.0.12, dieselbe Probe war dort rot).
import { ItemStack, system } from "@minecraft/server";
import { pretendDevice } from "../core/device.js";
import { openHub } from "../core/hub.js";
import { pretendLag } from "../core/lag.js";
import { decides } from "../core/menu.js";
import { reports } from "../core/press.js";
import { refreshAll, waiting } from "../hero/abilities.js";
import { sessionOf } from "../hero/backpack.js";
import { BOOK } from "../hero/settings.js";
import { worn } from "../hero/worn.js";
import { chosen, withSpells } from "../magic/staff.js";
import { life, stage } from "./lib/fight.js";
import { bag, count, teach } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
/** Sofort, im selben Tick: Ein echter Klick wartet nicht. */
const now = (me, action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: me.name, action, args }));

probe("Hand: ein Fenster je Doppelklick", async ({ equal, player, wait }) => {
  const { me } = await player(), open = [];
  let shown = 0;
  decides(me, () => (shown++, new Promise(done => void open.push(done))));
  const shut = async () => {
    for (const done of open.splice(0)) done(undefined);
    await wait(2);
  };
  // Früher: zwei Fenster, das zweite erschien, sobald das erste zuging
  openHub(me);
  await wait(4);
  openHub(me);
  await wait(4);
  equal(shown, 1, "zweimal geklickt, ehe das Menü da war: Es geht einmal auf");
  await shut();
  openHub(me);
  await wait(2);
  equal(shown, 2, "geschlossen und gleich wieder geöffnet: Das gilt");
  await wait(40);
  openHub(me);
  await wait(2);
  equal(shown, 3, "ging das erste unterwegs verloren, sperrt es ihn nicht aus");
  await shut();
  // Mit der Chronik in der Hand, die Maustaste zu lange gehalten
  bag(me).setItem(8, new ItemStack(BOOK));
  shown = 0;
  for (let i = 0; i < 3; i++) {
    now(me, "use", 8);
    now(me, "stopUse");
    await wait(5);
  }
  equal(shown, 1, "die Chronik benutzt, dreimal gemeldet: ein Menü");
  await shut();
});

probe("Hand: der Stab auf der 1", async ({ equal, player, wait }) => {
  const { me, act } = await player();
  pretendDevice(me, "KeyboardAndMouse");
  const staff = () => bag(me).getItem(0);
  bag(me).setItem(0, withSpells({ fire: 1, ice: 1, water: 1 }, 0));
  bag(me).setItem(2, new ItemStack("minecraft:bread"));
  bag(me).setItem(8, new ItemStack(BOOK));
  me.selectedSlotIndex = 0;
  await wait(8);
  const at = () => [me.selectedSlotIndex, chosen(staff())], begin = chosen(staff());
  teach(me, { sprint: 1 }, 60);
  refreshAll(me);
  await act("sneak", true);
  await wait(8);
  // Früher: Umschalt + 9 blätterte nur den Zauber zurück, die Fähigkeit kam nie
  me.selectedSlotIndex = 8;
  await wait(8);
  equal([...at(), waiting(me, "sprint") > 0], [0, begin, true], "Umschalt + 9: die Fähigkeit, nicht der nächste Zauber");
  // Das Mausrad: Eine Rast nach der anderen, die zweite, ehe die Hand auf seinem Bild zurück ist (früher hielt er dann das Brot)
  pretendLag(me, 6);
  await wait(30);
  const start = chosen(staff()), order = ["aether_bolt", "fire", "ice", "water"], after = n => order[(order.indexOf(start) + n) % order.length];
  me.selectedSlotIndex = 1;
  await wait(2);
  me.selectedSlotIndex = 2;
  await wait(8);
  equal(at(), [0, after(2)], "zwei Rasten schnell nacheinander: zwei Zauber weiter, der Stab bleibt in der Hand");
  await wait(30);
  me.selectedSlotIndex = 1;
  await wait(12);
  me.selectedSlotIndex = 1;
  await wait(8);
  equal(at(), [0, after(4)], "langsam gedreht: je Rast einer");
  me.selectedSlotIndex = 8;
  await wait(8);
  equal(at(), [0, after(3)], "wer gerade am Rad dreht, blättert auch über die Chronik zurück");
  await wait(30);
  me.selectedSlotIndex = 5;
  await wait(6);
  equal(me.selectedSlotIndex, 5, "eine andere Zahl wechselt den Gegenstand");
  pretendDevice(me);
});

probe("Hand: Schmuck und Rucksack", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  me.selectedSlotIndex = 0;
  const hand = () => bag(me).getItem(0)?.typeId.slice(OWN.length), rings = () => Object.values(worn(me)).map(piece => piece.id.slice(OWN.length)).filter(id => id.endsWith("_ring"));
  /** Was das Spiel meldet: So dicht wie eine gehaltene Taste (alle vier, fünf Ticks) benutzt kein Probenspieler etwas, darum sagt es die Probe selbst */
  const use = async (pause = 5) => {
    const itemStack = bag(me).getItem(0);
    if (itemStack) reports({ source: me, itemStack });
    await wait(pause);
  };
  const all =["strength_ring", "life_ring", "warding_ring", "miner_ring", "fortune_ring", "swiftness_ring"];
  let last;
  for (const name of all) {                                        // so lange anlegen, bis alle Plätze belegt sind
    bag(me).setItem(0, new ItemStack(OWN + name));
    await wait(10);
    await use(10);
    last = name;
    if (hand()) break;
  }
  ok(hand() && hand() !== last, `alle Plätze belegt, der alte liegt in der Hand: ${hand()}`);
  const next = "swiftness_ring";
  bag(me).setItem(0, new ItemStack(OWN + next));
  await wait(12);
  // Früher: beim zweiten Mal wieder abgelegt, beim dritten angelegt …
  await use();
  await use();
  ok(rings().includes(next) && hand() !== next, `doppelt geklickt: Der neue bleibt am Finger (${rings()}, in der Hand ${hand()})`);
  await wait(12);
  await use(10);
  ok(!rings().includes(next) && hand() === next, `nach einer Pause tauscht er wieder (${rings()}, in der Hand ${hand()})`);
  // Früher: der Rucksack klappte beim zweiten Mal zu und stand neu da
  bag(me).setItem(0, new ItemStack(`${OWN}backpack`));
  await wait(12);
  await use();
  const first = sessionOf(me)?.entity.id;
  await use();
  await use();
  ok(first !== undefined && sessionOf(me)?.entity.id === first, `die Taste gehalten: Er steht noch, wie er stand (${first}, ${sessionOf(me)?.entity.id})`);
});

probe("Hand: schwere Waffen", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  const cow = await s.dummy(2.4);
  await s.hold("morning_star");
  await s.face(cow);
  const strike = async () => {
    const before = life(cow);
    await act("attack", cow.id);
    await wait(2);
    return Math.round((before - life(cow)) * 10) / 10;
  };
  const full = await strike();
  await wait(40);
  // Im Getümmel trifft man leicht den Boden: In Java zählt das nicht als Hieb (früher schlug der nächste nur mit einem Fünftel)
  const block = { x: at.x + 1, y: at.y, z: at.z + 1 };
  dimension.setBlockType(block, "minecraft:obsidian");
  await act("breakBlock", block, "Up");
  await wait(3);
  await act("stopBreak");
  await s.face(cow);
  const after = await strike();
  ok(full > 8 && Math.abs(after - full) < 1.5, `nach einem Schlag gegen einen Block: ${after} statt ${full}`);
  dimension.setBlockType(block, "minecraft:air");
  await s.reset();
});

probe("Hand: Wurfwaffe in der Wand", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  for (let y = 0; y < 5; y++) for (let x = -1; x <= 1; x++) dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + 6 }, "minecraft:stone");
  for (const [high, wanted] of [[1.2, 0], [2.1, 0], [3.6, 1]]) {
    await s.hold("throwing_knife");
    await act("lookAt", { x: at.x + 0.5, y: at.y + high + 0.15, z: at.z + 6 });
    await wait(4);
    await act("use", 0);
    await act("stopUse");
    await wait(16);
    const stuck = dimension.getEntities({ type: `${OWN}thrown_knife`, location: me.location, maxDistance: 12 })[0], up = stuck ? Math.round((stuck.location.y - at.y) * 100) / 100 : undefined;
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 5.2 });
    await wait(24);
    const left = dimension.getEntities({ type: `${OWN}thrown_knife`, location: me.location, maxDistance: 12 }).length;
    // (früher blieb stecken, was höher als anderthalb Blöcke saß; dreieinhalb sind auch in Java zu hoch)
    equal([left, count(me, `${OWN}throwing_knife`)], [wanted, 1 - wanted], `Wurfmesser ${up} Blöcke über dem Boden`);
    for (const e of dimension.getEntities({ type: `${OWN}thrown_knife` })) e.remove();
    me.teleport(s.home, { rotation: { x: 0, y: 0 } });
    await wait(4);
  }
  for (let y = 0; y < 5; y++) for (let x = -1; x <= 1; x++) dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + 6 }, "minecraft:air");
});
