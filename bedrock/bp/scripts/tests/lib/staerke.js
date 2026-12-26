// Hiebe mit Stärke und Schwäche, wie Java sie rechnet: gemeinsame Handgriffe der kurzen (../staerke.js) und der langen Proben (../lang/staerke_alle.js).
import { EnchantmentTypes, ItemStack } from "@minecraft/server";
import { armored } from "../../boss/core/health.js";
import { allBosses, summonBoss } from "../../boss/core/index.js";
import { lifeOf } from "../../boss/core/mettle.js";
import { onDamage } from "../../core/damage.js";
import { BODIES } from "../../data/bosses.js";
import { stage } from "./boss.js";

/** Ein Diamantschwert schlägt in Bedrock mit 8 zu, an einem Boss zählt es wie in Java 7 (boss/core/swing.js). */
export const OWN = "kingdomsatwar:", SWORD = 8, BLADE = 7;
export const round = (n, k = 2) => Math.round(n * 10 ** k) / 10 ** k;
export const say = (...parts) => console.warn(`[KAW] STAERKE ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);

/** Je Ziel der letzte Hieb, wie er zählt (nach allen Zuschlägen des Angreifers, vor der Rüstung) … */
const blows = new Map();
export const lastBlow = id => blows.get(id);
onDamage("Probe Stärke", 159.4, hit => void (hit.attacker?.typeId === "minecraft:player" && blows.set(hit.target.id, { amount: hit.amount, health: hit.health })));

/** … und derselbe vor und nach der Rechnung mit Javas Schlagkraft. */
const scales = new Map();
export const lastScale = id => scales.get(id);
onDamage("Probe Schlagkraft davor", 209.55, hit => void (hit.attacker?.typeId === "minecraft:player" && scales.set(hit.target.id, { before: hit.amount })));
onDamage("Probe Schlagkraft danach", 209.65, hit => {
  const scale = scales.get(hit.target.id);
  if (scale) scale.after = hit.amount;
});

/** Stärke (über null) oder Schwäche (darunter) dieser Stufe; keine andere Wirkung bleibt. */
export function brew(me, level) {
  for (const { typeId } of me.getEffects()) if (!/health_boost|saturation/.test(typeId)) me.removeEffect(typeId);
  if (level) me.addEffect(level > 0 ? "strength" : "weakness", 24000, { amplifier: Math.abs(level) - 1, showParticles: false });
}
export const wield = (me, item, sharp) => {
  const stack = item && new ItemStack(item);
  if (sharp) stack.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get("sharpness"), level: sharp });
  me.getComponent("minecraft:equippable").setEquipment("Mainhand", stack);
};


/** Ein wirklicher Hieb nach dem anderen auf einen Eisengolem: jede Klinge (Gegenstand, Schärfe, Grundschaden) mit jeder Stufe. Was zählt und was ihm fehlt, muss Javas Zahl sein. */
export async function matrix({ equal, dimension, wait }, { me, act }, at, modes, blades, levels) {
  const got = {}, want = {};
  for (const mode of modes) {
    me.setGameMode(mode);
    for (const [item, sharp, base] of blades) {
      for (const level of levels) {
        brew(me, level);
        wield(me, item, sharp);
        const golem = dimension.spawnEntity("minecraft:iron_golem", { x: at.x, y: at.y, z: at.z }), life = golem.getComponent("minecraft:health");
        golem.addEffect("slowness", 2000, { amplifier: 200, showParticles: false });
        life.setCurrentValue(90);
        await wait(3);
        await act("lookAtEntity", golem.id);
        await act("attack", golem.id);
        await wait(3);
        const key = `${mode} ${item ? "Schwert" : "Faust"}${sharp ? " V" : ""} ${level}`, due = Math.max(0, base + (level > 0 ? 3 * level : 4 * level));
        // (was übrig ist, sagt das Leben – bei tödlichen Hieben der Schaden selbst; bei null meldet das Spiel gar nichts)
        got[key] = [round(lastBlow(golem.id)?.amount ?? 0), golem.isValid ? round(90 - life.currentValue) : 90];
        want[key] = [due, Math.min(90, due)];
        if (golem.isValid) golem.remove();
        await wait(8);
      }
    }
  }
  const wrong = Object.keys(want).filter(key => got[key].some((n, i) => Math.abs(n - want[key][i]) > 0.02)).map(key => `${key}: ${got[key]} statt ${want[key]}`);
  equal(wrong, [], `Hiebe mit Stärke und Schwäche (${Object.keys(want).length})`);
  say("Hiebe", got);
}
/** Was ein Script an `hurt` vorbei in seinem Namen austeilt, ist kein Hieb: Auch wer geschwächt ist und nichts in der Hand hat, fällt damit, wen er fällen soll. */
export async function byScript({ ok, dimension, wait }, { me }, at, levels) {
  for (const level of levels) {
    brew(me, level);
    wield(me, undefined);
    const golem = dimension.spawnEntity("minecraft:iron_golem", { x: at.x, y: at.y, z: at.z }), life = golem.getComponent("minecraft:health"), lost = [];
    await wait(3);
    const amounts = level < 0 ? [0.01, 5, 1e5] : [0.01, 1e5];                      // (mit Stärke könnte die Fünf auch ein Hieb sein)
    for (const amount of amounts) {
      const before = life.currentValue;
      golem.applyDamage(amount, { cause: "entityAttack", damagingEntity: me });
      lost.push(golem.isValid ? round(before - life.currentValue) : 1e5);
      await wait(12);
      if (!golem.isValid) break;
    }
    ok(lost[0] > 0 && (level > 0 || Math.abs(lost[1] - 5) < 0.02) && lost.at(-1) >= 90, `Schaden eines Scripts mit Wirkung ${level}: ${lost} statt ${amounts}`);
    if (golem.isValid) golem.remove();
  }
}

/** Wer in Java mehr als ein Leben hat: Anteile der weiteren (Annis zweite Gestalt, Ignatius' Wiedergeburt). Schrolli hat seine eigene Probe. */
const AGAIN = { anni_troll: [0.6], fire_mage: [0.3] };
/** Was sein eigener Schutz von jedem Hieb übrig lässt, wie in Java: Gorvans Steinhaut, und der Kopf des Weltenfressers ist weich. */
const SHARE = { earth_mage: 0.75, world_eater: 1.5 }, LOOSE = { world_eater: 2, anni_troll: 2 };
export const NAMES = Object.keys(BODIES).filter(name => name !== "schrolli");

/** Er steht und tut nichts, bis die Probe mit ihm fertig ist; Trefferzonen zählen hier nicht. (Anni zerspringt bei halber Kraft: Das muss sie zu Ende bringen.) */
export function quiet(boss) {
  if (boss.attack && !(boss.name === "anni_troll" && boss.phase > 1)) boss.endAttack();
  boss.idle = boss.data.hazard = boss.data.next = 1e6;
  boss.fury?.hold(1e6);
  boss.body = { ...boss.body, zones: boss.body.zones?.map(zone => ({ ...zone, factor: 1 })) };
  if (!boss.scene) boss.def = { ...boss.def, move: b => b.stop() };
}

export async function trialOf(t, name, lane, wrong, lines) {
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
    for (let i = 0; i < 6 && !(Math.abs((got ?? -1) - due) < Math.max(0.12, due * 0.03)); i++) got = await strike();          // (im Aufbäumen, am Schild und in Isoldes Eis prallt ein Hieb ab, auch zum Teil)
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
export const lanes = async (t, mode, from) => {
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

/** So viele Schläge mit Stärke `level` hält Schrolli je Gestalt aus. `only`: nach so vielen Gestalten ist Schluss; `from`: mit diesem Anteil seines Lebens beginnt die Probe. */
export async function schrolliForms(t, mode, level, x, { only = 3, from = 1 } = {}) {
  const place = await stage(t.dimension, { x, size: 24 }), { at } = place, { me, act } = await t.player({ name: `Stark${x}`, at: { x: at.x + 3, y: at.y, z: at.z } });
  me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
  wield(me, "minecraft:diamond_sword");
  const boss = summonBoss(`${OWN}schrolli`, t.dimension, at, { home: at, awaken: true }), forms = [];
  for (let i = 0; i < 200 && !boss.fighting; i++) await t.wait(5);
  me.setGameMode(mode);
  if (from < 1) boss.health.setCurrentValue(boss.health.effectiveMax * from);
  await t.wait(2);
  let hits = 0;
  for (let i = 0; i < 900 && forms.length < only && boss.valid && boss.state !== "dying"; i++) {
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
  if (forms.length < only) forms.push(hits);
  if (boss.valid) boss.leave();
  place.clean();
  return forms;
}
/** So viele Schläge sind es in Java: Kein Treffer zählt mehr als ein Zwanzigstel, und davon hält seine Rüstung noch etwas ab. */
export const schrolliDue = () => Math.ceil(6400 / armored(160, BODIES.schrolli.armor, BODIES.schrolli.toughness));

/** Der Takt: Wer alle zehn Ticks zuschlägt, trifft an einem Boss wie in Java schwächer, als wer seine Waffe ausholen lässt – gemessen an den Treffern, nicht an den Klicks. */
export async function rhythm(t, { me, act }, at, weapons, gaps) {
  const { armor, toughness } = BODIES.gorrak, boss = summonBoss(`${OWN}gorrak`, t.dimension, at, { home: at, awaken: true }), got = {}, want = {};
  for (let i = 0; i < 100 && !boss.fighting; i++) await t.wait(4);
  for (const [item, java, here, ticks] of weapons) {
    wield(me, item);
    for (const gap of gaps) {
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
}
