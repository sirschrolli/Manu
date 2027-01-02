// Was aus besiegten Herrschern wird (war/reich/dynasty.js), mit einem echten Spieler: Er kniet und lässt sich nicht mehr schlagen, das Fenster des Urteils, begnadigt, abgesetzt,
// an der Kette in den Kerker, Lösegeld; der Erbe, der Rückkehrer, der gebrochene Schwur; ohne Spieler fällt er wirklich.
import { BlockPermutation } from "@minecraft/server";
import { on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { total } from "../core/coins.js";
import { pretendDevice } from "../core/device.js";
import { answers, probe } from "./lib/probe.js";
import { note, open as record } from "./lib/augen.js";
import { steel } from "./lib/boss.js";
import { fullLife, share } from "../war/fighter.js";
import { deliver, freeBunks, offered, openLedger, prisoners, ransom } from "../war/bounty/jail.js";
import { atRest, awaited, hasten, throneOf } from "../war/reich/dynasty.js";
import { muster, vanish } from "../war/realm/warriors.js";
import { greatRealms, ruler } from "../war/realm/realms.js";
import { atWar, isLordless, pactIf } from "../war/realm/state.js";

const feats = [], flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
on("feat", ({ id }) => feats.push(id));
const KNEELS = 1, EXILED = 3, BOUND = 4, JAILED = 5;

probe("Herrscher: Urteil", async ({ ok, equal, player, dimension, at, wait }) => {
  record();
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me, act } = await player({ at: spot }), body = steel(me), [harald, morwen, kasimir, ansgar] = greatRealms();
  pretendDevice(me, "KeyboardAndMouse");
  /** Schlägt ihn, bis er kniet (Deckung und Ausweichen aus). */
  const beat = async realm => {
    // (mit einem Posten: Wer keinen hat, zieht nach der Begnadigung ab)
    const f = muster(dimension, "lord", realm, { x: at.x + 3.2, y: at.y, z: at.z + 0.5 }, { p: [at.x + 3, at.y, at.z] }, 90);
    await wait(3);
    f.target = me;
    for (let i = 0; i < 40 && !f.brain.fate(); i++) {
      f.brain.interrupt(0);
      f.brain.lastGuard = f.brain.lastEvade = f.brain.tickCount;
      body.heal();
      f.entity.applyDamage(1e6, { cause: "entityAttack", damagingEntity: me });
      await wait(12);
    }
    equal(f.brain.fate(), KNEELS, `${realm.id}: kniet nicht (${share(f).toFixed(2)})`);
    await wait(60);
    return f;
  };
  /** Greift nach ihm und wählt im Fenster. */
  const choose = async (f, verdict) => {
    me.teleport({ x: f.entity.location.x - 1.8, y: at.y, z: f.entity.location.z });
    await wait(4);
    answers(me, [`tun_${verdict}`]);
    await act("lookAtEntity", f.entity.id);
    await act("interactEntity", f.entity.id);
    await wait(8);
  };
  // ---------------------------------------------------------------------------------------------- begnadigt
  let f = await beat(harald), before = share(f);
  equal([f.brain.moveName(), atRest(harald.id), isLordless(harald.id)], ["kniet", true, false], "Harald kniet, die Waffen ruhen");
  f.entity.applyDamage(500, { cause: "entityAttack", damagingEntity: me });
  await wait(3);
  equal(share(f), before, "am Knienden prallt der Schlag ab");
  ok(["kingdoms/ruler_eisenmark", "kingdoms/four_crowns"].every(id => feats.includes(id)), `Fortschritte: ${feats}`);
  await choose(f, "pardon");
  equal([throneOf(harald.id).fate, !!pactIf(harald.id, me.id)?.tributary, atWar(harald.id, me.id), isLordless(harald.id)], ["pardoned", true, false, false], "begnadigt: Frieden und Tribut");
  for (let i = 0; i < 200 && f.brain.fate(); i++) await wait(1);
  equal([f.brain.fate(), f.entity.isValid], [0, true], "er verneigt sich und ist wieder frei");
  await wait(5);
  ok(share(f) > 0.4 && !f.target, `er steht wieder auf (${share(f).toFixed(2)})`);
  Object.assign(throneOf(harald.id), { plan: "oath", due: 1 });
  hasten(harald);
  equal([throneOf(harald.id).fate, throneOf(harald.id).campaign, atWar(harald.id, me.id)], ["reigns", true, true], "er bricht seinen Schwur");
  vanish(f);
  // ---------------------------------------------------------------------------------------------- abgesetzt, ein Erbe
  f = await beat(morwen);
  await choose(f, "depose");
  equal([f.brain.fate(), isLordless(morwen.id), ["exiled"].includes(throneOf(morwen.id).fate)], [EXILED, true, true], "abgesetzt");
  for (let i = 0; i < 400 && f.entity.isValid; i++) await wait(1);
  ok(!f.entity.isValid, "sie geht nicht fort");
  Object.assign(throneOf(morwen.id), { plan: "heir", due: 1 });
  hasten(morwen);
  equal([throneOf(morwen.id).reign, awaited(morwen), isLordless(morwen.id)], [1, true, false], "ein Erbe hat die Krone");
  f = muster(dimension, "lord", morwen, { x: at.x + 5, y: at.y, z: at.z + 0.5 }, {}, 90);
  await wait(4);
  ok(f.entity.getProperty("kingdomsatwar:gestalt") >= 4, "der Erbe sieht aus wie Morwen");
  note("name", { text: ruler(morwen) });
  console.warn(`[KAW] Der Erbe: ${f.brain.look().id()}, ${f.entity.nameTag}, Leben ${Math.round(fullLife(f))}`);
  vanish(f);
  // ---------------------------------------------------------------------------------------------- gefangen, Kette, Kerker, Lösegeld
  f = await beat(kasimir);
  await choose(f, "capture");
  equal([f.brain.fate(), throneOf(kasimir.id).fate, f.entity.getProperty("kingdomsatwar:chain")], [BOUND, "captive", 1], "gefangen, an der Kette");
  for (let i = 0; i < 12; i++) {
    me.teleport({ x: me.location.x - 0.7, y: at.y, z: me.location.z - 0.45 });
    await wait(6);
  }
  await wait(20);
  ok(flat(f.entity.location, me.location) < 5, `er bleibt zurück: ${flat(f.entity.location, me.location).toFixed(1)}`);
  equal(f.brain.moveName(), "gebunden", "er geht mit gebundenen Händen");
  const ledger = { x: at.x - 6, y: at.y, z: at.z - 6 };
  dimension.setBlockType(ledger, "kingdomsatwar:jail_ledger");
  dimension.setBlockPermutation({ x: at.x - 9, y: at.y, z: at.z - 9 }, BlockPermutation.resolve("kingdomsatwar:prison_bunk", { "minecraft:cardinal_direction": "south" }));
  await wait(3);
  equal([deliver(me, ledger), freeBunks(dimension, ledger).length], [1, 0], "in den Kerker");
  await wait(30);
  equal([f.brain.fate(), f.brain.moveName(), f.entity.getProperty("kingdomsatwar:chain"), prisoners(dimension, ledger).length], [JAILED, "gebunden_sitzt", 0, 1], "er sitzt auf der Pritsche");
  ok(flat(f.entity.location, { x: at.x - 8.5, z: at.z - 8.5 }) < 0.7, `er sitzt bei ${JSON.stringify(f.entity.location)}`);
  equal(offered(f.entity), false, "Lösegeld erst nach einem Tag");
  f.brain.devJailedAt(gameTime() - 24001);
  const worth = ransom(f.entity), purse = total(me);
  answers(me, [0, "realm.kingdomsatwar.dornfels.ruler", "gui.kingdomsatwar.jail.ransom"]);
  await openLedger(me, dimension, ledger);
  await wait(3);
  equal([total(me) - purse, f.entity.isValid, throneOf(kasimir.id).fate, throneOf(kasimir.id).vacant], [worth, false, "reigns", true], "Lösegeld");
  // ---------------------------------------------------------------------------------------------- ohne Spieler
  f = muster(dimension, "lord", ansgar, { x: at.x + 3.2, y: at.y, z: at.z + 0.5 }, {}, 90);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 22.5 });
  await wait(120);                                                         // (länger als sein Gedächtnis für den letzten Schlag eines Spielers)
  const beast = dimension.spawnEntity("minecraft:zombie", { x: at.x + 5, y: at.y, z: at.z + 0.5 });
  for (let i = 0; i < 40 && f.entity.isValid && !f.brain._dying; i++) {
    f.brain.interrupt(0);
    f.brain.lastGuard = f.brain.lastEvade = f.brain.tickCount;
    f.entity.applyDamage(1e6, { cause: "entityAttack", ...(beast.isValid ? { damagingEntity: beast } : {}) });
    await wait(12);
  }
  equal([!!f.brain._dying, f.brain.moveName()], [true, "faellt"], "Ansgar fällt");
  for (let i = 0; i < 120 && f.entity.isValid; i++) await wait(1);
  equal([f.entity.isValid, throneOf(ansgar.id).fate, throneOf(ansgar.id).plan, isLordless(ansgar.id)], [false, "dead", "heir", true], "er ist wirklich tot, ein Erbe wird kommen");
  if (beast.isValid) beast.remove();
}, { seconds: 240 });
