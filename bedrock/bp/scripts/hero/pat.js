// Streicheln (HeroPat der Java-Mod), ein Knoten im Talentbaum: geduckt und mit leerer Hand auf ein Wesen tippen. Eigene Soldaten, Tiere und Drachen
// bekommen dabei ein halbes Herz zurück, höchstens alle drei Sekunden. Am Handy ist Antippen ein Schlag, darum gilt auch der: Wer geduckt und mit leerer
// Hand etwas Friedliches schlägt, streichelt es. Die Hand ist selbst gemalt (tools/kaw/hero_art.py).
import { GameMode, world } from "@minecraft/server";
import { wave } from "../core/arm.js";
import { alive, heal, health } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { guard, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { PAT } from "../data/hero.js";
import { shake } from "../magic/fx.js";
import { belongs, isEnemy, isPlayer } from "./foes.js";
import { body, cloud, particle, sound } from "./light.js";
import { ready, rest } from "./rest.js";
import { setting } from "./settings.js";
import { has } from "./state.js";


const gentle = player => player.isSneaking && has(player, "pat") && setting(player, "pat") && player.getGameMode() !== GameMode.Spectator
  && !player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");

/** Lebt es wirklich (kein Rüstungsständer)? */
const living = entity => !!health(entity) && entity.typeId !== "minecraft:armor_stand";

/** Das Wesen duckt sich unter der Hand: im tiefsten Punkt um 0,425 Blöcke, kleine also stärker (PatClient der Java-Mod; rp/animations/held.animation.json, `low`: Sein Wurzelknochen liegt am Boden). */
const DEPTHS = [8, 12, 18, 25, 35, 50, 70, 85], LOW = new Set(["minecraft:player", "minecraft:frog", "minecraft:allay", "minecraft:sulfur_cube",
  ...["fairy", "light_dove", "quetzara", "spiderling"].map(name => `kingdomsatwar:${name}`)]);
function duck(target) {
  const share = 42.5 / Math.max(0.1, target.getAABB().extent.y * 2);
  const depth = DEPTHS.reduce((best, d) => (Math.abs(d - share) < Math.abs(best - share) ? d : best));
  target.playAnimation(`animation.kaw.pat.${LOW.has(target.typeId) ? "low" : "high"}_${depth}`, { controller: "kaw_pat", blendOutTime: 0 });
}

/** Streichelt; `false`: zu weit weg, zu schnell oder kein Lebewesen. */
export function pat(player, target) {
  if (!alive(target) || target.id === player.id || !living(target) || target.dimension.id !== player.dimension.id) return false;
  const top = body(target, 1);
  if (dist(player.getHeadLocation(), body(target, 0.5)) > PAT.RANGE + 1.5 || !ready(player, "pat")) return false;
  rest(player, "pat", PAT.COOLDOWN);
  const { dimension } = target;
  wave(player);
  duck(target);
  if (isPlayer(target)) shake(dimension, target.location, 0.5, 0.08, 5);          // wer selbst gestreichelt wird, dem wackelt kurz das Bild
  sound(dimension, "hero.pat", top, { volume: 1, pitch: 0.95 + Math.random() * 0.1 });
  particle(dimension, "kingdomsatwar:hero_pat", { x: top.x, y: top.y + 0.12, z: top.z });
  if (belongs(target, player) && health(target).currentValue < health(target).effectiveMax && ready(target, "patted")) {
    rest(target, "patted", PAT.HEAL_COOLDOWN);
    heal(target, PAT.HEAL, { plain: true });
    cloud(dimension, "heart", { x: top.x, y: top.y + 0.3, z: top.z }, 1, 0.1);
  }
  return true;
}

world.beforeEvents.playerInteractWithEntity.subscribe(guard("Streicheln", event => {
  const { player, target, itemStack } = event;
  if (itemStack || !gentle(player) || !living(target)) return;
  event.cancel = true;
  soon(() => player.isValid && target.isValid && pat(player, target), "Streicheln");
}));
onDamage("Streicheln", 2, hit => {
  const { attacker: player, target } = hit;
  if (!hit.melee || hit.scripted || !isPlayer(player) || isPlayer(target) || !gentle(player) || !living(target) || isEnemy(target) && !belongs(target, player)) return;
  hit.cancel = true;
  soon(() => player.isValid && target.isValid && pat(player, target), "Streicheln");
});
