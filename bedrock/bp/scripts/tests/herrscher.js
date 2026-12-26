// Die Leiste des Herrschers: Sie erscheint, sobald er kämpft, trägt Wappen und Namen seines Reichs, zeigt den Heiltrank und vergeht mit ihm.
import { BARS } from "../data/bars.js";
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
