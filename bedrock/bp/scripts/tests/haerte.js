// Die Härte der Bosse gegen die Zahlen der Java-Mod (rules/Hardness, rules/HardCombat): das gedachte Leben jedes Bosses allein und zu zweit, wie hart er trifft, was Heer und Golems
// ihm tun, wie er heilt, seine giftigen Hiebe, ein Kampf aus der Zeit davor – und was daran hängt: Kristallpanzer, Bahn des Minotaurus, das Auge des Zyklopen, die Künste der Erzmagier.
import { EnchantmentTypes, ItemStack, world } from "@minecraft/server";
import { armored } from "../boss/core/health.js";
import { shoot, summonBoss } from "../boss/core/index.js";
import { harshly } from "../boss/core/mettle.js";
import { rescale } from "../boss/core/party.js";
import { through } from "../core/armor.js";
import { hurt } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { read, write } from "../core/store.js";
import { hero } from "../hero/state.js";
import { fights } from "../mobs/fight.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
/** Grundleben aus dem Quelltext der Java-Mod, nicht aus unseren Daten. */
const DRAGONS = { fire: 900, ice: 820, lightning: 760, nature: 980, earth: 1150, water: 880, shadow: 1400 };
const MINI = {
  brass_sentinel: 210, brood_mother: 150, chain_lord: 185, chorus_warden: 180, clockmaker: 220, crypt_king: 170, cyclops: 240, fungal_colossus: 210, ghost_captain: 180, gorrak: 190,
  jackal_warden: 190, minotaur: 230, mycelium_mother: 220, necromancer: 180, rune_warden: 200, sand_pharaoh: 200, shadow_archivist: 170, spider_knight: 190, spider_queen: 200,
  thorn_queen: 175, troll_father: 220, void_keeper: 175,
};
const FOES = {
  reef_colossus: 320, moth_queen: 360, glutschmied: 560, asteria: 700, miss_mystik: 520, anni_troll: 1500, world_eater: 2600, kraken: 1400, ignara: 900, phasmor: 800, sordin: 760,
  robber_knight: 720, ventor: 740, quetzara: 780, stone_keeper: 440, sea_witch: 680, soul_shepherd: 900, star_weaver: 1600, hour_warden: 1800, dungeon_master: 2600,
};
/** [Kennung, allein, zu zweit]: Schwierigkeit samt Mitstreitern und Härte werden addiert; Mini-Bosse haben keine Gruppenstärke. */
const LIVES = [
  ...Object.entries(DRAGONS).map(([n, v]) => [`${n}_dragon_boss`, v * 1.55, v * 2.005]),
  ...["fire", "ice", "lightning", "nature", "earth", "water"].map(n => [`${n}_mage`, 651, 869.4]),
  ...Object.entries(MINI).map(([n, v]) => [n, v * 1.25, v * 1.25]),
  ["shattered_king", 2250, 2880], ["schrolli", 6400, 7200],
  ...Object.entries(FOES).map(([n, v]) => [n, v * 2, v * 2.35]),
];

/** Schießt ein Geschoss im Namen dieses Spielers. */
function launch(dimension, id, owner, at, way) {
  const flight = dimension.spawnEntity(id, at).getComponent("minecraft:projectile");
  flight.owner = owner;
  flight.shoot(way, { uncertainty: 0 });
}

let first, last, seen, zone;
onDamage("Probe Härte: Zone", 210.5, hit => void (zone = hit.zone?.replace(/\d/, "") ?? "keine"));
onDamage("Probe Härte: vorher", 29.9, hit => void (first = hit.amount));
onDamage("Probe Härte: nachher", 30.1, hit => void (last = hit.amount));
afterDamage("Probe Härte", hit => void (seen = hit.amount));

probe("haerte_leben", async ({ ok, equal, dimension, wait }) => {
  const place = await stage(dimension, { x: 300, size: 24 }), { at } = place, wrong = [];
  equal(world.getDifficulty(), "Hard", "Schwierigkeit der Probenwelt");
  equal(LIVES.length, 57, "alle Bosse");
  for (const [name, alone, two] of LIVES) {
    const boss = summonBoss(OWN + name, dimension, at, { home: at, awaken: false });
    if (!ok(boss, `${name} erscheint nicht`)) continue;
    const life = n => (rescale(boss, true, n), boss.tough * boss.health.effectiveMax), found = [life(1), life(2)];
    if (Math.abs(found[0] - alone) > 0.5 || Math.abs(found[1] - two) > 0.5) wrong.push(`${name} ${found.map(v => v.toFixed(1))} statt ${alone}/${two}`);
    boss.leave();
    await wait(1);
  }
  equal(wrong, [], "Leben wie in Java, allein und zu zweit");
  const boss = [...Object.keys(DRAGONS).map(n => `${n}_dragon_boss`), "ice_mage", ...Object.keys(MINI), "shattered_king", "wild_huntsman", "realm_lord"], foe = [...Object.keys(FOES), "schrolli", "werewolf"];
  equal([boss, foe].map(list => list.filter(name => harshly({ typeId: OWN + name })).length), [boss.length, 0], "wer für die Härte als Boss zählt");
  place.clean();
}, { seconds: 180 });

/** Ein Boss auf einem leeren Platz, wach und ruhig; `hold()` hält ihn davon ab, von selbst anzugreifen. */
async function calm(t, name, { x, more = {} }) {
  const place = await stage(t.dimension, { x, size: 24 }), { at } = place;
  const { me, act } = await t.player({ name: `Pruefer${x}`, at: { x: at.x + 7, y: at.y, z: at.z } });      // (jeder Platz sein eigener: Gleiche Namen verwechselt der Prüfstand)
  const body = steel(me), boss = summonBoss(OWN + name, t.dimension, at, { home: at, ...more });
  if (!t.ok(boss, `${name} erscheint nicht`)) return undefined;
  const hold = () => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury?.hold(1e6);
    boss.data.hazard = 1e6;
    boss.data.next = 1e6;
    boss.place(at, -90);
  };
  for (let i = 0; i < 80 && !boss.fighting; i++) await t.wait(5);
  hold();
  body.heal();
  await t.wait(3);
  return { place, at, me, act, body, boss, hold };
}
const close = (a, b, by = 0.02) => Math.abs(a - b) <= by * Math.max(1, Math.abs(b));

probe("haerte_schlag", async t => {
  const { ok, equal, dimension, wait } = t, factor = {}, others = {};
  for (const [name, x] of [["stone_keeper", 400], ["crypt_king", 500], ["earth_mage", 600], ["fire_dragon_boss", 700]]) {
    const set = await calm(t, name, { x });
    if (!set) continue;
    const { boss, me, at, hold, place, body } = set;
    boss.setMode(boss.still);
    // wie hart er trifft: Spieler und Golem mehr, ein Monster nicht
    const golem = dimension.spawnEntity("minecraft:iron_golem", { x: at.x - 15, y: at.y, z: at.z + 15 }), zombie = dimension.spawnEntity("minecraft:husk", { x: at.x - 15, y: at.y, z: at.z - 15 });
    await wait(12);
    factor[name] = [];
    for (const victim of [me, golem, zombie]) {
      first = last = 0;
      hurt(victim, 10, boss.entity, "magic");
      factor[name].push(Math.round(last / first * 100) / 100);
    }
    // was andere ihm tun: ein Golem (weit weg, damit er keine Trefferzone anvisiert) und der Spieler
    hold();
    golem.teleport({ x: at.x - 15, y: at.y, z: at.z + 15 }, { facingLocation: { x: at.x - 40, y: at.y, z: at.z + 40 } });
    me.teleport({ x: at.x + 16, y: at.y, z: at.z }, { facingLocation: { x: at.x + 40, y: at.y, z: at.z } });
    boss.threat.clear();
    boss.data.armor = 0;
    boss.armored = false;
    boss.shield(undefined);
    await wait(12);
    hurt(boss.entity, 20, golem, "magic");
    await wait(12);
    hurt(boss.entity, 20, me, "magic");
    others[name] = [golem, me].map(e => Math.round((boss.threat.get(e.id) ?? 0) * 100) / 100);
    body.heal();
    place.clean();
    await wait(4);
  }
  equal(factor, { stone_keeper: [1.5, 1.5, 1], crypt_king: [1.15, 1.15, 1], earth_mage: [1.15, 1.15, 1], fire_dragon_boss: [1.15, 1.15, 1] }, "Schaden an Spieler, Golem, Monster");
  // (Gorvans Steinhaut lässt drei Viertel durch)
  equal(others, { stone_keeper: [20, 20], crypt_king: [20, 20], earth_mage: [6, 15], fire_dragon_boss: [8, 20] }, "Schaden von Golem und Spieler");
}, { seconds: 420 });

probe("haerte_heilung", async t => {
  const { ok, wait } = t, set = await calm(t, "stone_keeper", { x: 800 });
  if (!set) return;
  const { boss, me, at, hold, place } = set, { health } = boss, full = health.effectiveMax;
  /** Lebenspunkte wie in Java, die er in so vielen Ticks heilt. */
  const heals = async (ticks, quiet, before) => {
    hold();
    before?.();
    health.setCurrentValue(full * 0.7);
    boss.lastHurt = boss.age - quiet;
    const from = health.currentValue;
    await wait(ticks);
    return (health.currentValue - from) / full * 880;
  };
  let got = await heals(60, 10);
  ok(got < 0.01, `Hüter: heilt gleich nach einem Treffer (${got.toFixed(2)})`);
  got = await heals(100, 101);
  ok(got > 1.9 && got < 3.1, `Hüter: fünf Sekunden Ruhe, der Spieler steht daneben: ${got.toFixed(2)} statt 2,5 Leben in fünf Sekunden`);
  // ohne Gegner kommt dazu, was er sich selbst gönnt: fünf je Sekunde nach zehn Sekunden
  me.teleport({ x: at.x + 60, y: at.y + 40, z: at.z });
  got = await heals(100, 101, () => (boss.alone = 0));
  ok(got > 1.9 && got < 3.1, `Hüter: allein, noch keine zehn Sekunden: ${got.toFixed(2)} statt 2,5`);
  got = await heals(100, 101, () => (boss.alone = 201, boss.lonely = 0));
  ok(got > 22 && got < 33, `Hüter: länger allein: ${got.toFixed(2)} statt 27,5`);
  place.clean();
  // ein Mini-Boss: erst wenn niemand mehr in 32 Blöcken steht, dann zwei von hundert
  const mini = await calm(t, "crypt_king", { x: 900 });
  if (!mini) return;
  const share = async (ticks, quiet, spot) => {
    mini.hold();
    mini.me.teleport(spot);
    mini.boss.health.setCurrentValue(mini.boss.health.effectiveMax * 0.7);
    mini.boss.lastHurt = mini.boss.age - quiet;
    mini.boss.lonely = 0;
    await wait(ticks);
    return (mini.boss.health.currentValue / mini.boss.health.effectiveMax - 0.7) * 100;
  };
  const near = { x: mini.at.x + 20, y: mini.at.y, z: mini.at.z }, far = { x: mini.at.x + 60, y: mini.at.y + 40, z: mini.at.z };
  got = await share(100, 300, near);
  ok(Math.abs(got) < 0.01, `Mini-Boss: heilt, obwohl jemand da ist (${got.toFixed(2)} %)`);
  got = await share(100, 300, far);
  ok(got > 7.5 && got < 12.5, `Mini-Boss: allein ${got.toFixed(2)} % statt 10 in fünf Sekunden`);
  mini.place.clean();
}, { seconds: 280 });

probe("haerte_laden", async t => {
  const { ok, equal, wait } = t, set = await calm(t, "crypt_king", { x: 1000, more: { strength: { health: 2, damage: 1 } } });
  if (!set) return;
  const { boss, place } = set, KEY = "kaw:boss", back = tough => {
    boss.save();
    const { hard, ...old } = read(boss.entity, KEY, undefined);
    write(boss.entity, KEY, { ...old, tough });
    boss.health.setCurrentValue(boss.health.effectiveMax * 0.4);
    boss.load();
    boss.sharedAt = undefined;
    return [Math.round(boss.tough * 1e3) / 1e3, Math.round(boss.share * 100)];
  };
  // gespeichert, ehe die Härte galt: doppelte Stärke, dazu zwei Mitstreiter
  equal(back(2), [2.5, 40], "alter Kampf, allein: ein Viertel des Grundlebens kommt dazu, der Anteil bleibt");
  equal(back(2.7), [3.2, 40], "alter Kampf zu zweit: Was er durch Mitstreiter hatte, behält er");
  boss.save();
  boss.load();
  equal(Math.round(boss.tough * 1e3) / 1e3, 3.2, "neu gespeichert kommt nichts mehr dazu");
  ok(boss.fighting, "kämpft nach dem Laden nicht weiter");
  await wait(2);
  place.clean();
}, { seconds: 150 });

probe("haerte_gift", async t => {
  const { ok, equal, dimension, wait } = t, random = Math.random, given = {};
  for (const [name, x, chance] of [["stone_keeper", 1100, 0.14], ["stone_keeper", 1150, 0.16], ["star_weaver", 1200, 0.29], ["star_weaver", 1250, 0.31], ["crypt_king", 1300, 0.01]]) {
    const set = await calm(t, name, { x });
    if (!set) continue;
    const { boss, me, body, place } = set;
    body.heal();
    await wait(12);
    Math.random = () => chance;
    try {
      hurt(me, 4, boss.entity);
      await wait(3);
    } finally {
      Math.random = random;
    }
    given[`${name} ${chance}`] = me.getEffects().filter(e => /weakness|poison/.test(e.typeId)).map(e => `${e.typeId.replace("minecraft:", "")} ${Math.round(e.duration / 20)}`);
    body.heal();
    place.clean();
    await wait(4);
  }
  equal(given, { "stone_keeper 0.14": ["weakness 4"], "stone_keeper 0.16": [], "star_weaver 0.29": ["poison 5"], "star_weaver 0.31": [], "crypt_king 0.01": [] }, "giftige Hiebe");
}, { seconds: 240 });

probe("haerte_panzer", async t => {
  const { ok, equal, wait } = t, set = await calm(t, "stone_keeper", { x: 1400 });
  if (!set) return;
  const { boss, me, hold, place } = set, { armor, toughness } = boss.body;
  // der Kristallpanzer: zwei Fünftel gehen durch (erst dann zählt die Rüstung), nach siebzig Schaden zerspringt er
  hold();
  boss.data.armor = 70;
  let before = boss.health.currentValue;
  seen = 0;
  hurt(boss.entity, 30, me);
  await wait(2);
  const got = (before - boss.health.currentValue) * boss.tough, want = armored(12, armor, toughness);
  ok(close(got, want), `Kristallpanzer: von dreißig kommen ${got.toFixed(2)} statt ${want.toFixed(2)} an`);
  ok(close(seen, want), `afterDamage nennt ${seen.toFixed(2)} statt ${want.toFixed(2)}`);
  equal(boss.data.armor, 40, "Panzer nach dreißig Schaden");
  await wait(12);
  hurt(boss.entity, 45, me);
  await wait(4);
  equal([boss.data.armor, boss.attack?.name], [0, "stagger"], "nach siebzig zerspringt er, der Hüter taumelt");
  place.clean();
}, { seconds: 150 });

probe("haerte_stier", async t => {
  const { ok, equal, dimension, wait } = t, set = await calm(t, "minotaur", { x: 1500 });
  if (!set) return;
  const { boss, me, at, hold, place } = set;
  hold();
  boss.place({ x: at.x - 14, y: at.y, z: at.z }, -90);
  me.teleport({ x: at.x - 6, y: at.y, z: at.z });
  await wait(3);
  boss.force("charge", me);
  for (let i = 0; i < 40 && boss.t < 17; i++) await wait(1);
  const dir = { ...boss.run.dir }, from = boss.pos.x;
  me.teleport({ x: at.x - 10, y: at.y, z: at.z + 9 });
  await wait(6);
  ok(boss.run.dir.x === dir.x && boss.run.dir.z === dir.z && boss.run.phase === "aim", `zehn Ticks vor dem Start steht die Bahn nicht fest (${boss.run.phase})`);
  let far = 0;
  for (let i = 0; i < 60 && boss.attack?.name === "charge"; i++) {
    await wait(1);
    far = Math.max(far, boss.pos.x - from);
  }
  ok(far > 20, `Ansturm nur ${far.toFixed(1)} Blöcke statt dreißig Ticks zu 0,82`);
  place.clean();
}, { seconds: 150 });

/** Er bleibt stehen, wo er steht. */
const still = boss => {
  boss.setMode(boss.still);
  boss.def = { ...boss.def, move: b => b.stop() };
};

// Wo ein Geschoss trifft, entscheidet beim Drachen über den Schaden: Kopf anderthalbfach, Schwanz 0,7. Minecrafts Pfeile und unsere eigenen (deren Schaden fällt erst einen Tick später).
probe("haerte_zonen", async t => {
  const { equal, dimension, wait } = t, set = await calm(t, "fire_dragon_boss", { x: 1800 });
  if (!set) return;
  const { boss, me, at, hold, place } = set, seen = {};
  still(boss);
  me.teleport({ x: at.x, y: at.y, z: at.z + 20 });
  for (const [name, id, speed] of [["Pfeil", "minecraft:arrow", 3], ["Stahlpfeil", `${OWN}steel_arrow_shot`, 3], ["Stahlpfeil, matt", `${OWN}steel_arrow_shot`, 1.4]]) {
    seen[name] = [];
    for (const [x, y, z, dx, dz] of [[17, 7.6, 0, -1, 0], [0, 2.4, 14, 0, -1], [-20, 2.6, 0, 1, 0]]) {      // von vorn auf den Kopf, von der Seite auf den Leib, von hinten auf den Schwanz
      hold();
      await wait(4);
      zone = undefined;
      launch(dimension, id, me, { x: at.x + x, y: at.y + y, z: at.z + z }, { x: dx * speed, y: 0.05, z: dz * speed });
      for (let i = 0; i < 24 && zone === undefined; i++) await wait(1);
      seen[name].push(zone ?? null);
      await wait(12);
    }
  }
  const right = ["head", "keine", "tail"];
  equal(seen, { Pfeil: right, Stahlpfeil: right, "Stahlpfeil, matt": right }, "Trefferzonen am Drachen");
  place.clean();
}, { seconds: 180 });

// Heldenerfahrung: die Hälfte des Lebens, das er wirklich hatte (Dungeonstufe, Härte), Drachen und Magier doppelt, höchstens 500. Fällte ihn ein Soldat oder ein Wolf, ein Viertel davon; fiel er dem Feuer zum Opfer, nichts.
probe("haerte_lohn", async t => {
  const { equal, dimension, wait } = t, got = {};
  for (const [what, name, x, more, how] of [["Steinhüter", "stone_keeper", 2000, {}, "ich"], ["Dungeonwächter", "crypt_king", 2100, { strength: { health: 2, damage: 1 } }, "ich"], ["Steinhüter, Wolf", "stone_keeper", 2200, {}, "wolf"],
    ["Steinhüter, Feuer", "stone_keeper", 2300, {}, "niemand"]]) {
    const set = await calm(t, name, { x, more });
    if (!set) continue;
    const { boss, me, at, place } = set, wolf = how === "wolf" ? dimension.spawnEntity("minecraft:wolf", { x: at.x + 5, y: at.y, z: at.z }) : undefined;
    wolf?.getComponent("minecraft:tameable")?.tame(me);
    boss.join(me);
    await wait(2);
    const before = hero(me).xp;
    boss.collapse(how === "ich" ? me : wolf);
    for (let i = 0; i < 60 && !boss.gone; i++) await wait(5);
    got[what] = hero(me).xp - before;
    if (wolf?.isValid) wolf.remove();
    place.clean();
  }
  // (für den Fortschritt dazu bekommt jeder 120 oder 50)
  equal(got, { Steinhüter: 440 + 120, Dungeonwächter: 213 + 50, "Steinhüter, Wolf": 110 + 120, "Steinhüter, Feuer": 120 }, "Heldenerfahrung wie in Java");
}, { seconds: 360 });

// Was die Feinde härter macht, greift in Java vor der Rüstung: Ein gut Gerüsteter bekommt mehr ab, als wenn man den gedämpften Treffer nur malnähme.
probe("haerte_ruestung", async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 2500, size: 24 }), { at } = place, { me } = await player({ name: "Pruefer2500", at: { x: at.x + 9, y: at.y, z: at.z } }), body = steel(me);
  const husk = dimension.spawnEntity("minecraft:husk", { x: at.x, y: at.y, z: at.z });
  await wait(20);
  husk.addEffect("slowness", 20000, { amplifier: 200, showParticles: false });
  fights.get(husk.id)?.setStyle({ temper: null, move: null, tempo: 1 });                // (sonst schlüge er selbst dazwischen, und manches Temperament härter)
  for (const [metal, armor, hard, level] of [["iron", 15, 0, 0], ["diamond", 20, 8, 0], ["netherite", 20, 12, 4]]) {
    for (const [slot, piece] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) {
      const stack = new ItemStack(`minecraft:${metal}_${piece}`);
      if (level) stack.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get("protection"), level });
      me.getComponent("minecraft:equippable").setEquipment(slot, stack);
    }
    await wait(110);                                                         // (was ein Script anlegt, meldet das Spiel nicht: craft/gear.js sieht alle fünf Sekunden nach)
    for (const base of [4, 14]) {
      body.heal();
      body.take();
      hurt(me, base, husk);
      await wait(12);
      const got = body.take()[0] ?? 0, raw = base * 1.5 * 1.5, due = raw * through(raw, armor, hard) * (1 - 0.04 * Math.min(20, 4 * level * 1.15));
      ok(close(got, due, 0.03), `Wüstenzombie, ${base} Schaden gegen ${metal}${level ? ` mit Schutz ${level}` : ""}: ${got.toFixed(2)} statt ${due.toFixed(2)}`);
    }
  }
  husk.remove();
  place.clean();
}, { seconds: 150 });

probe("haerte_jaeger", async ({ ok, equal, player, dimension, wait }) => {
  // der Wilde Jäger läuft nicht über das Bossgerüst (events/hunt), zählt in Java aber als Mini-Boss: 220 Leben, ein Viertel mehr, 15 % härter
  const place = await stage(dimension, { x: 1900, size: 24 }), { at } = place, { me } = await player({ name: "Pruefer1900", at: { x: at.x + 9, y: at.y, z: at.z } });
  const body = steel(me), hunter = dimension.spawnEntity(`${OWN}wild_huntsman`, { x: at.x, y: at.y + 6, z: at.z });
  body.heal();
  await wait(20);
  if (!ok(hunter.isValid, "Der Jäger erscheint nicht")) return;
  const heart = hunter.getComponent("minecraft:health"), before = heart.currentValue;
  seen = 0;
  hurt(hunter, 25, me, "magic");
  await wait(2);
  equal([heart.effectiveMax, Math.round((before - heart.currentValue) * 10) / 10, Math.round(seen)], [220, 20, 25], "fünfundzwanzig Schaden nehmen ihm zwanzig (gedacht: 275 Leben)");
  first = last = 0;
  hurt(me, 10, hunter, "magic");
  equal(Math.round(last / first * 100), 115, "er trifft 15 % härter");
  hunter.remove();
  place.clean();
}, { seconds: 150 });

probe("haerte_magier", async t => {
  const { ok, equal, wait } = t, set = await calm(t, "earth_mage", { x: 1700 });
  if (!set) return;
  const { boss, me, at, body, place, hold } = set;
  hold();
  boss.phase = 3;
  me.teleport({ x: at.x + 6, y: at.y, z: at.z });
  await wait(12);
  body.heal();
  body.take();
  boss.force("stone_fist", me);
  await wait(50);
  // zwölf Punkte, zweimal mit 1,6 gesteigert, Härte 1,15, auf „Schwer“ das Anderthalbfache; Zauber gehen durch die Rüstung
  const taken = body.take(), most = Math.max(0, ...taken), want = 12 * 1.6 * 1.6 * 1.15 * 1.5;
  ok(close(most, want, 0.03), `Steinfaust in der dritten Phase: ${most.toFixed(1)} statt ${want.toFixed(1)} (${taken.map(v => v.toFixed(1))})`);
  // die Art des Schadens: Frost hat keinen Verursacher, gegen Geschosse hilft Rüstung, gegen Feuerblitze der Feuerschutz ganz
  boss.phase = 1;
  hold();
  me.teleport({ x: at.x + 9, y: at.y, z: at.z });
  await wait(12);
  const struck = async act => {
    body.heal();
    act();
    await wait(14);
    return Math.max(0, ...body.take());
  }, bolt = name => () => shoot(boss, name, { x: at.x + 4, y: at.y + 1.2, z: at.z }, { x: 1, y: 0, z: 0 }, 1.2, 8), plain = 8 * 1.1 * 1.15 * 1.5;
  body.take();
  const frost = await struck(() => boss.hurt(me, 4, "freezing"));
  ok(close(frost, 4.4), `Frost ohne Verursacher: ${frost.toFixed(2)} statt 4,40`);
  const bare = await struck(bolt("firebolt"));
  ok(close(bare, plain, 0.03), `Feuerblitz: ${bare.toFixed(2)} statt ${plain.toFixed(2)}`);
  const safe = await struck(() => (me.addEffect("fire_resistance", 200), bolt("firebolt")()));
  equal(safe, 0, "Feuerblitz gegen Feuerresistenz");
  for (const [slot, piece] of [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]]) me.getComponent("minecraft:equippable").setEquipment(slot, new ItemStack(`minecraft:diamond_${piece}`));
  await wait(30);
  const worn = await struck(bolt("boulder"));
  ok(worn > 0.5 && worn < plain * 0.6, `Felsbrocken gegen Diamant: ${worn.toFixed(2)} von ${plain.toFixed(2)}`);
  place.clean();
}, { seconds: 150 });
