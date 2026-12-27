// Was hängen bleibt, wenn jemand im falschen Augenblick geht (Nachprüfung vom 27.12.2026):
//   – Eine Wirkung ist eben abgelaufen, aber noch nicht aufgeräumt (das geschieht alle zehn Ticks). Bis 1.0.10 stand dann „−3 Ticks“ im Spielstand, und das hieß beim Wiederkommen: für immer.
//     Versteinert hätte er sich nie wieder rühren können.
//   – Er sinkt gerade sanft zu Boden (aus dem Sattel gestürzt). Danach nahm er bis zum Neustart nie wieder Schaden durch Stürze.
//   – Er steht an der Werkbank und wirft seinem Freund den Rucksack hin: Der Inhalt bleibt darin und fällt nicht vor der Werkbank heraus.
import { ItemStack, system } from "@minecraft/server";
import { safeFall, tests } from "../companions/ride.js";
import { give, lasting, level } from "../core/effects.js";
import { finish, openPack, place } from "../hero/backpack.js";
import { settle } from "../hero/pack_guard.js";
import { forgotten, inside, packId, stampOf } from "../hero/pack_store.js";
import { equip, unpacked } from "../hero/worn.js";
import { bag, items, sweepUp } from "./lib/hero.js";
import { probe } from "./lib/probe.js";
import { away, locked } from "./lib/wieder.js";

probe("Abgemeldet: eine Wirkung endet eben", async ({ ok, equal, player, wait }) => {
  let { me } = await player({ name: "Steiner" });
  // In welchem Takt sieht der Kern nach?
  give(me, "petrified", 1, 0, { quiet: true });
  for (let i = 0; i < 40 && lasting(me).length; i++) await wait(1);
  const beat = system.currentTick, turn = () => (system.currentTick - beat) % 10;
  equal(locked(me), [], "nach der Starre rührt er sich wieder");
  // Sie endet gleich nach einem dieser Blicke: Dann steht sie noch ein paar Ticks da, obwohl sie vorbei ist – und genau dann geht er
  while (turn() !== 6) await wait(1);
  give(me, "petrified", 6, 0, { quiet: true });
  await wait(7);
  const left = lasting(me);
  let saved;
  me = await away(me, was => void (saved = was.props.find(([key]) => key === "kaw:effects")?.[1]));
  await wait(40);
  console.warn(`[KAW] Abgemeldet: beim Gehen ${JSON.stringify(left)}, im Spielstand ${saved}, danach ${JSON.stringify(lasting(me))}, gesperrt ${JSON.stringify(locked(me))}`);
  ok(left[0]?.[1] < 0, `die Probe traf den Augenblick nicht (${JSON.stringify(left)})`);
  equal([level(me, "petrified"), locked(me)], [0, []], "nach dem Wiederkommen (versteinert, gesperrte Eingaben)");
  // Und wer seit der 1.0.10 schon „für immer“ so dasteht, kommt frei
  give(me, "petrified", 40, 0, { quiet: true });
  me = await away(me, was => {
    was.props = [...was.props.filter(([key]) => key !== "kaw:effects"), ["kaw:effects", JSON.stringify({ petrified: [999990000, 0] })]];
  });
  await wait(40);
  equal([level(me, "petrified"), locked(me)], [0, []], "wer schon für immer versteinert war");
}, { seconds: 40 });

probe("Abgemeldet: im sanften Fall", async ({ ok, equal, player, at, wait }) => {
  const { me, act } = await player({ name: "Federer" }), { id } = me;
  me.teleport({ x: 0.5, y: at.y + 60, z: 0.5 });
  for (let i = 0; i < 20 && me.isOnGround; i++) await wait(1);                 // (einen Augenblick lang meldet er noch den Boden, von dem er kommt)
  safeFall(me);
  await wait(14);
  ok(tests.landed.has(id), "er sinkt nicht sanft");
  await act("leave");
  await wait(30);
  equal([...tests.landed], [], "wer gegangen ist, fällt danach nie wieder");
}, { seconds: 20 });

probe("Abgemeldet: der Rucksack steht offen da", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player({ name: "Packer" }), { id } = me;
  bag(me).setItem(0, new ItemStack("kingdomsatwar:backpack"));
  equip(me, 0);
  const own = openPack(me);
  ok(own?.back && unpacked.has(id), "er steht nicht vom Rücken da");
  await act("leave");
  await wait(20);
  equal([own.entity.isValid, unpacked.has(id)], [false, false], "gegangen (steht noch da, fehlt ihm beim Wiederkommen am Rücken)");
}, { seconds: 20 });

probe("Zu zweit: Rucksack an der Werkbank verschenkt", async ({ equal, player, dimension, at, wait }) => {
  const { me } = await player(), { me: friend } = await player({ at: { x: at.x + 5.5, y: at.y, z: at.z + 0.5 } });
  const list = container => [...Array(container.size).keys()].map(i => container.getItem(i)).filter(Boolean).map(stack => `${stack.typeId.split(":")[1]}*${stack.amount}`);
  bag(me).setItem(0, new ItemStack("kingdomsatwar:backpack"));
  const own = place(me, 0);
  inside(own.entity).setItem(0, new ItemStack("minecraft:emerald", 5));
  await wait(6);
  finish(own);
  const pack = bag(me).getItem(0), id = packId(pack);
  // (er hatte die Werkbank offen, warf ihn hin, sein Freund hob ihn auf – und jetzt erst rührt er sich)
  bag(me).setItem(0, undefined);
  bag(friend).setItem(0, pack);
  await wait(2);
  settle({ player: me, had: new Map([[id, stampOf(pack)]]) });
  await wait(3);
  equal([items(dimension, at, 8).map(stack => stack.typeId), forgotten(id)], [[], false], "vor der Werkbank liegt, was im Rucksack des Freundes ist");
  const again = place(friend, 0);
  equal(list(inside(again.entity)), ["emerald*5"], "im Rucksack des Freundes");
  finish(again);
  sweepUp(dimension, at);
}, { seconds: 20 });
