// Stirbt ein Gefährte, liest sein Herr genau eine Zeile wie in Java (TamableAnimal.die): wie er hieß, woran er starb und wer es war.
//
// Bei zahmen Wesen schickt Bedrock sie von selbst, nennt darin aber jedes Wesen einer Mod „Unbekannt“ (gezählt mit tests/gefaehrten_tod.js, zu lesen im Film eines Spielers). Abschalten
// lässt sie sich nur mit der Spielregel für Todesmeldungen, und die darf ein Script nicht ändern, solange ein Treffer noch gerechnet wird. Darum hält die letzte Regel in core/damage.js
// den tödlichen Treffer auf; einen Tick später fällt er noch einmal, genau so, wie er gerechnet war, und nur für diesen Augenblick ist die Spielregel aus. Die Zeile kommt von hier.
// Bei den Tieren des Spiels (Wolf, Katze, Pferd …) stimmt seine eigene: Da sagen wir nichts dazu. Soldaten und Bürger fallen wie in Java ohne diese Zeile.
import { system, world } from "@minecraft/server";
import { alive, culprit, finish, health } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { titled } from "../core/epitaph.js";
import { everyone } from "../core/everyone.js";
import { t, tell } from "../core/text.js";
import { guard, later } from "../core/time.js";

const ours = pet => pet.typeId.startsWith("kingdomsatwar:");
/** Wen das Spiel für seinen Herrn hält. */
const known = pet => pet.getComponent("minecraft:is_tamed")?.tamedToPlayerId;
const player = id => (id === undefined ? undefined : everyone().find(p => p.id === id));

// ------------------------------------------------------------------------------------------- Die Worte
/** Die Sätze des Spiels selbst (`death.attack.…`), so liest sie jeder in seiner Sprache: mit dem, der es war (`BY`, sonst „wurde von … erschlagen“), und ohne ihn (`ALONE`). */
const BY = {
  projectile: "arrow", magic: "indirectMagic", entityExplosion: "explosion.player", blockExplosion: "explosion.player", thorns: "thorns", maceSmash: "maceSmash.player", sonicBoom: "sonicBoom.player",
};
const ALONE = {
  fall: "fall", flyIntoWall: "flyIntoWall", fire: "inFire", campfire: "inFire", soulCampfire: "inFire", fireTick: "onFire", magma: "magma", lava: "lava", drowning: "drown", suffocation: "inWall",
  void: "outOfWorld", magic: "magic", wither: "wither", starve: "starve", lightning: "lightningBolt", blockExplosion: "explosion", entityExplosion: "explosion", fireworks: "fireworks",
  freezing: "freeze", contact: "cactus", stalagmite: "stalagmite", stalactite: "stalactite", anvil: "anvil", fallingBlock: "fallingBlock", sonicBoom: "sonicBoom",
};
/** Was man über diesen Treffer sagen wird. Gleich festgehalten: Wer ihn austeilte, ist einen Tick später vielleicht fort (ein Creeper). */
function facts(pet, { attacker, cause, melee, weapon }) {
  if (!attacker?.isValid || attacker.id === pet.id) return { cause };
  return { cause, foe: titled(attacker), kind: BY[cause] ?? (attacker.typeId === "minecraft:player" ? "player" : "mob"), blade: melee && cause === "entityAttack" ? weapon?.nameTag : undefined };
}
function words(pet, { cause, foe, kind, blade }) {
  const say = (what, ...more) => t(`death.attack.${what}`, titled(pet), ...more);
  if (!foe) return say(ALONE[cause] ?? "generic");
  return blade ? say(`${kind}.item`, foe, `[${blade}]`) : say(kind, foe);
}

// ------------------------------------------------------------------------------------------- Der letzte Treffer
/** Kennung -> was man über den Treffer sagen wird, an dem er gerade stirbt */
const falling = new Map();
/** Tut etwas, wozu das Spiel keine Todesmeldung schicken soll. */
function hushed(run) {
  const { gameRules } = world;
  gameRules.showDeathMessages = false;
  try {
    run();
  } finally {
    gameRules.showDeathMessages = true;
  }
}
/** Hält diesen Tod auf und lässt ihn gleich noch einmal geschehen, ohne die Zeile des Spiels; falsch, wenn es gar keine schickte. */
function hold(pet, hit, run) {
  if (!world.gameRules.showDeathMessages || !player(known(pet))) return false;
  falling.set(pet.id, facts(pet, hit));
  system.run(guard("Gefährte stirbt", () => {
    if (alive(pet)) hushed(run);
    if (alive(pet)) hushed(() => pet.kill());
    later(5, () => falling.delete(pet.id), "Gefährte gestorben");
  }));
  return true;
}
onDamage("Gefährte stirbt", 400, hit => {
  const { target: pet, attacker, cause, projectile, amount } = hit;
  if (!ours(pet) || amount < hit.health - 0.01) return;
  // (was ihn in diesem Tick sonst noch trifft, ändert daran nichts mehr)
  if (falling.has(pet.id) || hold(pet, hit, () => finish(pet, Math.max(amount, health(pet).currentValue + 1), attacker, cause, projectile))) hit.cancel = true;
});
// „/kill“ und `kill()` gehen an allen Regeln vorbei
world.beforeEvents.entityHurt.subscribe(guard("Gefährte getötet", event => {
  const { hurtEntity: pet, damageSource: { cause } } = event;
  if (cause === "selfDestruct" && pet?.isValid && ours(pet) && !falling.has(pet.id) && hold(pet, { cause }, () => pet.kill())) event.cancel = true;
}));

world.afterEvents.entityDie.subscribe(guard("Gefährte gestorben", ({ deadEntity: pet, damageSource }) => {
  if (!pet?.isValid || !world.gameRules.showDeathMessages) return;
  const lord = known(pet), owner = player(lord ?? pet.getDynamicProperty("kaw:owner"));
  if (!owner || (lord && !ours(pet))) return;
  tell(owner, words(pet, falling.get(pet.id) ?? facts(pet, { attacker: culprit(damageSource), cause: damageSource.cause })));
}));
