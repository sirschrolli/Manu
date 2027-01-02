// Die Herrscher der Reiche (war/reich/): Jede Attacke jeder Gestalt läuft zu Ende, trifft, wer davor steht, und verschont, wer weit weg ist; Schild und Parade, Taumeln, die zweite
// Phase, Leben und Rüstung wie in Java.
import { ItemStack, system } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { soundId } from "../core/sounds.js";
import { LORDS } from "../data/reiche.js";
import { fullLife, setShare, share, stats } from "../war/fighter.js";
import { outOfPlay } from "../war/sides.js";
import { bars } from "./lib/leiste.js";
import { levelOf, load, wrap } from "../war/reich/beings.js";
import * as names from "../war/reich/generated/names.js";
import { RulerAttacks, RulerLook } from "../war/reich/generated/rulers.js";
import { muster, vanish } from "../war/realm/warriors.js";
import { greatRealms, realmOf } from "../war/realm/realms.js";
import { probe } from "./lib/probe.js";
import { steel } from "./lib/boss.js";

/** Die vier großen Reiche und je ein kleineres für die vier Gestalten der übrigen. */
function realmsFor() {
  const found = new Map(greatRealms().map(realm => [realm.id, realm]));
  for (let i = 1; i < 60 && found.size < 8; i++) for (let j = -i; j <= i && found.size < 8; j++) {
    const realm = realmOf(`r_${i}_${j}`);
    if (!realm?.names) continue;
    const look = lookOf(realm);
    if (![...found.keys()].includes(look)) found.set(look, realm);
  }
  return [...found.values()];
}
const EPITHETS = { brute: "bold iron grim great red", fencer: "young splendid quiet fair proud", fox: "cunning black lame wise" };
const lookOf = realm => Object.keys(EPITHETS).find(look => EPITHETS[look].split(" ").includes(realm.names.epithet)) ?? "knight";

const taken = [];
afterDamage("Probe: Herrscher", hit => {
  if (hit.target.typeId === "minecraft:player") taken.push({ by: hit.attacker?.typeId, n: Math.round(hit.amount * 10) / 10 });
});

probe("Herrscher: Klänge", async ({ equal }) => {
  const missing = [...Object.values(names.SoundEvents), ...Object.values(names.ModSounds).map(get => get())].map(s => s.id).filter(id => !soundId(id));
  equal(missing, [], "Klänge, die es nicht gibt");
});

probe("Herrscher: Attacken", async ({ ok, equal, player, dimension, at, wait }) => {
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await player({ at: spot }), body = steel(me), level = levelOf(dimension);
  for (const realm of realmsFor()) {
    const f = muster(dimension, "lord", realm, { x: at.x + 3.2, y: at.y, z: at.z + 0.5 }, {}, 90), { brain, entity } = f, look = brain.look(), wrong = [], hits = {};
    const life = { barony: 1200, county: 1600, march: 1800, principality: 2000, duchy: 2400, kingdom: 3000 }[realm.kind] * 1.25 * (realm.strength === "stalwart" ? 1.25 : 1);
    equal(Math.round(fullLife(f)), Math.round(life), `${realm.id}: Leben`);
    equal([stats(f).armor, stats(f).tough, share(f)], [12, 4, 1], `${realm.id}: Rüstung und Anteil`);
    await wait(2);
    equal(entity.getProperty("kingdomsatwar:gestalt"), look.ordinal(), `${realm.id}: Gestalt`);
    for (const phase of [1, 2]) {
      brain.forcePhase(phase);
      for (const attack of RulerAttacks.of(look)) {
        if (!attack.in(phase)) continue;
        brain.interrupt(0);
        brain.setDeltaMovement(0, 0, 0);
        entity.teleport({ x: at.x + 0.5 + Math.min(2.4, brain.look().distance()), y: at.y, z: at.z + 0.5 });
        me.teleport(spot);
        body.heal();
        f.target = me;
        await wait(3);
        taken.length = 0;
        brain.setYRot(90);
        brain.start(level, attack);
        const name = attack.clip(), long = brain.move.length(), began = system.currentTick;
        for (let i = 0; i < Math.max(long, 70) + 4 && brain.plays(name); i++) {
          if (i % 3 === 0) body.heal(), me.teleport(spot);
          await wait(1);
        }
        const lasted = system.currentTick - began;
        if (brain.plays(name)) wrong.push(`${name} endet nicht`);
        if (lasted < long * 0.5 && !attack.follows().length) wrong.push(`${name}: ${lasted} statt ${long}`);
        hits[`${name}/${phase}`] = taken.map(t => t.n).join("+") || "-";
        brain.interrupt(0);
      }
    }
    equal(wrong.slice(0, 6), [], `${look.id()}: Attacken`);
    const missed = Object.entries(hits).filter(([, n]) => n === "-").map(([name]) => name);
    console.warn(`[KAW] ${look.id()} (${realm.kind}): ${Object.entries(hits).map(([k, v]) => `${k} ${v}`).join(", ")}`);
    ok(missed.length < Object.keys(hits).length * 0.4, `${look.id()}: trifft zu selten (${missed.length} von ${Object.keys(hits).length})`);
    vanish(f);
    await wait(5);
  }
  console.warn(`[KAW] Rechenzeit: ${(load.ms / load.ticks).toFixed(2)} ms je Tick, höchstens ${load.most} ms, ${(load.count / load.ticks).toFixed(1)} Denkende`);
}, { seconds: 900 });

probe("Herrscher: Kampf", async ({ ok, equal, player, dimension, at, wait }) => {
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await player({ at: spot }), body = steel(me);
  // (eine Brüstung aus Barrieren: Haralds Sturmlauf trüge ihn sonst manchmal über den Rand der Platte in die Tiefe)
  const [w, e, n, s] = [-15, 15, -15, 15];
  for (const [a, b] of [[[w, n], [e, n]], [[w, s], [e, s]], [[w, n], [w, s]], [[e, n], [e, s]]]) dimension.runCommand(`fill ${Math.floor(at.x) + a[0]} ${at.y} ${Math.floor(at.z) + a[1]} ${Math.floor(at.x) + b[0]} ${at.y + 7} ${Math.floor(at.z) + b[1]} barrier`);
  for (const realm of greatRealms()) {
    const f = muster(dimension, "lord", realm, { x: at.x + 9.5, y: at.y, z: at.z + 0.5 }, {}, 90), { brain } = f, seen = new Map();
    const lost = [];
    let last = -1, far = [];
    taken.length = 0;
    for (let i = 0; i < 500; i++) {
      if (i % 4 === 0) body.heal();
      if (i % 40 === 0) me.teleport(spot);
      if (brain.moveSequence() !== last) {
        last = brain.moveSequence();
        if (brain.moveName()) seen.set(brain.moveName(), (seen.get(brain.moveName()) ?? 0) + 1);
      }
      if (!f.target) lost.push(i);
      if (i % 10 === 0) far.push(brain.flat(wrap(me)));
      await wait(1);
    }
    ok(lost.length < 60, `${realm.id}: ohne Ziel in ${lost.length} Ticks (${lost.slice(0, 12)} … ${lost.slice(-3)}); lebt ${alive(me)}, zählt ${!outOfPlay(me)}`);
    ok(seen.size >= 4, `${realm.id}: zu wenig Abwechslung (${[...seen]})`);
    ok(bars(me)?.length, `${realm.id}: keine Leiste`);
    const mean = far.slice(12).reduce((a, b) => a + b, 0) / (far.length - 12);
    // (Haralds Schild stößt den Spieler oft weit fort: Der Schnitt sagt wenig, wohl aber, wie oft er nah bei ihm ist)
    const near = far.slice(12).filter(d => d < 5).length / (far.length - 12);
    // (Ansgar tänzelt viel; wer in 25 Sekunden ein Dutzend Mal trifft, hält sich nicht fern)
    ok((near > 0.25 || taken.length >= 12) && mean < 14, `${realm.id}: hält sich fern (${mean.toFixed(1)}, nah ${Math.round(near * 100)} %, ${taken.length} Treffer)`);
    console.warn(`[KAW] ${realm.id} in 25 s: ${[...seen].map(([k, n]) => `${k}×${n}`).join(", ")}; ${taken.length} Treffer, ${taken.reduce((a, t) => a + t.n, 0).toFixed(0)} Schaden, Abstand ${mean.toFixed(1)}`);
    // die zweite Phase
    setShare(f, 0.45);
    for (let i = 0; i < 200 && !brain.isBroken(); i++) i % 4 || body.heal(), await wait(1);
    await wait(2);                                                          // (eine Eigenschaft liest sich erst im nächsten Tick neu)
    equal([brain.phase(), f.entity.getProperty("kingdomsatwar:bruch"), stats(f).armor], [2, 1, 4], `${realm.id}: zweite Phase`);
    vanish(f);
    await wait(5);
  }
}, { seconds: 240 });

probe("Herrscher: Schild und Taumeln", async ({ ok, equal, player, dimension, at, wait }) => {
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await player({ at: spot }), body = steel(me), level = levelOf(dimension);
  const f = muster(dimension, "lord", greatRealms()[0], { x: at.x + 3, y: at.y, z: at.z + 0.5 }, {}, 90), { brain } = f, equip = me.getComponent("minecraft:equippable");
  equip.setEquipment("Offhand", new ItemStack("minecraft:shield"));
  const round = async (duck, name = "hieb") => {
    brain.interrupt(400);
    brain.poise = brain.look().poise();
    f.entity.teleport({ x: at.x + 2.8, y: at.y, z: at.z + 0.5 });
    me.isSneaking = false;
    me.teleport(spot, { rotation: { x: 0, y: -90 } });
    body.heal();
    await wait(12);
    f.target = me;
    brain.setYRot(90);
    taken.length = 0;
    const before = brain.poise;
    brain.start$2(level, name);
    const hit = Math.round(brain.move.at("hit")[0]);
    for (let i = 0; i < hit + 4; i++) {
      if (i === hit - duck) me.isSneaking = true;
      await wait(1);
    }
    const p = wrap(me), out = { hits: taken.map(t => t.n), lost: Math.round((before - brain.poise) * 10) / 10, plays: brain.moveName(), shield: me.getItemCooldown("shield"), duckt: me.isSneaking, deckt: p._covers(), hebt: p.isBlocking(), seit: p.getTicksUsingItem(), vorn: brain.facedBy(p), off: equip.getEquipment("Offhand")?.typeId };
    me.isSneaking = false;
    return out;
  };
  const open = await round(-99), held = await round(16), parry = await round(7);
  console.warn(`[KAW] ohne ${JSON.stringify(open)}, Schild ${JSON.stringify(held)}, Parade ${JSON.stringify(parry)}`);
  ok(open.hits.length === 1 && open.hits[0] > 0, "ohne Schild trifft er");
  ok(!held.hits.some(n => n > 0) && held.lost > 3, "der Schild hält ihn auf und kostet ihn Fassung");
  ok(!parry.hits.some(n => n > 0) && parry.lost > 30, "die Parade bricht seine Haltung");
  // genug Hiebe bringen ihn ins Taumeln
  brain.interrupt(400);
  let staggered = false;
  for (let i = 0; i < 60 && !staggered; i++) {
    brain.lastGuard = brain.lastEvade = brain.tickCount;
    f.entity.applyDamage(20, { cause: "entityAttack", damagingEntity: me });
    staggered = brain.isStaggered();
    await wait(6);
  }
  ok(staggered, `er taumelt nie (Fassung ${brain.poise})`);
  vanish(f);
  void LORDS, RulerLook;
}, { seconds: 90 });
