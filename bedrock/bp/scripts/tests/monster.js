// Proben für die Monster: Jede Kunst wird einmal ausgelöst – sie muss treffen, wenn man stehen bleibt, und danebengehen, wenn man ausweicht.
import { BlockVolume, world } from "@minecraft/server";
import { afterDamage, onDamage } from "../core/damage.js";
import { bloodMoonDay, day } from "../events/clock.js";
import { ENEMIES } from "../data/combat.js";
import { ARTS, fightOf } from "../mobs/fight.js";
import { isArtArrow } from "../mobs/shots.js";
import { dealing, might } from "../mobs/strike.js";
import { probe } from "./lib/probe.js";

const HARD = 1.5;
const DIFFICULTY = 1.5;
/**
 * Kunst -> [Wesen, Abstand, Schaden vor Härte (Vielfaches des eigenen Hiebs, feste Zahl als { fix }, { from, to } bei Zufall, 0: keiner),
 * { step: so weit weicht man zurück, side: oder zur Seite, jump: oder man springt, when: Tick der Ausführung, ab dem man geht (oder eine Bedingung; sonst am Ende
 *   der Vorwarnung; 999: nie) }]
 */
const CASES = {
  LUNGE: ["zombie", 5, 1.15], SLAM: ["zombie", 2, 1.35], GRAB: ["zombie", 1.6, { fix: 1.5 }], THROW: ["zombie", 7, { fix: 4 }, { when: 1 }], ROAR: ["vindicator", 6, 0], TRIP: ["zombie", 2, 0.7],
  LEECH: ["zombie", 1.8, 1], DISARM: ["zombie", 1.8, 0.8], SWEEP: ["vindicator", 2, 0.95], CHARGE: ["vindicator", 8, 1.4, { side: -2, when: 8 }], SUNDER: ["vindicator", 2, 1.25], BACKHAND: ["vindicator", 2, 1],
  GUARD: ["vindicator", 2.5, 0], VOLLEY: ["skeleton", 9, { fix: 4 }, { when: 999 }], AIMED: ["skeleton", 10, { from: 12, to: 19 }, { side: -2 }], BACKSTEP: ["skeleton", 3, { fix: 4 }, { when: 999 }], BASH: ["skeleton", 1.8, 0.8],
  SPEAR: ["skeleton", 15, { fix: 5.58 }, { side: -2, when: 0 }], SPIT: ["spider", 7, { fix: 2 }, { when: 1 }], BITE: ["spider", 1.9, 1], SKITTER: ["spider", 1.8, 0.9, { when: 5 }], FEINT: ["creeper", 4, 0],
  SPORES: ["creeper", 3, 1, { step: 8 }], BARRAGE: ["witch", 7, 0], CURSE: ["witch", 7, { fix: 3 }, { when: 4 }], BLINK: ["witch", 4, 0], LIGHTNING: ["witch", 8, { fix: 4.5 }, { when: 16 }],
  NET: ["pillager", 7, { fix: 2 }, { when: 1 }], FANGS: ["evocation_illager", 7, { fix: 6 }], SHARDS: ["enderman", 7, { fix: 2.5 }, { when: 1 }], AMBUSH: ["enderman", 6, 1.25, { step: -4, when: 1 }], HEADBUTT: ["hoglin", 4, 1.1],
  QUAKE: ["hoglin", 6, 1], FIRE_RING: ["blaze", 4, { fix: 4 }, { jump: true, when: (f, me) => { const { START, GROWTH } = f.art.num; return f.a && START + GROWTH * (f.t + 4) > Math.hypot(me.location.x - f.a.x, me.location.z - f.a.z); } }], PILLAR: ["blaze", 7, { fix: 5 }, { when: 4 }], SCREECH: ["phantom", 6, 0], SMOKE: ["ghast", 7, 0], BURST: ["slime", 5, 1.25, { when: 14 }],
  CIRCLE: ["kingdomsatwar:werewolf", 4, 1.05, { when: 999 }], FROST_BREATH: ["kingdomsatwar:crystal_crawler", 4, { fix: 2 }, { step: 8 }],
};
const LANES = 5;
/** Reicht weiter als seine Bahn breit ist (der Ring läuft durch die Wände): kommt allein dran, sonst stieße er die Nachbarn herum. */
const WIDE = new Set(["FIRE_RING"]);
let running = 0, alone = false;

let log = [];
let calm = false;
/** In der Probe zählen nur die Künste: gewöhnliche Hiebe und Schüsse fallen weg. */
onDamage("Probe Monster: nur Künste", 0, hit => {
  if (calm && hit.attacker && hit.target.typeId === "minecraft:player" && !dealing() && hit.attacker.typeId !== "minecraft:evocation_fang" && !isArtArrow(hit.projectile?.id)) hit.cancel = true;
});
/** Wer sonst noch jeden Treffer hören will */
const hears = new Set();
afterDamage("Probe Monster", hit => {
  log.push({ to: hit.target.id, amount: hit.amount, cause: hit.cause, by: hit.attacker?.id, kind: hit.attacker?.typeId });
  for (const listen of hears) listen(hit);
});
const round = v => Math.round(v * 100) / 100;

probe("Kampfstile", async ({ ok, player, dimension, at, wait }) => {
  const queue = Object.entries(CASES), lines = [];
  // Fünf Bahnen von 32 × 6 Blöcken, durch Wände getrennt
  for (let i = 1; i < LANES; i++) dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 17 + i * 7} ${at.x + 16} ${at.y + 6} ${at.z - 17 + i * 7} glass`);
  calm = true;
  const time = world.getTimeOfDay();
  while (bloodMoonDay(day())) world.setAbsoluteTime(world.getAbsoluteTime() + 24000);      // (unter dem Blutmond träfe jeder ein Viertel härter)
  world.setTimeOfDay(18000);          // sonst brennen die Untoten und stecken einen an
  dimension.setWeather("Clear");      // Regen vertreibt Endermänner
  async function lane(i) {
    const spot = { x: at.x - 8.5, y: at.y, z: at.z - 12.5 + i * 7 - (i ? 0.5 : 0) };
    const { me, act } = await player({ name: `Kampf${i}`, at: spot });
    me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
    await wait(2);
    const life = me.getComponent("minecraft:health");
    while (queue.length) {
      const [name, [short, far, damage, { step = 5, side = 0, jump = false, when = -1 } = {}]] = queue.shift(), id = short.includes(":") ? short : `minecraft:${short}`;
      const rounds = damage === 0 || when === 999 ? [false] : [false, true];
      while (alone) await wait(1);
      if (WIDE.has(name)) for (alone = true; running; ) await wait(1);
      running++;
      for (let round_ = 0, again = 0; round_ < rounds.length; round_++) {
        const dodge = rounds[round_];
        for (const e of me.getEffects()) if (!e.typeId.endsWith("health_boost")) me.removeEffect(e.typeId);
        life.resetToMaxValue();
        me.extinguishFire(false);
        me.teleport(spot, { rotation: { x: 0, y: -90 } });
        let mob = dimension.spawnEntity(id, { x: spot.x + far, y: spot.y, z: spot.z });
        for (let n = 0; n < 12 && (mob.getComponent("minecraft:variant")?.value ?? 2) < 2 && short === "slime"; n++) {
          mob.remove();          // Schleime kommen in zufälliger Größe; die kleinen haben keine Künste
          mob = dimension.spawnEntity(id, { x: spot.x + far, y: spot.y, z: spot.z });
        }
        await wait(8);
        const fight = fightOf(mob);
        // (ein Endermann entrückt sich manchmal gleich nach dem Erscheinen bis dorthin, wo kein Land mehr geladen ist)
        if (!fight && again++ < 12) {
          console.warn(`[KAW] ${name}: ${short} ist gleich wieder fort (${mob.isValid})`);
          round_--;
          if (mob.isValid) mob.remove();
          continue;
        }
        fight.setStyle({ temper: "UNGESTUEM", move: null, tempo: 1 });
        mob.teleport({ x: spot.x + far, y: spot.y, z: spot.z }, { rotation: { x: 0, y: 90 } });
        log = log.filter(h => h.to !== me.id);
        const before = life.currentValue, power = might(mob), own = mob.id;
        fight.start(ARTS[name], me);
        let ticks = 0, aside = false, acted = false;
        // (der Splitterfächer traf in drei von dreißig Läufen niemanden: Geht er wieder daneben, steht im Protokoll, wo wer war)
        const trace = [], place = ({ x, y, z }) => `${(x - spot.x).toFixed(1)}/${(y - spot.y).toFixed(1)}/${(z - spot.z).toFixed(1)}`;
        while (mob.isValid && fight.phase !== "idle" && ticks < 170) {
          await wait(1);
          ticks++;
          acted ||= fight.phase === "act";
          if (name === "SHARDS" && !dodge && fight.phase !== "windup") {
            const shots = dimension.getEntities({ location: spot, maxDistance: 14, excludeTypes: ["minecraft:player", id] }).filter(e => Math.abs(e.location.z - spot.z) < 3.4);
            trace.push(`${ticks}${fight.phase[0]} S ${place(me.location)} ${shots.map(e => `${e.typeId.slice(-4)} ${place(e.location)}`).join(" ")}`);
          }
          if (dodge && !aside && (when < 0 ? fight.phase === "act" || fight.windup - fight.t <= 1 : fight.phase === "recover" || (fight.phase === "act" && (typeof when === "function" ? when(fight, me) : fight.t > when)))) {
            aside = true;       // im letzten Augenblick weg
            if (jump) act("jump");
            else me.teleport(side ? { ...spot, z: spot.z + side } : { x: spot.x - Math.min(step, 7), y: spot.y + (step > 7 ? 4 : 0), z: spot.z });
          }
        }
        const end = mob.isValid ? round(Math.hypot(mob.location.x - spot.x, mob.location.z - spot.z)) : "fort";
        // Endermänner entrücken sich, wann sie wollen, manchmal auch nur ein Stück (dann bricht die Kunst beim Ausholen ab): noch einmal
        if (short === "enderman" && (end === "fort" || end > far + 1.5 || !acted) && again++ < 12) {
          round_--;
          if (mob.isValid) mob.remove();
          await wait(4);
          continue;
        }
        await wait(/BARRAGE|SPIT|THROW|NET|SHARDS|VOLLEY|AIMED|SPEAR|FANGS|SMOKE/.test(name) ? 24 : 3);
        const hits = log.filter(h => h.to === me.id && (h.by === own || h.kind === "minecraft:evocation_fang")), first = hits[0]?.amount ?? 0, more = HARD * DIFFICULTY;
        // Beim Heranhuschen landet die Spinne manchmal zu weit daneben (18 von 20 treffen): noch einmal
        if (name === "SKITTER" && !dodge && !hits.length && again++ < 4) {
          round_--;
          if (mob.isValid) mob.remove();
          await wait(4);
          continue;
        }
        if (trace.length && !hits.length) console.warn(`[KAW] DANEBEN ${name} ${short}: ${trace.join(" ; ").slice(0, 1800)}`);
        const low = Math.max(0, (typeof damage === "number" ? damage * power : damage.fix ?? damage.from) * more), high = (damage.to ?? low / more) * more;
        lines.push(`${name}${dodge ? " (ausgewichen)" : ""} ${short}: ${ticks} T, Treffer ${hits.map(h => `${round(h.amount)}${h.cause === "entityAttack" ? "" : ` ${h.cause}`}`).join(", ")} (Java ${round(low)}${high > low ? `–${round(high)}` : ""}), zusammen ${round(before - life.currentValue)}, am Ende ${end} entfernt, `
          + me.getEffects().filter(e => !e.typeId.endsWith("health_boost")).map(e => `${e.typeId.slice(10)} ${e.amplifier + 1}/${e.duration}`).join(", "));
        ok(ticks < 170, `${name} endet nicht`);
        // (tat gerade noch etwas anderes weh – Gift aus der vorigen Runde –, zählt vom Hieb nur, was darüber hinausgeht)
        const whole = Math.max(first, before - life.currentValue);
        if (damage !== 0) ok(dodge ? first === 0 : first > 0 && whole >= low * 0.95 && first <= high * 1.05, `${name}${dodge ? " ausgewichen" : ""}: ${first}`);
        if (mob.isValid) mob.remove();
        for (const type of ["kingdomsatwar:monster_shot", "minecraft:arrow"]) {
          for (const e of dimension.getEntities({ location: spot, maxDistance: 24, type })) if (Math.abs(e.location.z - spot.z) < 2.6) e.remove();
        }
        await wait(3);
      }
      running--;
      if (WIDE.has(name)) alone = false;
    }
  }
  await Promise.all(Array.from({ length: LANES }, (_, i) => lane(i)));
  calm = false;
  world.setTimeOfDay(time);
  for (const line of lines) console.warn(`[KAW] KUNST ${line}`);
}, { seconds: 160 });

probe("Temperamente", async ({ ok, player, dimension, at, wait }) => {
  const time = world.getTimeOfDay();
  world.setTimeOfDay(18000);
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  const { me, act } = await player({ at: spot });
  me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
  await wait(2);
  const life = me.getComponent("minecraft:health");
  life.resetToMaxValue();
  calm = true;
  const bring = async (id, x, z, style) => {
    const mob = dimension.spawnEntity(id, { x: spot.x + x, y: spot.y, z: spot.z + z });
    // (mancher erscheint in Rüstung und spürt dann nur die Hälfte)
    if (id === "minecraft:zombie") for (const slot of ["head", "chest", "legs", "feet"]) mob.runCommand(`replaceitem entity @s slot.armor.${slot} 0 air`);
    await wait(4);
    const fight = fightOf(mob);
    fight.setStyle({ temper: "UNGESTUEM", move: null, tempo: 1, ...style });
    return { mob, fight, health: mob.getComponent("minecraft:health"), speed: () => mob.getComponent("minecraft:movement").currentValue };
  };
  // Härte: doppeltes Leben; ein Verwundeter heilt erst nach fünf Sekunden Ruhe
  const hurt = await bring("minecraft:zombie", 12, 12, {});
  hurt.mob.getComponent("minecraft:movement").setCurrentValue(0);
  ok(hurt.health.effectiveMax === 80 || hurt.health.effectiveMax === 92, `Leben eines Wiedergängers: ${hurt.health.effectiveMax}`);      // (seit 2.0; Anführer: 92)
  hurt.mob.applyDamage(10);
  await wait(4);
  const wounded = hurt.health.currentValue;
  // Raserei unter halber Kraft
  const mad = await bring("minecraft:vindicator", -12, 12, { temper: "RASEND" });
  const walk = mad.speed();
  mad.mob.applyDamage(mad.health.currentValue * 0.6);
  await wait(3);
  ok(mad.fight.frenzied && Math.abs(mad.speed() / walk - 1.3) < 0.02 && Math.abs(mad.fight.power - 1.35) < 0.01, `Raserei: ${mad.fight.frenzied}, Tempo ×${round(mad.speed() / walk)}, Kraft ${mad.fight.power}`);
  mad.mob.remove();
  // Kampfschrei: Artgenossen werden schneller und stärker
  const crier = await bring("minecraft:vindicator", 8, 0, { temper: "ANFUEHRER" });
  const mate = await bring("minecraft:vindicator", 9, 3, {});
  crier.fight.start(ARTS.ROAR, me);
  await wait(20);
  ok(!!mate.mob.getEffect("strength") && !!mate.mob.getEffect("speed") && !!crier.mob.getEffect("resistance"), "Kampfschrei treibt Artgenossen an");
  mate.mob.remove();
  // Deckung: von vorn prallt der Hieb ab und es schlägt zurück, von hinten bricht sie
  crier.mob.teleport({ x: spot.x + 2, y: spot.y, z: spot.z }, { rotation: { x: 0, y: 90 } });
  for (const [way, x, parried] of [["vorn", 0, true], ["hinten", 4, false]]) {
    crier.health.resetToMaxValue();
    me.teleport({ x: spot.x + x, y: spot.y, z: spot.z }, { facingLocation: { x: spot.x + 2, y: spot.y + 1, z: spot.z } });
    crier.fight.start(ARTS.GUARD, me);
    crier.fight.steer = () => {};
    await wait(8);
    crier.fight.yaw = 90;              // blickt nach Westen, zu dem, der bei 0 steht
    const before = life.currentValue, whole = crier.health.currentValue;
    crier.mob.applyDamage(10, { cause: "entityAttack", damagingEntity: me });
    await wait(5);
    const lost = round(whole - crier.health.currentValue);
    ok(parried ? lost < 3 && life.currentValue < before : lost > 7 && life.currentValue >= before, `Deckung von ${way}: Schaden ${lost}, Gegenschlag ${round(before - life.currentValue)}`);
    crier.fight.stop(true);
    await wait(12);
  }
  delete crier.fight.steer;
  crier.mob.remove();
  me.teleport(spot);
  // Umklammern: Wer kräftig zuschlägt, kommt frei
  const holder = await bring("kingdomsatwar:thorn_wight", 1.6, 0, {});
  holder.fight.start(ARTS.GRAB, me);
  await wait(16);
  const held = !!me.getEffect("slowness");
  holder.mob.applyDamage(holder.health.effectiveMax * 0.3);
  await wait(4);
  ok(held && holder.fight.phase !== "act", `Umklammern: gehalten ${held}, danach ${holder.fight.phase}`);
  holder.mob.remove();
  // Lauernde weichen Geschossen aus (in zwei von drei Fällen)
  const sly = await bring("minecraft:zombie", 9, 0, { temper: "LAUERND" });
  let dodged = 0;
  for (let i = 0; i < 6 && !dodged; i++) {
    sly.fight.lastFoe = me.id;
    sly.fight.dodgeAt = 0;
    sly.fight.global = Infinity;       // mitten in einer Kunst weicht niemand aus
    sly.mob.teleport({ x: spot.x + 11, y: spot.y, z: spot.z });
    await wait(4);
    const from = sly.mob.location, shot = dimension.spawnEntity("minecraft:arrow", { x: from.x - 8, y: from.y + 1.2, z: from.z });
    shot.getComponent("minecraft:projectile").owner = me;
    shot.getComponent("minecraft:projectile").shoot({ x: 1.2, y: 0.08, z: 0 });
    for (let t = 0; t < 12; t++) {
      await wait(1);
      if (Math.abs(sly.mob.getVelocity().z) > 0.25 || sly.fight.dodgeAt > 0 && Math.abs(sly.mob.location.z - from.z) > 0.8) dodged++;
    }
    if (shot.isValid) shot.remove();
  }
  ok(dodged > 0, "Lauernde springen vor Pfeilen zur Seite");
  sly.mob.remove();
  for (let i = 0; i < 16 && hurt.health.currentValue <= wounded; i++) await wait(10);
  ok(hurt.health.currentValue > wounded, `Heilung nach Ruhe: ${wounded} -> ${hurt.health.currentValue}`);
  calm = false;
  world.setTimeOfDay(time);
}, { seconds: 60 });

/**
 * Alle Feinde der Reihe nach, wie sie in Java zählen (ENEMIES: aus der Java-Mod gelesen): wie viel sie aushalten und wie hart ihr gewöhnlicher Hieb ankommt.
 * SPECIAL: Trugbilder und Krieger der Reiche bekommen ihr Leben von denen, die sie rufen. HANDLESS: Wer schießt, zaubert, stiehlt oder platzt, hat keinen Hieb; Anglerfische schnappen nur im Wasser.
 */
const SPECIAL = /realm_|_image$|_clone$|_illusion$/;
const HANDLESS = /archer|crossbowman|creeper|:skeleton$|stray|bogged|parched|pillager|illusioner|breeze|blaze|witch$|evocation|guardian|creaking|kobold|vex$|piglin$|anglerfish|bone_caller|wailing_spirit|spark_imp|frost_spirit|web_weaver|seraphling/;
/** Hoglin und Zoglin schlagen in Java mit drei bis acht zu, wie es kommt; die Krieger der Reiche je nach Kunst (Probe „Truppen“), der Werwolf im Sprung mit zwei mehr. */
const VARIES = /hoglin|zoglin|night_wing|realm_|werewolf/;              // (der Nachtflügler ist mal groß, mal größer: Hieb 7 oder 8 wie in Java)
/** Diese treffen vor allem mit ihrer Kunst, und die hat in Java ihre eigene Zahl: der Sporenstoß, der Sturz aus der Luft. (Die Rußschwinge beißt auch, mit vier – aber nur,
 *  wenn sie ihm beim Kreisen nahe genug kommt, und das kann dauern.) */
const ARTFUL = { "kingdomsatwar:spore_puffer": 3, "kingdomsatwar:ghost_rider": 6, "kingdomsatwar:soot_wing": 5 };
probe("Härte aller Feinde", async ({ ok, player, dimension, at, wait }) => {
  const time = world.getTimeOfDay(), short = id => id.replace(/^\w+:/, ""), odd = [], ids = Object.keys(ENEMIES);
  while (bloodMoonDay(day())) world.setAbsoluteTime(world.getAbsoluteTime() + 24000);
  world.setTimeOfDay(18000);
  dimension.setWeather("Clear");
  // Leben: das Doppelte dessen, was ihm Java gibt (ein Anführer drei Zehntel mehr) – in Schritten von vier Punkten
  const bodies = ids.filter(id => !SPECIAL.test(id));
  for (let i = 0; i < bodies.length; i += 12) {
    const crowd = bodies.slice(i, i + 12).map((id, k) => ({ id, mob: dimension.spawnEntity(id, { x: at.x - 13 + k % 4 * 8.5, y: at.y + 0.2, z: at.z - 12 + Math.floor(k / 4) * 12 }) }));
    await wait(6);
    for (const { id, mob } of crowd) {
      if (!mob.isValid) {
        // (ein Silberfisch, der niemanden sieht, kriecht in den Stein, auf dem er steht – auch in Java)
        if (!id.endsWith("silverfish")) odd.push(`${short(id)} ist fort`);
        continue;
      }
      const life = mob.getComponent("minecraft:health"), size = /slime|magma_cube/.test(id) ? mob.getComponent("minecraft:variant")?.value ?? 1 : 0;
      // (ein Zombiekind hat halb so viel wie die Großen)
      const child = fightOf(mob)?.familyName === "UNTOTE" && mob.hasComponent("minecraft:is_baby");
      const want = (size ? size * size : ENEMIES[id][0]) * (fightOf(mob)?.style.temper === "ANFUEHRER" ? 2.3 : 2) * (child ? 0.5 : 1);
      if (Math.abs(life.effectiveMax - want) > 2 || life.currentValue < life.effectiveMax) odd.push(`${short(id)} ${life.currentValue}/${life.effectiveMax} statt ${want}`);
      mob.remove();
    }
    await wait(2);
  }
  ok(!odd.length, `Leben von ${bodies.length} Arten; anders als in Java: ${odd.join(", ") || "keins"}`);

  // Hieb: Schaden der Java-Mod × 1,5 (Härte) × 1,5 (Schwer) – so kommt er bei einem Spieler ohne Rüstung an
  const queue = ids.filter(id => ENEMIES[id][1] > 0 && !HANDLESS.test(id) && !/_image$|_clone$|_illusion$/.test(id)), all_ = queue.length, seen = [];
  for (let i = 1; i < 4; i++) dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16 + i * 8} ${at.x + 16} ${at.y + 8} ${at.z - 16 + i * 8} glass`);
  dimension.runCommand(`fill ${at.x} ${at.y} ${at.z - 16} ${at.x} ${at.y + 8} ${at.z + 16} glass`);
  // (verschwindet einer, steht im Protokoll, woran)
  const fates = new Map(), deaths = world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource: { cause, damagingEntity } }) => {
    fates.set(deadEntity.id, `${cause}${damagingEntity?.isValid ? ` durch ${short(damagingEntity.typeId)}` : ""}`);
  });
  async function lane(i) {
    const spot = { x: at.x + (i % 2 ? 8.5 : -7.5), y: at.y, z: at.z - 11.5 + Math.floor(i / 2) * 8 }, { me } = await player({ name: `Hieb${i}`, at: spot });
    me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
    await wait(2);
    while (queue.length) {
      const id = queue.shift(), hits = [];
      let fits = false;
      for (let again = 0; again < 4 && !fits; again++) {
        for (const e of me.getEffects()) if (!e.typeId.endsWith("health_boost")) me.removeEffect(e.typeId);
        me.getComponent("minecraft:health").resetToMaxValue();
        me.extinguishFire(false);
        me.teleport(spot, { rotation: { x: 0, y: -90 } });
        // Mancher sprengt oder gräbt hier Löcher; der Nächste, der schmal genug ist, fiele hindurch und träfe niemanden
        const mended = dimension.fillBlocks(new BlockVolume({ x: spot.x - 7, y: at.y - 1, z: spot.z - 3 }, { x: spot.x + 6, y: at.y - 1, z: spot.z + 3 }), "minecraft:stone", { blockFilter: { excludeTypes: ["minecraft:stone"] } }).getCapacity();
        if (mended) console.warn(`[KAW] BODEN unter ${short(id)}: ${mended} Blöcke fehlten`);
        const mob = dimension.spawnEntity(id, { x: spot.x + 2, y: spot.y + 0.1, z: spot.z });
        await wait(4);
        if (!mob.isValid) continue;
        const fight = fightOf(mob);
        fight?.setStyle({ temper: null, move: null, tempo: 1 });
        // Zuerst nur der gewöhnliche Hieb; wer ohne seine Künste gar nicht zuschlägt, darf sie danach gebrauchen – bis auch einmal ein Hieb dabei ist
        if (fight && !again && !ARTFUL[id]) {
          fight.global = Infinity;
          for (const name of Object.keys(fight.next)) fight.next[name] = Infinity;
        }
        const own = mob.id, want = (ARTFUL[id] ?? might(mob)) * HARD * DIFFICULTY, [low, high] = VARIES.test(id) ? [0.49, 1.34] : [0.94, 1.06];
        const listen = hit => {
          if (hit.target.id !== me.id || hit.attacker?.id !== own || !hit.melee) return;
          hits.push(round(hit.amount));
          fits ||= hit.amount >= want * low && hit.amount <= want * high;
        };
        hears.add(listen);
        mob.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
        let near = Infinity, trace = "";
        for (let n = 0; n < (id === "minecraft:warden" ? 90 : 44) && !fits && mob.isValid; n++) {
          await wait(4);
          if (mob.isValid) {
            const { x, y, z } = mob.location;
            near = Math.min(near, Math.hypot(x - spot.x, y - spot.y, z - spot.z));
            trace = `nach ${n * 4 + 4} Ticks, zuletzt ${[x - spot.x, y - spot.y, z - spot.z].map(round)} mit ${mob.getComponent("minecraft:health")?.currentValue} Leben`;
          }
          if (n % 5 === 4 && mob.isValid && Math.hypot(mob.location.x - spot.x, mob.location.z - spot.z) > 5) mob.teleport({ x: spot.x + 2, y: spot.y + 0.1, z: spot.z });
        }
        hears.delete(listen);
        if (!fits) hits.push(`statt ${round(want)} (nah ${round(near)}${mob.isValid ? `, in ${short(dimension.getBlock(mob.location)?.typeId ?? "")}` : `, fort ${trace}: ${fates.get(own) ?? "einfach verschwunden"}`})`);
        if (mob.isValid) mob.remove();
        for (const e of dimension.getEntities({ location: spot, maxDistance: 7, excludeTypes: ["minecraft:player"] })) if (Math.abs(e.location.z - spot.z) < 3.8 && (e.location.x > at.x) === (spot.x > at.x)) e.remove();
        await wait(2);
      }
      if (!fits) seen.push(`${short(id)} ${hits.join(" ")}`);
    }
  }
  await Promise.all(Array.from({ length: 8 }, (_, i) => lane(i)));
  world.afterEvents.entityDie.unsubscribe(deaths);
  ok(!seen.length, `Hieb von ${all_} Arten; anders als in Java: ${seen.join(", ") || "keiner"}`);
  world.setTimeOfDay(time);
}, { seconds: 200 });
