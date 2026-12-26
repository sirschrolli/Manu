// Die Leiste des Herrschers: Sie erscheint, sobald er kämpft, trägt Wappen und Namen seines Reichs, zeigt den Heiltrank und vergeht mit ihm. Und sein Zorn: die beiden
// Zornangriffe der Reihe nach, ab halber Kraft der Ausbruch und das Letzte Gefecht, vor dem nur Deckung schützt.
import { system } from "@minecraft/server";
import { BARS } from "../data/bars.js";
import { afterDamage } from "../core/damage.js";
import { watchTexts } from "../core/text.js";
import { setShare, stats } from "../war/fighter.js";
import { message } from "../boss/core/gauge.js";
import { muster, vanish } from "../war/realm/warriors.js";
import { greatRealms, realmOf } from "../war/realm/realms.js";
import { probe } from "./lib/probe.js";
import { bars, decode } from "./lib/leiste.js";
import { steel } from "./lib/boss.js";

/** Irgendein kleineres Reich dieser Welt. */
function small() {
  for (let i = 1; i < 40; i++) for (let j = -i; j <= i; j++) {
    const realm = realmOf(`r_${i}_${j}`);
    if (realm?.names) return realm;
  }
}

probe("herrscher", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), body = steel(me);
  // (sein Schwert fällt einen Ungerüsteten mit einem Hieb und wirft ihn weit)
  const stay = () => (body.heal(), me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }));
  for (const realm of [greatRealms()[0], small()]) {
    stay();
    if (!ok(realm, "kein Reich gefunden")) continue;
    const lord = muster(dimension, "lord", realm, { x: at.x + 5.5, y: at.y, z: at.z + 0.5 }, {}, 90), { entity } = lord, life = entity.getComponent("minecraft:health");
    // er steht im Niemandsland: Jeder Fremde ist ihm ein Feind
    let seen;
    for (let i = 0; i < 60 && !(seen = bars(me)?.[0]); i++) await wait(3);
    const bar = realm.names ? realm.design : realm.id;
    equal(seen?.bar, bar, `${realm.id}: keine Leiste (Ziel ${lord.target?.typeId}, Leben ${me.getComponent("minecraft:health").currentValue}, dort ${JSON.stringify(me.location)})`);
    if (!seen) {
      vanish(lord);
      continue;
    }
    ok(BARS[bar] && !BARS[bar].free === !realm.names, `${bar}: Name gemalt?`);
    const name = decode(message(me)).name;
    ok(realm.names ? name.includes(realm.names.first) && !/undefined|^ | $/.test(name) && name.length < 40 : name === "", `${realm.id}: Name „${name}“`);
    if (realm.names) console.warn(`[KAW] Herrscher: ${bar} „${name}“`);
    for (let i = 0; i < 10; i++) stay(), await wait(5);
    if (!ok(bars(me)?.[0]?.jetzt === 1000, `keine volle Leiste (${JSON.stringify(bars(me)?.[0])}, Ziel ${lord.target?.typeId})`)) continue;
    // in höchster Not der Trank: Leben steigt, die Flamme brennt
    entity.applyDamage(life.effectiveMax * 0.68, { cause: "entityAttack", damagingEntity: me });
    for (let i = 0; i < 14 && !lord.drank && entity.isValid; i++) entity.applyDamage(12, { cause: "magic", damagingEntity: me }), stay(), await wait(11);
    for (let i = 0; i < 6; i++) stay(), await wait(5);
    const now = bars(me)?.[0];
    ok(now && now.zorn === "x" && now.jetzt > 300, `Heiltrank nicht zu sehen (${JSON.stringify(now)}, Leben ${life.currentValue.toFixed(0)} von ${life.effectiveMax})`);
    stay();
    entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
    let empty = false;
    for (let i = 0; i < 100 && bars(me)?.length; i++) empty ||= bars(me)[0].jetzt < 60, await wait(1);
    ok(empty && !bars(me)?.length, `sie läuft nicht leer (${JSON.stringify(bars(me)?.[0])})`);
    await wait(30);
  }
  equal(message(me), "", "danach steht nichts mehr da");
}, { seconds: 90 });

probe("Herrscher: Zorn", async ({ ok, equal, player, dimension, at, wait }) => {
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await player({ at: spot }), body = steel(me);
  const lord = muster(dimension, "lord", greatRealms()[0], { x: at.x + 8.5, y: at.y, z: at.z + 0.5 }, {}, 90), { entity, fury } = lord;
  if (!ok(!!fury, "Er hat keinen Zorn")) return;
  const told = [], hits = [];
  watchTexts((who, kind, text) => who.id === me.id && JSON.stringify(text).includes("fury.kingdomsatwar") && told.push(JSON.stringify(text)));
  afterDamage("Probe: Zorn des Herrschers", hit => hit.target.id === me.id && hit.attacker?.id === entity.id && hits.push(Math.round(hit.amount * 10) / 10));
  let round = 0, weak = false;
  /** Er steht acht Blöcke weg und schlägt nicht zu: Was jetzt trifft, ist sein Zorn. */
  const hold = async ticks => {
    for (let i = 0; i < ticks && entity.isValid; i += 2) {
      Object.assign(lord, { cool: system.currentTick + 200, target: me });
      entity.teleport({ x: at.x + 8.5, y: at.y, z: at.z + 0.5 });
      weak ||= !!me.getEffect("weakness");
      if (round++ % 5 === 0) body.heal(), me.teleport(spot);
      await wait(2);
    }
  };
  const during = async name => {
    for (let i = 0; i < 60 && fury.current !== name; i++) await hold(2);
    const began = fury.current;
    hits.length = 0;
    for (let i = 0; i < 80 && fury.current === name; i++) await hold(2);
    return [began, hits.length];
  };
  await hold(190);
  equal([fury.current, told.length], [undefined, 0], "die ersten zehn Sekunden kämpft er ohne");
  const waves = await during("waves");
  ok(waves[0] === "waves" && waves[1] >= 1 && waves[1] <= 3, `Kriegswellen: ${waves}`);
  ok(weak, "Stahl schwächt");
  fury.cooldown = 1;
  const lanes = await during("lines");
  equal(lanes, ["lines", 1], "Klingenbahnen treffen jeden einmal");
  ok(told.some(text => text.includes("waves.steel")) && told.some(text => text.includes("lines.steel")), `angesagt: ${told}`);

  // ab halber Kraft
  const calm = stats(lord).attack;
  hits.length = 0;
  setShare(lord, 0.45);
  await hold(12);
  ok(fury.enraged && told.some(text => text.includes("fury.kingdomsatwar.enraged")), "er gerät in Zorn");
  equal([Math.round(stats(lord).attack / calm * 100), lord.haste], [112, 1.12], "härter und schneller");
  equal(hits.length, 1, "der Ausbruch trifft, wer nah steht");

  // das Letzte Gefecht: hinter einer Mauer geschieht nichts
  const wall = [-1, 0, 1].flatMap(z => [0, 1, 2].map(y => ({ x: at.x + 2, y: at.y + y, z: at.z + z })));
  for (const block of wall) dimension.setBlockType(block, "minecraft:stone");
  Object.assign(fury, { nova: 0, cooldown: 1 });
  equal(await during("nova_"), ["nova_", 0], "Deckung hält das Letzte Gefecht auf");
  for (const block of wall) dimension.setBlockType(block, "minecraft:air");
  ok(fury.nova > 500, `danach ruht es lange (${fury.nova})`);
  const before = fury.nova;
  fury.start("waves");
  await hold(20);
  ok(fury.nova <= before - 18, `die Pause läuft auch während der Kriegswellen (${before} -> ${fury.nova})`);
  Object.assign(fury, { nova: 0, cooldown: 1, current: undefined });
  equal(await during("nova_"), ["nova_", 1], "ohne Deckung trifft es");

  // der Kampf ist vorbei, er hat sich erholt: Der Zorn verraucht
  watchTexts(undefined);
  setShare(lord, 1);
  me.teleport({ x: at.x + 0.5, y: at.y + 60, z: at.z + 0.5 });
  me.setGameMode("Creative");
  for (let i = 0; i < 70; i++) lord.target = undefined, await wait(2);
  equal([fury.enraged, lord.haste], [false, 1], "der Zorn verraucht");
  vanish(lord);
}, { seconds: 60 });
