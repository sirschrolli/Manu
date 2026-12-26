// Stärke und Schwäche wie in Java (core/window.js) und das Leben vor einem ungeheuren Treffer (core/damage.js): Mit /effect strength 255 fiel jede Gestalt von Schrolli auf einen Schlag, denn
// Bedrock nimmt je Stufe mal 1,3 (10^30). Geprüft wird jeder Boss mit wirklichen Hieben, ohne Stärke, mit Stärke 10 und 256, im Überleben und im Kreativmodus: so viele Schläge wie in Java.
import { EnchantmentTypes, ItemStack } from "@minecraft/server";
import { armored } from "../boss/core/health.js";
import { allBosses, summonBoss } from "../boss/core/index.js";
import { lifeOf } from "../boss/core/mettle.js";
import { on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { BODIES } from "../data/bosses.js";
import { realmOf } from "../war/realm/realms.js";
import { muster } from "../war/realm/warriors.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

/** Ein Diamantschwert schlägt in Bedrock mit 8 zu, an einem Boss zählt es wie in Java 7 (boss/core/swing.js). */
const OWN = "kingdomsatwar:", SWORD = 8, BLADE = 7;
const round = (n, k = 2) => Math.round(n * 10 ** k) / 10 ** k;
const say = (...parts) => console.warn(`[KAW] STAERKE ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);

/** Der letzte Hieb, wie er zählt (nach allen Zuschlägen des Angreifers, vor der Rüstung), und wer ihn einsteckte. */
let struck;
onDamage("Probe Stärke", 159.4, hit => void (hit.attacker?.typeId === "minecraft:player" && (struck = { id: hit.target.id, amount: hit.amount, health: hit.health })));

/** Derselbe Hieb vor und nach der Rechnung mit Javas Schlagkraft */
let scale;
onDamage("Probe Schlagkraft davor", 209.55, hit => void (hit.attacker?.typeId === "minecraft:player" && (scale = { id: hit.target.id, before: hit.amount })));
onDamage("Probe Schlagkraft danach", 209.65, hit => void (scale?.id === hit.target.id && (scale.after = hit.amount)));

/** Stärke (über null) oder Schwäche (darunter) dieser Stufe; keine andere Wirkung bleibt. */
function brew(me, level) {
  for (const { typeId } of me.getEffects()) if (!/health_boost|saturation/.test(typeId)) me.removeEffect(typeId);
  if (level) me.addEffect(level > 0 ? "strength" : "weakness", 24000, { amplifier: Math.abs(level) - 1, showParticles: false });
}
const wield = (me, item, sharp) => {
  const stack = item && new ItemStack(item);
  if (sharp) stack.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get("sharpness"), level: sharp });
  me.getComponent("minecraft:equippable").setEquipment("Mainhand", stack);
};

probe("staerke_hiebe", async ({ equal, ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 300, size: 24 }), { at } = place, { me, act } = await player({ at: { x: at.x + 2, y: at.y, z: at.z } }), got = {}, want = {};
  for (const mode of ["Survival", "Creative"]) {
    me.setGameMode(mode);
    for (const [item, sharp, base] of [[undefined, 0, 1], ["minecraft:diamond_sword", 0, SWORD], ["minecraft:diamond_sword", 5, SWORD + 6]]) {
      for (const level of [0, 1, 2, 10, 256, -1, -2, -10]) {
        brew(me, level);
        wield(me, item, sharp);
        const golem = dimension.spawnEntity("minecraft:iron_golem", { x: at.x, y: at.y, z: at.z }), life = golem.getComponent("minecraft:health");
        golem.addEffect("slowness", 2000, { amplifier: 200, showParticles: false });
        life.setCurrentValue(90);
        await wait(3);
        struck = undefined;
        await act("lookAtEntity", golem.id);
        await act("attack", golem.id);
        await wait(3);
        const key = `${mode} ${item ? "Schwert" : "Faust"}${sharp ? " V" : ""} ${level}`, due = Math.max(0, base + (level > 0 ? 3 * level : 4 * level));
        // (was übrig ist, sagt das Leben – bei tödlichen Hieben der Schaden selbst; bei null meldet das Spiel gar nichts)
        got[key] = [round(struck?.amount ?? 0), golem.isValid ? round(90 - life.currentValue) : 90];
        want[key] = [due, Math.min(90, due)];
        if (golem.isValid) golem.remove();
        await wait(8);
      }
    }
  }
  const wrong = Object.keys(want).filter(key => got[key].some((n, i) => Math.abs(n - want[key][i]) > 0.02)).map(key => `${key}: ${got[key]} statt ${want[key]}`);
  equal(wrong, [], `Hiebe mit Stärke und Schwäche (${Object.keys(want).length})`);
  say("Hiebe", got);
  // … auch gegen einen Spieler in Rüstung: Schwert mit Stärke II trifft wie in Java mit 14, davon kommt durch Eisen etwas mehr als ein Drittel
  const { me: foe } = await player({ name: "Gegner", at: { x: at.x + 1, y: at.y, z: at.z + 2 } }), body = foe.getComponent("minecraft:health");
  me.setGameMode("Survival");
  brew(me, 2);
  wield(me, "minecraft:diamond_sword");
  for (const [slot, piece] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) foe.getComponent("minecraft:equippable").setEquipment(slot, new ItemStack(`minecraft:iron_${piece}`));
  await wait(110);
  const before = body.currentValue;
  await act("lookAtEntity", foe.id);
  await act("attack", foe.id);
  await wait(3);
  const lost = round(before - body.currentValue), due = round(14 * (1 - Math.max(3, 15 - 4 * 14 / 8) / 25));
  ok(Math.abs(lost - due) < 0.05, `Spieler in Eisen, Stärke II: ${lost} statt ${due}`);
  // Im Flug (Kreativmodus) ist kein Hieb ein Sprungschlag, auch nicht beim Sinken
  me.setGameMode("Creative");
  brew(me, 0);
  await act("fly", true);
  me.teleport({ x: at.x + 2, y: at.y + 4, z: at.z });
  const golem = dimension.spawnEntity("minecraft:iron_golem", { x: at.x, y: at.y + 2, z: at.z });
  await wait(6);
  struck = undefined;
  await act("lookAtEntity", golem.id);
  await act("attack", golem.id);
  await wait(3);
  say("im Flug", struck?.amount, "fliegt", me.isFlying);
  ok(struck && Math.abs(struck.amount - SWORD) < 0.02, `Hieb im Flug: ${struck?.amount} statt ${SWORD}`);
  await act("fly", false);
  place.clean();
}, { seconds: 240 });

// ------------------------------------------------------------------------------------------------------------ Jeder Boss
/** Wer in Java mehr als ein Leben hat: Anteile der weiteren (Annis zweite Gestalt, Ignatius' Wiedergeburt). Schrolli hat seine eigene Probe. */
const AGAIN = { anni_troll: [0.6], fire_mage: [0.3] };
/** Was sein eigener Schutz von jedem Hieb übrig lässt, wie in Java: Gorvans Steinhaut, und der Kopf des Weltenfressers ist weich. */
const SHARE = { earth_mage: 0.75, world_eater: 1.5 }, LOOSE = { world_eater: 2, anni_troll: 2 };
const NAMES = Object.keys(BODIES).filter(name => name !== "schrolli");

/** Er steht und tut nichts, bis die Probe mit ihm fertig ist; Trefferzonen zählen hier nicht. (Anni zerspringt bei halber Kraft: Das muss sie zu Ende bringen.) */
function quiet(boss) {
  if (boss.attack && !(boss.name === "anni_troll" && boss.phase > 1)) boss.endAttack();
  boss.idle = boss.data.hazard = boss.data.next = 1e6;
  boss.fury?.hold(1e6);
  boss.body = { ...boss.body, zones: boss.body.zones?.map(zone => ({ ...zone, factor: 1 })) };
  if (!boss.scene) boss.def = { ...boss.def, move: b => b.stop() };
}

async function trialOf(t, name, lane, wrong, lines) {
  const { at, me, act } = lane, body = me.getComponent("minecraft:health"), boss = summonBoss(OWN + name, t.dimension, at, { home: at, awaken: true });
  if (!boss) return void wrong.push(`${name}: erscheint nicht`);
  for (let i = 0; i < 160 && !boss.fighting; i++) await t.wait(4);
  if (!boss.fighting) return void wrong.push(`${name}: erwacht nicht (${boss.state})`);
  const { armor, toughness } = BODIES[name], { cap } = boss.def, whole = boss.def.health ?? boss.body.health, life = lifeOf(boss, 1);
  const lands = raw => armored((cap ? Math.min(raw, whole * cap) : raw) * (SHARE[name] ?? 1), armor, toughness);
  const strike = async () => {
    quiet(boss);
    body.resetToMaxValue();
    me.extinguishFire(false);
    const { x, y, z } = boss.pos;
    me.teleport({ x: x + 2.5, y, z: z + 1 }, { facingLocation: { x, y: y + 1, z } });
    if (!boss.valid) return undefined;
    const before = boss.health.currentValue;
    await act("attack", boss.entity.id);
    await t.wait(13);                                                               // (voll ausgeholt: Wer eher zuschlägt, trifft an einem Boss schwächer, siehe staerke_takt)
    return boss.valid && !boss.scene && boss.state !== "dying" ? (before - boss.health.currentValue) * boss.tough : undefined;
  };
  const marks = [];
  for (const level of [0, 10]) {
    brew(me, level);
    boss.health.resetToMaxValue();
    let got;
    const due = lands(BLADE + 3 * level);
    for (let i = 0; i < 6 && !(got > due * 0.9); i++) got = await strike();          // (im Aufbäumen, am Schild und in Isoldes Eis prallt ein Hieb ab)
    marks.push(`${round(got ?? -1, 1)} (${round(due, 1)})`);
    if (!(Math.abs((got ?? -1) - due) < Math.max(0.12, due * 0.03))) wrong.push(`${name}, Stärke ${level}: ein Hieb nimmt ${round(got ?? -1)} statt ${round(due)}`);
  }
  // … und mit Stärke 256, bis er fällt
  let hits = 0, phases = [boss.phase];
  boss.health.resetToMaxValue();
  for (let i = 0; i < 200 && hits < 20 && boss.valid && boss.state !== "dying"; i++) {
    brew(me, 256);
    if (boss.scene || boss.transition > 0 || boss.shielded) {
      await t.wait(5);
      continue;
    }
    const got = await strike();
    if (got === undefined || got > 0.05) hits++;                                    // (was abprallt, zählt nicht: Anni steht siebzig Ticks lang als Fehlermeldung da)
    if (boss.phase !== phases.at(-1)) phases.push(boss.phase);
  }
  const due = [1, ...(AGAIN[name] ?? [])].reduce((sum, share) => sum + Math.ceil(share * life / lands(BLADE + 768) - 1e-6), 0);
  lines.push(`${name} ${marks.join(" ")} ${hits}/${due}${phases.length > 1 ? ` Phasen ${phases.join(">")}` : ""}`);
  // (der Rachen des Weltenfressers ist nur weich, solange er offen steht, und Annis zweite Fassung nimmt 85 von hundert)
  if (Math.abs(hits - due) > (LOOSE[name] ?? 0)) wrong.push(`${name}, Stärke 256: ${hits} Schläge statt ${due}`);
  for (let i = 0; i < 80 && boss.valid && !boss.gone; i++) await t.wait(5);
  if (boss.valid && !boss.gone) {
    wrong.push(`${name}: stirbt nicht zu Ende (${boss.state})`);
    boss.leave();
  }
  await t.wait(5);
}

/** Acht Bosse nebeneinander, jeder auf seinem Platz. */
const lanes = async (t, mode, from) => {
  const wrong = [], lines = [], queue = [...NAMES], free = [];
  for (let i = 0; i < 8; i++) {
    const x = from + 220 * i, place = await stage(t.dimension, { x, size: 24 }), { me, act } = await t.player({ name: `Hieb${x}`, at: { x: place.at.x + 3, y: place.at.y, z: place.at.z } });
    me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
    wield(me, "minecraft:diamond_sword");
    free.push({ ...place, me, act });
  }
  await Promise.all(free.map(async lane => {
    for (let name = queue.shift(); name; name = queue.shift()) {
      lane.me.setGameMode("Survival");
      const task = trialOf(t, name, lane, wrong, lines);
      if (mode === "Creative") {
        // erwacht ist er vor einem Spieler im Überleben; dann schlägt derselbe im Kreativmodus zu
        for (let i = 0; i < 160 && !allBosses().some(b => b.name === name && b.fighting); i++) await t.wait(4);
        lane.me.setGameMode("Creative");
      }
      await task;
    }
    lane.clean();
  }));
  say(mode, `${lines.length} Bosse, je Hieb ohne Stärke und mit Stärke 10 (Java), Schläge mit Stärke 256 (Java)`, lines);
  return wrong;
};
probe("staerke_bosse", async t => t.equal(await lanes(t, "Survival", 1000), [], "alle Bosse im Überleben"), { seconds: 900 });

// Der Takt: Wer alle zehn Ticks zuschlägt, trifft an einem Boss wie in Java schwächer, als wer sein Schwert ausholen lässt – gemessen an den Treffern, nicht an den Klicks
probe("staerke_takt", async t => {
  const place = await stage(t.dimension, { x: 700, size: 24 }), { at } = place, { me, act } = await t.player({ at: { x: at.x + 3, y: at.y, z: at.z } }), { armor, toughness } = BODIES.gorrak;
  me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
  const boss = summonBoss(`${OWN}gorrak`, t.dimension, at, { home: at, awaken: true }), got = {}, want = {};
  for (let i = 0; i < 100 && !boss.fighting; i++) await t.wait(4);
  for (const [item, java, here, ticks] of [["minecraft:diamond_sword", 7, 8, 12.5], ["minecraft:diamond_axe", 9, 7, 20], ["kingdomsatwar:creator_scepter", 22, 23, 12.5]]) {
    wield(me, item);
    for (const gap of [10, 12, 15, 25]) {
      let last = 0;
      for (let k = 0; k < 3; k++) {
        quiet(boss);
        boss.health.resetToMaxValue();
        me.teleport({ x: boss.pos.x + 2.5, y: boss.pos.y, z: boss.pos.z }, { facingLocation: boss.center });
        const before = boss.health.currentValue;
        act("attack", boss.entity.id);
        await t.wait(4);
        last = (before - boss.health.currentValue) * boss.tough;
        await t.wait(gap - 4);
      }
      got[`${item} ${gap}`] = round(last);
      want[`${item} ${gap}`] = round(armored(here * Math.min(1, java / here) * Math.max(0.55, Math.min(1, 0.2 + 0.8 * ((gap + 0.5) / ticks) ** 2)), armor, toughness));
      await t.wait(20);
    }
  }
  say("Takt", got, want);
  t.equal(Object.keys(want).filter(key => Math.abs(got[key] - want[key]) > want[key] * 0.12).map(key => `${key}: ${got[key]} statt ${want[key]}`), [], "Hiebe je nach Takt");
  boss.leave();
  // … auch am Wilden Jäger und am Herrscher eines Reichs, die nicht über das Bossgerüst laufen – aber nicht an gewöhnlichen Gegnern
  wield(me, "minecraft:diamond_sword");
  const shares = {};
  for (const [name, spawn, due] of [
    ["Jäger", () => t.dimension.spawnEntity(`${OWN}wild_huntsman`, { x: at.x, y: at.y, z: at.z }), 7 / 8],
    ["Herrscher", () => muster(t.dimension, "lord", realmOf("eisenmark"), { x: at.x, y: at.y, z: at.z })?.entity, 7 / 8],
    ["Eisengolem", () => t.dimension.spawnEntity("minecraft:iron_golem", at), 1],
  ]) {
    const foe = spawn();
    if (!t.ok(foe?.isValid, `${name} erscheint nicht`)) continue;
    foe.addEffect("slowness", 2000, { amplifier: 200, showParticles: false });
    await t.wait(20);
    for (let i = 0; i < 5 && !(name in shares) && foe.isValid; i++) {
      me.teleport({ x: foe.location.x + 1.8, y: foe.location.y, z: foe.location.z }, { facingLocation: foe.getHeadLocation() });
      scale = undefined;
      await act("lookAtEntity", foe.id);
      await act("attack", foe.id);
      await t.wait(14);
      if (scale?.id === foe.id) shares[name] = round(scale.after / scale.before, 3);
    }
    t.equal(shares[name], round(due, 3), `${name}: Anteil eines vollen Hiebs`);
    if (foe.isValid) foe.remove();
  }
  place.clean();
}, { seconds: 120 });

// ------------------------------------------------------------------------------------------------------------ Schrolli
const fallen = [];
on("boss_defeated", ({ id }) => fallen.push(id));
probe("staerke_schrolli", async t => {
  const { armor, toughness } = BODIES.schrolli, due = Math.ceil(6400 / armored(160, armor, toughness));
  await Promise.all([["Survival", 256, 3200], ["Creative", 256, 3500]].map(async ([mode, level, x]) => {
    const place = await stage(t.dimension, { x, size: 24 }), { at } = place, { me, act } = await t.player({ name: `Stark${x}`, at: { x: at.x + 3, y: at.y, z: at.z } });
    me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
    wield(me, "minecraft:diamond_sword");
    const boss = summonBoss(`${OWN}schrolli`, t.dimension, at, { home: at, awaken: true }), forms = [];
    for (let i = 0; i < 200 && !boss.fighting; i++) await t.wait(5);
    me.setGameMode(mode);
    let hits = 0;
    for (let i = 0; i < 900 && boss.valid && boss.state !== "dying"; i++) {
      if (boss.scene || boss.transition > 0) {
        if (hits) forms.push(hits);
        hits = 0;
        await t.wait(10);
        continue;
      }
      quiet(boss);
      brew(me, level);
      me.getComponent("minecraft:health").resetToMaxValue();
      me.teleport({ x: boss.pos.x + 2.5, y: boss.pos.y, z: boss.pos.z + 1 }, { facingLocation: boss.center });
      const before = boss.health.currentValue;
      await act("attack", boss.entity.id);
      await t.wait(9);
      if (!boss.valid || boss.scene || boss.state === "dying" || boss.health.currentValue < before - 0.01) hits++;
    }
    forms.push(hits);
    say(`Schrolli, ${mode}, Stärke ${level}: Schläge je Gestalt`, forms, `(Java ${due})`);
    // (auf einen Schlag genau, denn einer kann an der Parade abprallen. Wer im Kreativmodus zuschlägt, ist wie in Java kein Gegner: Er erholt sich dabei und hält noch länger aus)
    if (mode === "Survival") t.ok(forms.length === 3 && forms.every(n => Math.abs(n - due) <= 1), `Schrolli, ${mode}, Stärke ${level}: ${forms} Schläge je Gestalt statt ${due}`);
    else t.ok(forms[0] >= due - 1 && forms.length > 1, `Schrolli, ${mode}, Stärke ${level}: ${forms} Schläge je Gestalt, mindestens ${due}`);
    if (boss.valid) boss.leave();
    place.clean();
  }));
  // /kill fällt ihn wie in Java sofort und ganz, ohne Verwandlung
  const place = await stage(t.dimension, { x: 3800, size: 24 }), { at } = place;
  await t.player({ name: "Zeuge", at: { x: at.x + 4, y: at.y, z: at.z } });
  for (const name of ["schrolli", "anni_troll", "fire_mage", "nature_dragon_boss"]) {
    const boss = summonBoss(OWN + name, t.dimension, at, { home: at, awaken: true });
    for (let i = 0; i < 200 && !boss.fighting; i++) await t.wait(5);
    fallen.length = 0;
    boss.entity.runCommand("kill @s");
    let ticks = 0;
    for (; ticks < 600 && (boss.valid || allBosses().includes(boss)); ticks += 5) await t.wait(5);
    say(`/kill ${name}: fort nach ${ticks} Ticks, Zustand ${boss.state}, Sieg gemeldet ${fallen.length}`);
    t.ok(!boss.valid && !allBosses().includes(boss), `/kill ${name}: steht noch (${boss.state})`);
    if (boss.valid) boss.leave();
  }
  place.clean();
}, { seconds: 600 });
