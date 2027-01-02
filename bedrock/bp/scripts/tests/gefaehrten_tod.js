// Stirbt ein zahmes Wesen, liest sein Herr genau eine Meldung wie in Java: seinen Namen, woran er starb und wer es war (companions/farewell.js). Bedrock selbst nannte jedes Wesen der
// Mod „Unbekannt“. Wie viele Zeilen das Spiel dazu selbst verschickt, sieht nur ein Server mit `@minecraft/server-net`: Dort zählt tools/netz sie in die Punkteliste „netz“.
import { world } from "@minecraft/server";
import { bond } from "../companions/bond.js";
import { hatch } from "../companions/dragon/index.js";
import { afterDamage } from "../core/damage.js";
import { watchTexts } from "../core/text.js";
import { raise } from "../war/army/men.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", MC = "minecraft:";
const PETS = [
  ...["fire", "water", "earth", "lightning", "ice", "nature"].map(n => `${OWN}${n}_dragon`),
  ...["griffin", "raven", "owl", "carrier_pigeon", "bloodhound", "truffle_pig", "snow_leopard", "ember_salamander", "mushroomling", "mimic", "giant_turtle", "mammoth", "primeval_elk", "star_ray", "warhorse"].map(n => OWN + n),
  ...["fox", "donkey", "mule", "wolf", "cat", "parrot", "horse", "llama"].map(n => MC + n),
];
const say = (...parts) => console.warn(`[KAW] GEFAEHRTE ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
/** So viele Textzeilen hat der Server diesem Spieler bisher geschickt (oder nichts: Niemand zählt). */
const lines = me => {
  try {
    return world.scoreboard.getObjective("netz")?.getScore(me.name) ?? (world.scoreboard.getObjective("netz") ? 0 : undefined);
  } catch {
    return 0;
  }
};

function own(pet, me) {
  const tameable = pet.getComponent("minecraft:tameable"), mount = pet.getComponent("minecraft:tamemount");
  if (tameable) tameable.tame(me);
  else if (mount) mount.tameToPlayer(true, me);
  else pet.triggerEvent(pet.typeId === `${OWN}star_ray` ? "kaw:be_tame" : "minecraft:on_tame");
  bond(pet, me);
}

/** [Art, Name auf dem Schild, Ursache, was die Zeile sagt]: ohne Ursache ein Hieb des Schattenpirschers. */
const CASES = [
  ...PETS.map(id => [id, undefined, undefined, "mob"]), [`${OWN}fire_dragon`, "Glut", undefined, "mob"], [`${MC}wolf`, "Rex", undefined, "mob"],
  [`${OWN}truffle_pig`, undefined, "fall", "fall"], [`${OWN}raven`, undefined, "lava", "lava"], [`${OWN}griffin`, undefined, "magic", "indirectMagic"], [`${OWN}fire_dragon`, undefined, "kill", "generic"],
  [`${OWN}owl`, undefined, "entityExplosion", "explosion.player"], [`${OWN}bloodhound`, undefined, "fort", ""], [`${OWN}soldier`, undefined, undefined, ""],
];
probe("gefaehrten_tod", async t => {
  const place = await stage(t.dimension, { x: 6600, size: 24 }), { at } = place, { me } = await t.player({ name: "Herr", at: { x: at.x + 14, y: at.y, z: at.z } }), told = [], dead = [];
  me.addEffect("resistance", 24000, { amplifier: 250, showParticles: false });
  // (nur Todesmeldungen: Dazwischen begrüßt ihn vielleicht die Geschichte mit ihrem ersten Kapitel)
  watchTexts((who, kind, text) => who.name === "Herr" && kind === "chat" && JSON.stringify(text).includes("death.attack.") && told.push(text));
  const listen = world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource }) => dead.push([deadEntity.id, damageSource.damagingEntity?.id]));
  // (in einer gewöhnlichen Welt überlebt der Pirscher den Tag nicht immer: dann kommt ein neuer)
  let foe;
  const stalker = () => {
    foe = t.dimension.spawnEntity(`${OWN}shade_stalker`, { x: at.x - 14, y: at.y, z: at.z });
    foe.addEffect("slowness", 24000, { amplifier: 250, showParticles: false });
  };
  for (const [id, name, how, what] of CASES) {
    if (!foe?.isValid) stalker();
    const soldier = id === `${OWN}soldier`, pet = soldier ? raise(me, "swordsman", t.dimension, at)?.entity : t.dimension.spawnEntity(id, at);
    if (!t.ok(pet?.isValid, `${id} erscheint nicht`)) continue;
    pet.addEffect("slowness", 2000, { amplifier: 250, showParticles: false });
    await t.wait(3);
    if (!soldier) own(pet, me);
    if (name) pet.nameTag = name;
    await t.wait(4);
    const whose = pet.getComponent("minecraft:is_tamed")?.tamedToPlayerId === me.id, before = lines(me);
    told.length = dead.length = 0;
    if (!foe.isValid) stalker();
    // (ist die Spielregel aus, sagt wie in Java niemand etwas)
    if (how === "fort") world.gameRules.showDeathMessages = false;
    if (how === "kill") pet.kill();
    else if (what === "indirectMagic") pet.applyDamage(1e5, { cause: how, damagingEntity: foe });
    else if (what === "explosion.player") {                                      // (wie bei einem Creeper: Der Töter ist gleich darauf fort)
      pet.applyDamage(1e5, { cause: how, damagingEntity: foe });
      foe.remove();
    }
    else if (how && how !== "fort") pet.applyDamage(1e5, { cause: how });
    else pet.applyDamage(1e5, { cause: "entityAttack", damagingEntity: foe });
    await t.wait(8);
    if (how === "fort") world.gameRules.showDeathMessages = true;
    const sent = before === undefined ? undefined : lines(me) - before, ours = !!what && (id.startsWith(OWN) || !whose), text = JSON.stringify(told);
    say(id, name ?? "", how ?? "", `Herr ${whose}; Zeilen im Netz ${sent}, davon wir ${told.length}`, told);
    t.ok(!pet.isValid || pet.getComponent("minecraft:health").currentValue <= 0, `${id}: lebt noch`);
    t.equal(dead.filter(([which]) => which === pet.id).length, 1, `${id}: stirbt einmal`);
    if (!how) t.equal(dead.find(([which]) => which === pet.id)?.[1], foe.id, `${id}: der Töter`);
    t.equal(told.length, ours ? 1 : 0, `${id}: unsere Zeilen`);
    if (sent !== undefined) t.equal(sent, what ? 1 : 0, `${id}: Zeilen, die er wirklich bekommt`);
    if (ours) t.ok(text.includes(`"death.attack.${what}"`) && text.includes(name ? `"${name}"` : `"entity.${id.replace(MC, "")}.name"`) && (how && !/indirect|player/.test(what) || text.includes(`"entity.${OWN}shade_stalker.name"`)), `${id}: ${text}`);
    if (pet.isValid) pet.remove();
    await t.wait(1);
  }
  t.equal(world.gameRules.showDeathMessages, true, "Todesmeldungen bleiben an");
  world.afterEvents.entityDie.unsubscribe(listen);
  watchTexts(undefined);
  if (foe.isValid) foe.remove();
  place.clean();
}, { seconds: 240 });

// Ein eben geschlüpfter Drache neben einem Schattenpirscher, wie im Film des Nutzers. In Java hat er sechzehn Leben, keine Schonzeit, und ein Hieb kostet ihn zehneinhalb: Jagt der Pirscher
// seinen Herrn, stellt er sich dazwischen und fällt beim zweiten. Im Kreativmodus jagt niemand den Herrn, und der Kleine lässt den Pirscher in Ruhe.
const blows = [];
afterDamage("Probe Schlüpfling", ({ target, attacker, amount }) => void (/fire_dragon|shade_stalker/.test(target.typeId) && blows.push([target.typeId.slice(OWN.length), attacker?.typeId.slice(OWN.length), Math.round(amount * 100) / 100])));
probe("schluepfling", async t => {
  const place = await stage(t.dimension, { x: 6600, size: 24 }), { at } = place, { me } = await t.player({ name: "Herr", at: { x: at.x + 3, y: at.y, z: at.z } });
  me.addEffect("health_boost", 24000, { amplifier: 199, showParticles: false });
  for (const mode of ["Survival", "Creative"]) {
    me.setGameMode(mode);
    me.teleport({ x: at.x + 3, y: at.y, z: at.z });
    me.getComponent("minecraft:health").resetToMaxValue();
    const foe = t.dimension.spawnEntity(`${OWN}shade_stalker`, { x: at.x - 3, y: at.y, z: at.z });
    await t.wait(40);
    blows.length = 0;
    const { dragon } = hatch("fire", t.dimension, at, me), life = dragon.getComponent("minecraft:health");
    let ticks = 0;
    for (; ticks < 240 && dragon.isValid && life.currentValue > 0; ticks++) await t.wait(1);
    const hurt = blows.filter(([who]) => who === "fire_dragon").map(([, , n]) => n);
    say(mode, `Schlüpfling: ${ticks} Ticks, Hiebe`, blows);
    // (der tödliche Hieb wird nicht immer gemeldet: Dann ist das Tier schon fort)
    if (mode === "Survival") t.ok(ticks < 240 && (hurt.length === 2 || hurt.length === 1 && ticks > 60) && hurt.every(n => n > 8 && n < 13), `im Überleben fällt er beim zweiten Hieb: ${ticks} Ticks, ${hurt}`);
    else t.equal([ticks, blows], [240, []], "im Kreativmodus geschieht ihm nichts");
    if (dragon.isValid) dragon.remove();
    if (foe.isValid) foe.remove();
    await t.wait(20);
  }
  place.clean();
}, { seconds: 90 });
