// Das Meervolk des Urmeers: Meerjungfrauen gehen im Wasser ihrem Beruf nach und handeln gegen Münzen wie alle anderen; die Korallengärtnerin kennt die
// Rezepte des Meeres. Wer eine von ihnen angreift, bekommt es mit den Tritonwachen zu tun: Sie schwimmen heran und stoßen mit dem Dreizack zu,
// aus der Ferne werfen sie ihn. Haie, Anglerfische, Ertrunkene und Wächter halten sie von selbst fern; Spieler grüßen sie nur.
import { system, world } from "@minecraft/server";
import { look, play } from "../core/body.js";
import { ask, on } from "../core/bus.js";
import { alive, culprit, hurt } from "../core/combat.js";
import { sound } from "../core/fx.js";
import { all, kind } from "../core/kinds.js";
import { face } from "../core/mind.js";
import { clear } from "../core/ray.js";
import { actionbar, t } from "../core/text.js";
import { dist, pick } from "../core/vec.js";
import { talk } from "../craft/talk.js";
import { openShop, traderOf } from "./shop.js";
import { busy, recipes } from "./traders.js";

const MERMAID = "kingdomsatwar:mermaid", TRITON = "kingdomsatwar:triton", KIN = [MERMAID, TRITON];
const JOBS = ["pearl_diver", "coral_gardener", "shell_builder", "tide_singer"], COLORS = ["coral", "kelp", "pearl", "lagoon", "gold", "abyss"];
/** Wer wo wohnt: im Tangwald grün und türkis, an den Korallen rot und golden, über den Perlmuttgründen silbern … */
const HOMES = [[/kelp/, ["kelp", "kelp", "lagoon", "gold"]], [/coral|reef/, ["coral", "coral", "gold", "lagoon"]], [/pearl/, ["pearl", "pearl", "lagoon", "coral"]], [/glow|trench/, ["abyss", "abyss", "pearl"]]];
const HELP = 32, ANGER = 600, LEASH = 40, GREETINGS = 5;

// ------------------------------------------------------------------------------------------------ Wer sie ist
const read = entity => JSON.parse(entity.getDynamicProperty("kaw:folk") ?? "null");
function colorHere(entity) {
  let biome = "";
  try {
    biome = ask("land", { dimension: entity.dimension.id, ...entity.location }, undefined) ?? entity.dimension.getBiome(entity.location).id;
  } catch {
    // nicht geladen
  }
  return pick(HOMES.find(([where]) => where.test(biome))?.[1] ?? COLORS);
}
function setup(entity, { job = pick(JOBS), color = colorHere(entity) } = {}) {
  const own = { v: 1, job, color, home: { ...entity.location } };
  entity.setDynamicProperty("kaw:folk", JSON.stringify(own));
  look(entity, entity.typeId === TRITON ? color : `${job}/${color}`);
  return own;
}
on("person_placed", ({ entity, details = {} }) => {
  if (KIN.includes(entity.typeId)) setup(entity, { job: JOBS.includes(details.job) ? details.job : undefined, color: COLORS.includes(details.look) ? details.look : undefined });
});
const known = entity => read(entity) ?? setup(entity);
kind(KIN, { spawn: entity => system.runTimeout(() => entity.isValid && known(entity), 2) });

// ------------------------------------------------------------------------------------------------ Handel
/** Kennung -> { player, until }: Solange jemand handelt, schwimmt sie nicht davon und sieht ihn an. */
const customers = new Map();
const SONG = { ambient: "entity.mermaid.trade", yes: "entity.mermaid.yes", no: "entity.mermaid.no" };
traderOf(MERMAID, entity => {
  const { job } = known(entity);
  return { kind: `mermaid/${job}`, name: entity.nameTag || t("entity.kingdomsatwar.mermaid"), sort: t(`entity.kingdomsatwar.mermaid.${job}`), woman: true, voices: SONG, offers: job === "coral_gardener" ? recipes("sea", [], 40, 0) : [],
    extra: player => (customers.set(entity.id, { player, until: system.currentTick + 400 }), []) };
});
talk(MERMAID, (entity, player) => busy(player) || openShop(player, entity));
kind(MERMAID, {
  every: 4,
  tick(entity) {
    const customer = customers.get(entity.id);
    if (!customer) return;
    if (customer.until < system.currentTick || !customer.player.isValid || dist(customer.player.location, entity.location) > 8) return void customers.delete(entity.id);
    entity.clearVelocity();
    face(entity, customer.player.location);
  },
});

// ------------------------------------------------------------------------------------------------ Die Wachen
talk(TRITON, (entity, player) => {
  if (angry.get(entity.id)?.foe.id === player.id) return;
  face(entity, player.location);
  actionbar(player, "§b", t(`entity.kingdomsatwar.triton.greeting${1 + Math.floor(Math.random() * GREETINGS)}`));
});
/** Kennung der Wache -> { foe, until, stab, toss } */
const angry = new Map();
export function alert(victim, foe) {
  if (!foe?.isValid || KIN.includes(foe.typeId) || foe.typeId === "minecraft:player" && ["Creative", "Spectator"].includes(foe.getGameMode())) return;
  for (const guard of all(TRITON)) if (guard.dimension.id === victim.dimension.id && dist(guard.location, victim.location) < HELP) angry.set(guard.id, { foe, until: system.currentTick + ANGER, stab: 0, toss: system.currentTick + 40 });
}
kind(KIN, { hurt: (entity, event) => alert(entity, culprit(event.damageSource)) });
/** Wen sie vom Dorf fernhalten, auch wenn er noch niemandem etwas getan hat (Java: Merkmal „merfolk_threats“): Etwa alle zwei Sekunden sieht sich jede Wache um. */
const THREATS = ["kingdomsatwar:shark", "kingdomsatwar:anglerfish", "minecraft:drowned", "minecraft:guardian", "minecraft:elder_guardian"], SIGHT = 28, rounds = new Map();
function keepWatch(guard, now) {
  if (now < (rounds.get(guard.id) ?? 0)) return;
  rounds.set(guard.id, now + 30 + Math.floor(Math.random() * 20));
  const { dimension, location } = guard, { home } = known(guard), eyes = guard.getHeadLocation();
  const seen = THREATS.flatMap(type => dimension.getEntities({ type, location, maxDistance: SIGHT })).filter(foe => foe.isInWater && dist(foe.location, home) < LEASH && clear(dimension, eyes, foe.getHeadLocation()));
  const foe = seen.sort((a, b) => dist(a.location, location) - dist(b.location, location))[0];
  if (foe) angry.set(guard.id, { foe, until: now + ANGER, stab: 0, toss: now + 20 });
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => (rounds.delete(removedEntityId), angry.delete(removedEntityId)), { entityTypes: [TRITON] });
kind(TRITON, {
  every: 2,
  tick(entity) {
    const own = angry.get(entity.id), now = system.currentTick;
    if (!own) return void keepWatch(entity, now);
    const { foe } = own, home = known(entity).home;
    if (own.until < now || !alive(foe) || foe.dimension.id !== entity.dimension.id || dist(foe.location, home) > LEASH) return void angry.delete(entity.id);
    const p = entity.location, q = foe.location, d = Math.hypot(q.x - p.x, q.y + 0.6 - p.y, q.z - p.z) || 1;
    face(entity, q);
    if (d > 1.8 && entity.isInWater) {
      // hinschwimmen: Schub in seine Richtung, das Wasser bremst
      const v = entity.getVelocity(), push = 0.3, k = 0.35;
      entity.applyImpulse({ x: ((q.x - p.x) / d * push - v.x) * k, y: ((q.y + 0.6 - p.y) / d * push - v.y) * k, z: ((q.z - p.z) / d * push - v.z) * k });
    }
    if (d < 2.6 && now >= own.stab) {
      own.stab = now + 22;
      play(entity, "thrust");
      hurt(foe, 8, entity);                                             // (den Klang dazu spielt ambience/voices.js)
    } else if (d > 6 && d < 18 && now >= own.toss && entity.getEntitiesFromViewDirection({ maxDistance: 20 })[0]?.entity.id === foe.id) {
      own.toss = now + 60 + Math.floor(Math.random() * 40);
      play(entity, "toss");
      toss(entity, foe);
    }
  },
});
/** Wirft einen Dreizack (man kann ihn nicht aufheben: Er verschwindet, sobald er liegt). Den von Minecraft kann ein Script nicht herbeirufen. */
function toss(entity, foe) {
  const from = { ...entity.location, y: entity.location.y + 1.5 }, to = foe.location, dx = to.x - from.x, dy = to.y + 0.6 - from.y, dz = to.z - from.z, flat = Math.hypot(dx, dz), n = Math.hypot(dx, dy + flat * 0.12, dz);
  const trident = entity.dimension.spawnEntity("kingdomsatwar:storm_trident", from), shot = trident.getComponent("minecraft:projectile");
  if (!shot) return void trident.remove();
  shot.owner = entity;
  shot.shoot({ x: dx / n * 1.7, y: (dy + flat * 0.12) / n * 1.7, z: dz / n * 1.7 }, { uncertainty: 2 });
  sound(entity.dimension, "entity.drowned.shoot", from, { volume: 1, pitch: 0.9 });
  system.runTimeout(() => trident.isValid && trident.remove(), 60);
}
